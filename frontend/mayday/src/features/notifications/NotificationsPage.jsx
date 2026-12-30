import { useEffect, useRef, useState } from 'react'
import { AppShell } from '../../app/AppShell.jsx'
import { canAccess } from '../../app/permissions.js'
import { navigate } from '../../app/navigation.js'
import { Modal } from '../../shared/ui/Modal.jsx'
import { ActionsMenu } from '../../shared/ui/ActionsMenu.jsx'
import { PageSizeSelect, PaginationNumbers } from '../../shared/ui/PaginationNumbers.jsx'
import { formatDateTime } from '../medical-records/model/medicalRecords.js'
import { paginationBounds } from '../patients/model/patients.js'
import { notificationErrorMessage, notificationsApi } from './api/notifications.js'
import {
  detectBrowserDeviceType,
  getFcmStorageKey,
  getNotificationReferenceLabel,
  getNotificationTargetUrl,
  getNotificationTypeMeta,
  isNotificationRead,
} from './model/notifications.js'
import { deleteRealFcmToken, isWebPushSupported, requestRealFcmToken } from '../../shared/firebase/messaging.js'
import './notifications.css'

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
  const silentNextLoadRef = useRef(false)
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState('')
  const [page, setPage] = useState(1)
  const [pageSize, setPageSize] = useState(PAGE_LIMIT)
  const [banner, setBanner] = useState(null)
  const [selectedNotif, setSelectedNotif] = useState(null)
  const [deleteTarget, setDeleteTarget] = useState(null)
  const [deleting, setDeleting] = useState(false)
  const fcmStorageKey = getFcmStorageKey(session)
  const [pushOverride, setPushOverride] = useState(null)
  const permissionGranted =
    typeof Notification === 'undefined' ? true : Notification.permission === 'granted'
  const pushRegistered =
    permissionGranted &&
    (pushOverride?.key === fcmStorageKey
      ? pushOverride.registered
      : (() => {
        try {
          return Boolean(localStorage.getItem(fcmStorageKey))
        } catch {
          return false
        }
      })())
  const [pushBusy, setPushBusy] = useState(false)
  const [pushError, setPushError] = useState('')
  const [pushConfirm, setPushConfirm] = useState(null) // 'enable' | 'disable' | null

  useEffect(() => {
    if (!allowed) return
    const controller = new AbortController()
    let active = true
    const silent = silentNextLoadRef.current
    silentNextLoadRef.current = false

    async function load() {
      if (!silent) {
        setLoading(true)
        setError('')
      }
      try {
        const {
          items: list,
          totalRecords: total,
          unreadCount: serverUnread,
        } = await notificationsApi.list(
          { page, limit: pageSize },
          { accessToken: session.accessToken, signal: controller.signal },
        )
        if (!active) return

        setItems(list)
        setTotalRecords(
          Number.isFinite(total) && total >= 0
            ? total
            : (page - 1) * pageSize + list.length,
        )
        setUnreadCount(
          Number.isFinite(serverUnread) && serverUnread >= 0
            ? serverUnread
            : list.filter((it) => !isNotificationRead(it)).length,
        )
      } catch (err) {
        if (!active || err?.name === 'AbortError') return
        if (String(err?.code ?? '') === '9998' || err?.status === 401) {
          onExpired?.()
          return
        }
        if (!silent) {
          setError(notificationErrorMessage(err, 'Không thể tải danh sách thông báo.'))
        }
      } finally {
        if (active) setLoading(false)
      }
    }

    load()
    return () => {
      active = false
      controller.abort()
    }
  }, [allowed, page, pageSize, reloadTick, session.accessToken, onExpired])

  useEffect(() => {
    function onNotificationsUpdated(event) {
      if (event?.detail?.reload) {
        if (event?.detail?.silent) {
          silentNextLoadRef.current = true
        }
        setReloadTick((t) => t + 1)
        return
      }
      const updatedItem = event?.detail?.item
      if (updatedItem?.ma_thong_bao !== undefined) {
        let becameRead = false
        setItems((prev) =>
          prev.map((it) => {
            if (String(it.ma_thong_bao) !== String(updatedItem.ma_thong_bao)) return it
            if (!isNotificationRead(it) && isNotificationRead(updatedItem)) {
              becameRead = true
            }
            return updatedItem
          }),
        )
        if (typeof event?.detail?.unreadCount === 'number') {
          setUnreadCount(event.detail.unreadCount)
        } else if (becameRead) {
          setUnreadCount((c) => Math.max(0, c - 1))
        }
      }
      if (typeof event?.detail?.unreadCount === 'number') {
        setUnreadCount(event.detail.unreadCount)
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
      const updated = await notificationsApi.markAsRead(current.ma_thong_bao, {
        accessToken: session.accessToken,
      })
      const nextItem = updated?.ma_thong_bao
        ? updated
        : { ...current, thoi_diem_doc: new Date().toISOString(), is_read: true }
      const nextUnread = Math.max(0, unreadCount - 1)
      setItems((prev) => prev.map((it) => (String(it.ma_thong_bao) === String(current.ma_thong_bao) ? nextItem : it)))
      setUnreadCount(nextUnread)
      window.dispatchEvent(
        new CustomEvent('mayday:notifications-updated', {
          detail: { item: nextItem, unreadCount: nextUnread, skipSelfRefetch: true },
        }),
      )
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
      await notificationsApi.remove(deleteTarget.ma_thong_bao, { accessToken: session.accessToken })
      setItems((prev) => prev.filter((it) => String(it.ma_thong_bao) !== String(deleteTarget.ma_thong_bao)))
      if (selectedNotif && String(selectedNotif.ma_thong_bao) === String(deleteTarget.ma_thong_bao)) {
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
      const supported = await isWebPushSupported()
      if (!supported) {
        throw new Error('Trình duyệt hiện tại không hỗ trợ Web Push (FCM).')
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
        { accessToken: session.accessToken },
      )

      // 3. Chỉ lưu và chuyển trạng thái "Đã bật" khi cả 2 bước trên thành công
      try {
        localStorage.setItem(fcmStorageKey, fcmToken)
      } catch {
        // ignore storage restrictions
      }
      setPushOverride({ key: fcmStorageKey, registered: true })
      setPushConfirm(null)
      setBanner({ tone: 'success', text: 'Đã bật thông báo đẩy của tài khoản này.' })
      window.dispatchEvent(new CustomEvent('mayday:notifications-updated', { detail: { reload: true, silent: true } }))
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
        existingToken = localStorage.getItem(fcmStorageKey) || ''
      } catch {
        existingToken = ''
      }
      if (existingToken) {
        await notificationsApi.unregisterDeviceToken(
          { fcmToken: existingToken },
          { accessToken: session.accessToken },
        )
      }
      await deleteRealFcmToken()
      try {
        localStorage.removeItem(fcmStorageKey)
      } catch {
        // ignore storage restrictions
      }
      setPushOverride({ key: fcmStorageKey, registered: false })
      setPushConfirm(null)
      setBanner({ tone: 'success', text: 'Đã tắt thông báo đẩy của tài khoản này.' })
      window.dispatchEvent(new CustomEvent('mayday:notifications-updated', { detail: { reload: true, silent: true } }))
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

  const bounds = paginationBounds(page, pageSize, totalRecords, items.length)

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
                        key={item.ma_thong_bao}
                        className={`notif-row ${read ? 'is-read' : 'is-unread'}`}
                      >
                        <div className="notif-row-icon">
                          <NotifTypeIcon type={item.ma_loai_thong_bao} />
                        </div>

                        <div className="notif-row-body">
                          <h3>{item.tieu_de}</h3>
                          <p>{item.noi_dung}</p>
                          <time>{formatDateTime(item.thoi_diem_tao)}</time>
                        </div>

                        <div className="notif-row-actions">
                          <span className={`notif-pill ${read ? 'notif-pill-muted' : 'notif-pill-info'}`}>
                            {read ? 'Đã đọc' : 'Chưa đọc'}
                          </span>
                          <ActionsMenu label={item.tieu_de || 'thông báo'} actions={[
                            { label: 'Xem', onSelect: () => handleOpenNotification(item) },
                            { label: 'Xóa', danger: true, onSelect: () => setDeleteTarget(item) },
                          ]} />
                        </div>
                      </article>
                    )
                  })}
                </div>
              )}

              {!loading && !error && items.length > 0 && (
                <footer className="notif-inbox-footer">
                  <PageSizeSelect
                    label="Số thông báo mỗi trang"
                    value={pageSize}
                    disabled={loading}
                    onChange={(nextSize) => {
                      setPage(1)
                      setPageSize(nextSize)
                    }}
                  />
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
              )}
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
                  {pushBusy ? 'Đang tắt...' : 'Tắt thông báo'}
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
            <Modal className="modal-tight" title={selectedNotif.tieu_de || 'Chi tiết thông báo'} onDismiss={handleCloseNotification}>
              <div className="notif-detail-modal">
                <p className="notif-detail-meta">
                  {getNotificationTypeMeta(selectedNotif.ma_loai_thong_bao).label} • {formatDateTime(selectedNotif.thoi_diem_tao)}
                </p>
                <p className="notif-detail-body">{selectedNotif.noi_dung}</p>
                {getNotificationReferenceLabel(selectedNotif) && (
                  <p className="notif-detail-ref">{getNotificationReferenceLabel(selectedNotif)}</p>
                )}
                <div className="notif-modal-actions">
                  {getNotificationTargetUrl(selectedNotif) && (
                    <button
                      type="button"
                      className="button button-secondary"
                      onClick={async () => {
                        const targetUrl = getNotificationTargetUrl(selectedNotif)
                        await handleCloseNotification()
                        if (targetUrl) navigate(targetUrl)
                      }}
                    >
                      Mở mục liên quan
                    </button>
                  )}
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
                <p>Bạn có chắc muốn xóa thông báo &ldquo;{deleteTarget.tieu_de}&rdquo;? Thao tác này không thể hoàn tác.</p>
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
                      {pushBusy ? 'Đang tắt...' : 'Tắt thông báo'}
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
