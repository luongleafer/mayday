import { useEffect, useState } from 'react'
import { AppShell } from '../../app/AppShell.jsx'
import { canAccess } from '../../app/permissions.js'
import { navigate } from '../../app/navigation.js'
import { Modal } from '../../shared/ui/Modal.jsx'
import { PaginationNumbers } from '../../shared/ui/PaginationNumbers.jsx'
import { formatDateTime } from '../medical-records/model/medicalRecords.js'
import { paginationBounds } from '../patients/model/patients.js'
import { notificationErrorMessage, notificationsApi } from './api/notifications.js'
import {
  detectBrowserDeviceType,
  getNotificationTypeMeta,
  isNotificationRead,
} from './model/notifications.js'
import './notifications.css'
import { requestRealFcmToken } from '../../shared/firebase/messaging.js'
import './notifications.css'

const FCM_STORAGE_KEY = 'mayday_web_fcm_token'
const PAGE_LIMIT = 10

function NotifTypeIcon({ type }) {
  const meta = getNotificationTypeMeta(type)
  if (meta.icon === 'lab') {
    return (
      <svg viewBox="0 0 24 24" width="18" height="18" fill="none" stroke="currentColor" strokeWidth="1.8" strokeLinecap="round" strokeLinejoin="round" aria-hidden="true">
        <path d="M9 3h6M10 3v5l-4.5 8.5A2 2 0 0 0 7.2 19h9.6a2 2 0 0 0 1.7-2.5L14 8V3" />
      </svg>
    )
  }
  if (meta.icon === 'calendar') {
    return (
      <svg viewBox="0 0 24 24" width="18" height="18" fill="none" stroke="currentColor" strokeWidth="1.8" strokeLinecap="round" strokeLinejoin="round" aria-hidden="true">
        <rect x="3" y="4" width="18" height="18" rx="2" />
        <path d="M16 2v4M8 2v4M3 10h18" />
      </svg>
    )
  }
  return (
    <svg viewBox="0 0 24 24" width="18" height="18" fill="none" stroke="currentColor" strokeWidth="1.8" strokeLinecap="round" strokeLinejoin="round" aria-hidden="true">
      <path d="M18 8A6 6 0 0 0 6 8c0 7-3 9-3 9h18s-3-2-3-9" />
      <path d="M13.73 21a2 2 0 0 1-3.46 0" />
    </svg>
  )
}

export function NotificationsPage({ session, sections, onSignOut, onExpired }) {
  const allowed = canAccess(session, 'notifications:view')
  const [items, setItems] = useState([])
  const [totalRecords, setTotalRecords] = useState(0)
  const [unreadCount, setUnreadCount] = useState(0)
  const [reloadTick, setReloadTick] = useState(0)
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState('')
  const [page, setPage] = useState(1)
  const [banner, setBanner] = useState(null)
  const [selectedNotif, setSelectedNotif] = useState(null)
  const [deleteTarget, setDeleteTarget] = useState(null)
  const [deleting, setDeleting] = useState(false)
  const [pushRegistered, setPushRegistered] = useState(() => {
    try {
      return Boolean(localStorage.getItem(FCM_STORAGE_KEY))
    } catch {
      return false
    }
  })
  const [pushBusy, setPushBusy] = useState(false)
  const [pushError, setPushError] = useState('')
  const [pushConfirm, setPushConfirm] = useState(null) // 'enable' | 'disable' | null

  useEffect(() => {
    if (!allowed) return
    const controller = new AbortController()
    let active = true

    async function load() {
      setLoading(true)
      setError('')
      try {
        const {
          items: list,
          totalRecords: total,
          unreadCount: serverUnread,
        } = await notificationsApi.list(
            { page, limit: PAGE_LIMIT },
            { accessToken: session.accessToken, signal: controller.signal },
        )
        if (!active) return

        setItems(list)
        setTotalRecords(
            Number.isFinite(total) && total >= 0 ? total : (page - 1) * PAGE_LIMIT + list.length,
        )
        setUnreadCount(Number.isFinite(serverUnread) && serverUnread >= 0 ? serverUnread : 0)
      } catch (err) {
        if (!active || err?.name === 'AbortError') return
        if (String(err?.code ?? '') === '9998' || err?.status === 401) {
          onExpired?.()
          return
        }
        setError(notificationErrorMessage(err, 'Không thể tải danh sách thông báo.'))
      } finally {
        if (active) setLoading(false)
      }
    }

    load()
    return () => {
      active = false
      controller.abort()
    }
  }, [allowed, page, reloadTick, session.accessToken, onExpired])

  useEffect(() => {
    function onNotificationsUpdated(event) {
      const updatedItem = event?.detail?.item
      if (updatedItem?.id !== undefined) {
        setItems((prev) =>
          prev.map((it) => (String(it.id) === String(updatedItem.id) ? updatedItem : it)),
        )
      }
    }
    window.addEventListener('mayday:notifications-updated', onNotificationsUpdated)
    return () => window.removeEventListener('mayday:notifications-updated', onNotificationsUpdated)
  }, [])

  function handleOpenNotification(notif) {
    setBanner(null)
    setSelectedNotif(notif)
  }

  async function handleCloseNotification() {
    const current = selectedNotif
    setSelectedNotif(null)
    if (!current || isNotificationRead(current)) return

    try {
      const updated = await notificationsApi.markAsRead(current.id, {
        accessToken: session.accessToken,
      })
      if (updated?.id) {
        setItems((prev) => prev.map((it) => (String(it.id) === String(current.id) ? updated : it)))
        setUnreadCount((c) => Math.max(0, c - 1))
        window.dispatchEvent(new CustomEvent('mayday:notifications-updated', { detail: { item: updated } }))
      }
    } catch (err) {
      if (String(err?.code ?? '') === '9998' || err?.status === 401) {
        onExpired?.()
        return
      }
      setBanner({ tone: 'error', text: notificationErrorMessage(err) })
    }
  }

  async function handleConfirmDelete() {
    if (!deleteTarget || deleting) return
    setDeleting(true)
    setBanner(null)
    try {
      await notificationsApi.remove(deleteTarget.id, { accessToken: session.accessToken })
      if (selectedNotif && String(selectedNotif.id) === String(deleteTarget.id)) {
        setSelectedNotif(null)
      }
      setDeleteTarget(null)
      setBanner({ tone: 'success', text: 'Đã xóa thông báo.' })

      if (items.length === 1 && page > 1) {
        setPage((p) => p - 1)
      } else {
        setReloadTick((t) => t + 1)
      }
      window.dispatchEvent(new CustomEvent('mayday:notifications-updated'))
    } catch (err) {
      if (String(err?.code ?? '') === '9998' || err?.status === 401) {
        onExpired?.()
        return
      }
      setDeleteTarget(null)
      setBanner({ tone: 'error', text: notificationErrorMessage(err) })
    } finally {
      setDeleting(false)
    }
  }


  async function handleEnablePush() {
    if (pushBusy) return
    setPushBusy(true)
    setPushError('')
    setBanner(null)
    try {
      if (typeof Notification === 'undefined') {
        throw new Error('Trình duyệt không hỗ trợ thông báo đẩy.')
      }
      const permission =
          Notification.permission === 'default'
              ? await Notification.requestPermission()
              : Notification.permission

      if (permission !== 'granted') {
        setPushError('Trình duyệt đang chặn quyền thông báo. Vui lòng bật lại trong cài đặt trình duyệt.')
        setPushConfirm(null)
        return
      }

      // 1. Lấy FCM token thật từ Firebase
      const fcmToken = await requestRealFcmToken()

      // 2. Đăng ký token với backend Spring Boot
      await notificationsApi.registerDeviceToken(
          { fcmToken, deviceType: detectBrowserDeviceType() },
          { accessToken: session.accessToken }
      )

      // 3. Chỉ lưu và chuyển trạng thái "Đã bật" khi cả 2 bước trên thành công
      try {
        localStorage.setItem(FCM_STORAGE_KEY, fcmToken)
      } catch { /* ignore */ }

      setPushRegistered(true)
      setPushConfirm(null)
      setBanner({ tone: 'success', text: 'Đã bật thông báo đẩy của tài khoản này.' })
    } catch (err) {
      if (String(err?.code ?? '') === '9998' || err?.status === 401) {
        onExpired?.()
        return
      }
      setPushConfirm(null)
      setPushError(notificationErrorMessage(err, 'Không đăng ký được thiết bị nhận thông báo.'))
    } finally {
      setPushBusy(false)
    }
  }

  async function handleDisablePush() {
    if (pushBusy) return
    setPushBusy(true)
    setPushError('')
    setBanner(null)
    try {
      let existingToken = ''
      try {
        existingToken = localStorage.getItem(FCM_STORAGE_KEY) || ''
      } catch { /* ignore */ }

      if (existingToken) {
        await notificationsApi.unregisterDeviceToken(
            { fcmToken: existingToken },
            { accessToken: session.accessToken },
        )
      }

      try {
        localStorage.removeItem(FCM_STORAGE_KEY)
      } catch { /* ignore */ }

      setPushRegistered(false)
      setPushConfirm(null)
      setBanner({ tone: 'success', text: 'Đã tắt thông báo đẩy của tài khoản này.' })
    } catch (err) {
      if (String(err?.code ?? '') === '9998' || err?.status === 401) {
        onExpired?.()
        return
      }
      setPushConfirm(null)
      setPushError(notificationErrorMessage(err, 'Không tắt được thông báo đẩy.'))
    } finally {
      setPushBusy(false)
    }
  }


  const bounds = paginationBounds(page, PAGE_LIMIT, totalRecords, items.length)

  return (
    <AppShell sections={sections} activeSectionId="notifications" session={session} onSignOut={onSignOut}>
      {!allowed ? (
        <div className="notif-card" role="alert">
          <h2>Không có quyền truy cập</h2>
          <p>Tài khoản hiện tại không có quyền xem thông báo.</p>
          <button type="button" className="button button-secondary" onClick={() => navigate('/dashboard')}>
            Về tổng quan
          </button>
        </div>
      ) : (
        <div className="notif-page page-motion">
          <nav className="breadcrumb" aria-label="Đường dẫn">
            <span>Tổng quan</span>
            <span aria-hidden="true">›</span>
            <strong>Thông báo</strong>
          </nav>

          <header className="notif-heading">
            <div>
              <h1>Thông báo</h1>
              <p>Xem các cập nhật về lịch khám, kết quả xét nghiệm và thông tin tài khoản.</p>
            </div>
          </header>

          {banner && (
            <div className={`notif-banner notif-banner-${banner.tone}`} role={banner.tone === 'error' ? 'alert' : 'status'}>
              <span>{banner.text}</span>
            </div>
          )}

          <div className="notif-layout">
            <section className="notif-card notif-inbox-card" aria-labelledby="notif-inbox-title">
              <div className="notif-card-head">
                <h2 id="notif-inbox-title">Hộp thư thông báo</h2>
                <span className="notif-pill notif-pill-info">{unreadCount} chưa đọc</span>
              </div>

              {loading && <p className="notif-muted">Đang tải thông báo...</p>}

              {!loading && error && (
                <div className="notif-banner notif-banner-error" role="alert">
                  <span>{error}</span>
                </div>
              )}

              {!loading && !error && items.length === 0 && (
                <div className="notif-empty">
                  <strong>Chưa có thông báo nào</strong>
                  <p>Các thông báo về lịch hẹn và kết quả xét nghiệm sẽ hiển thị tại đây.</p>
                </div>
              )}

              {!loading && !error && items.length > 0 && (
                <div className="notif-list">
                  {items.map((item) => {
                    const read = isNotificationRead(item)
                    return (
                      <article
                        key={item.id}
                        className={`notif-row ${read ? 'is-read' : 'is-unread'}`}
                      >
                        <div className="notif-row-icon">
                          <NotifTypeIcon type={item.type} />
                        </div>

                        <div className="notif-row-body">
                          <h3>{item.title}</h3>
                          <p>{item.body}</p>
                          <time>{formatDateTime(item.created_at)}</time>
                        </div>

                        <div className="notif-row-actions">
                          <span className={`notif-pill ${read ? 'notif-pill-muted' : 'notif-pill-info'}`}>
                            {read ? 'Đã đọc' : 'Chưa đọc'}
                          </span>
                          <button
                            type="button"
                            className="notif-icon-btn"
                            aria-label={`Xem ${item.title || 'thông báo'}`}
                            title="Xem"
                            onClick={() => handleOpenNotification(item)}
                          >
                            <svg viewBox="0 0 24 24" width="16" height="16" fill="none" stroke="currentColor" strokeWidth="1.9" strokeLinecap="round" strokeLinejoin="round" aria-hidden="true">
                              <path d="M2 12s3.6-7 10-7 10 7 10 7-3.6 7-10 7S2 12 2 12Z" />
                              <circle cx="12" cy="12" r="3" />
                            </svg>
                          </button>
                          <button
                            type="button"
                            className="notif-icon-btn notif-icon-btn-danger"
                            aria-label={`Xóa ${item.title || 'thông báo'}`}
                            title="Xóa"
                            onClick={() => setDeleteTarget(item)}
                          >
                            <svg viewBox="0 0 24 24" width="16" height="16" fill="none" stroke="currentColor" strokeWidth="1.9" strokeLinecap="round" strokeLinejoin="round" aria-hidden="true">
                              <path d="M3 6h18" />
                              <path d="M8 6V4h8v2" />
                              <path d="M19 6l-1 14H6L5 6" />
                            </svg>
                          </button>
                        </div>
                      </article>
                    )
                  })}
                </div>
              )}

              <footer className="notif-inbox-footer">
                <span className="notif-pagination-summary">
                  Hiển thị {bounds.start}–{bounds.end} trong {bounds.total} thông báo
                </span>
                <div className="notif-pagination-controls">
                  <button
                    type="button"
                    className="button button-secondary notif-page-btn"
                    disabled={page <= 1 || loading}
                    onClick={() => setPage((p) => Math.max(1, p - 1))}
                  >
                    Trang trước
                  </button>
                  <div className="notif-page-numbers">
                    <PaginationNumbers
                      currentPage={page}
                      totalPages={bounds.totalPages}
                      buttonClass="notif-page-num"
                      disabled={loading}
                      onPageChange={setPage}
                    />
                  </div>
                  <button
                    type="button"
                    className="button button-secondary notif-page-btn"
                    disabled={page >= bounds.totalPages || loading}
                    onClick={() => setPage((p) => Math.min(bounds.totalPages, p + 1))}
                  >
                    Trang sau
                  </button>
                </div>
              </footer>
            </section>

            <aside className="notif-card notif-push-card" aria-labelledby="notif-push-title">
              <div className="notif-push-icon">
                <NotifTypeIcon type="general" />
              </div>
              <div>
                <h2 id="notif-push-title">Thông báo đẩy</h2>
                <p className="notif-card-sub">
                  Nhận thông báo hệ thống, nhắc lịch khám, báo kết quả xét nghiệm, ...
                </p>
              </div>

              <div className="notif-device-row">
                <span className="notif-device-label">Thông báo của tài khoản này</span>
                <span className={`notif-pill ${pushRegistered ? 'notif-pill-ok' : 'notif-pill-muted'}`}>
                  {pushRegistered ? 'Đã bật' : 'Chưa bật'}
                </span>
              </div>

              {pushError && (
                <div className="notif-banner notif-banner-error" role="alert">
                  <span>{pushError}</span>
                </div>
              )}

              {pushRegistered ? (
                <button
                  type="button"
                  className="button button-secondary notif-enable-btn"
                  disabled={pushBusy}
                  onClick={() => setPushConfirm('disable')}
                >
                  Tắt thông báo
                </button>
              ) : (
                <button
                  type="button"
                  className="button button-primary notif-enable-btn"
                  disabled={pushBusy}
                  onClick={() => setPushConfirm('enable')}
                >
                  {pushBusy ? 'Đang kích hoạt...' : 'Bật thông báo'}
                </button>
              )}
            </aside>
          </div>

          {selectedNotif && (
            <Modal className="modal-tight" title={selectedNotif.title || 'Chi tiết thông báo'} onDismiss={handleCloseNotification}>
              <div className="notif-detail-modal">
                <p className="notif-detail-meta">
                  {getNotificationTypeMeta(selectedNotif.type).label} • {formatDateTime(selectedNotif.created_at)}
                </p>
                <p className="notif-detail-body">{selectedNotif.body}</p>
                {selectedNotif.reference_id && (
                  <p className="notif-detail-ref">Mã bản ghi liên quan: #{selectedNotif.reference_id}</p>
                )}
                <div className="notif-modal-actions">
                  <button type="button" className="button button-primary" onClick={handleCloseNotification}>
                    Đóng
                  </button>
                </div>
              </div>
            </Modal>
          )}

          {deleteTarget && (
            <Modal className="modal-tight" title="Xác nhận xóa thông báo" onDismiss={() => !deleting && setDeleteTarget(null)}>
              <div className="notif-detail-modal">
                <p>Bạn có chắc muốn xóa thông báo &ldquo;{deleteTarget.title}&rdquo;? Thao tác này không thể hoàn tác.</p>
                <div className="notif-modal-actions">
                  <button
                    type="button"
                    className="button button-secondary"
                    disabled={deleting}
                    onClick={() => setDeleteTarget(null)}
                  >
                    Hủy
                  </button>
                  <button
                    type="button"
                    className="button button-danger"
                    disabled={deleting}
                    onClick={handleConfirmDelete}
                  >
                    {deleting ? 'Đang xóa...' : 'Xóa thông báo'}
                  </button>
                </div>
              </div>
            </Modal>
          )}

          {pushConfirm && (
            <Modal
              className="modal-tight"
              title={pushConfirm === 'enable' ? 'Xác nhận bật thông báo' : 'Xác nhận tắt thông báo'}
              onDismiss={() => !pushBusy && setPushConfirm(null)}
            >
              <div className="notif-detail-modal">
                <p>
                  {pushConfirm === 'enable'
                    ? 'Bạn có chắc muốn bật thông báo đẩy của tài khoản này để nhận nhắc lịch khám và kết quả xét nghiệm?'
                    : 'Bạn có chắc muốn tắt thông báo đẩy của tài khoản này? Bạn có thể bật lại bất cứ lúc nào.'}
                </p>
                <div className="notif-modal-actions">
                  <button
                    type="button"
                    className="button button-secondary"
                    disabled={pushBusy}
                    onClick={() => setPushConfirm(null)}
                  >
                    Hủy
                  </button>
                  {pushConfirm === 'enable' ? (
                    <button
                      type="button"
                      className="button button-primary"
                      disabled={pushBusy}
                      onClick={handleEnablePush}
                    >
                      {pushBusy ? 'Đang kích hoạt...' : 'Bật thông báo'}
                    </button>
                  ) : (
                    <button
                      type="button"
                      className="button button-danger"
                      disabled={pushBusy}
                      onClick={handleDisablePush}
                    >
                      Tắt thông báo
                    </button>
                  )}
                </div>
              </div>
            </Modal>
          )}
        </div>
      )}
    </AppShell>
  )
}
