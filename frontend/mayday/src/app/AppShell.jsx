import { useEffect, useRef, useState } from 'react'
import { ResourceSidebar } from './ResourceSidebar.jsx'
import { usePathname } from './navigation.js'
import { Icon } from '../shared/ui/Icon.jsx'
import { Modal } from '../shared/ui/Modal.jsx'
import { RouteLink } from './RouteLink.jsx'
import { canAccess, dashboardLink, notificationsLink } from './permissions.js'
import { getRoleLabel } from '../features/auth/session.js'
import { notificationsApi } from '../features/notifications/api/notifications.js'
import { getNotificationReferenceLabel, getNotificationTypeMeta, isNotificationRead } from '../features/notifications/model/notifications.js'
import { formatDateTime } from '../features/medical-records/model/medicalRecords.js'
import './header-notifications.css'

export function AppShell({ sections, activeSectionId, session, onSearch, onSignOut, children }) {
  const pathname = usePathname()
  const [sidebarCollapsed, setSidebarCollapsed] = useState(() => {
    try {
      const saved = window.localStorage.getItem('mayday.sidebar.collapsed')
      if (saved !== null) return saved === 'true'
    } catch { /* Navigation remains available when storage is blocked. */ }
    return window.matchMedia('(max-width: 700px)').matches
  })
  const [notifications, setNotifications] = useState([])
  const [notifPopoverOpen, setNotifPopoverOpen] = useState(false)
  const [selectedNotif, setSelectedNotif] = useState(null)
  const [notifRefreshTick, setNotifRefreshTick] = useState(0)
  const notifWrapRef = useRef(null)
  const canViewNotif = canAccess(session, 'notifications:view')
  const [unreadCount, setUnreadCount] = useState(0)

  function toggleSidebar() {
    const next = !sidebarCollapsed
    setSidebarCollapsed(next)
    try { window.localStorage.setItem('mayday.sidebar.collapsed', String(next)) } catch { /* Optional preference. */ }
  }

  useEffect(() => {
    function onNotificationsUpdated(event) {
      const updatedItem = event?.detail?.item
      if (updatedItem?.ma_thong_bao !== undefined) {
        setNotifications((prev) =>
          prev.map((n) => (String(n.ma_thong_bao) === String(updatedItem.ma_thong_bao) ? updatedItem : n)),
        )
      }
      if (typeof event?.detail?.unreadCount === 'number') {
        setUnreadCount(event.detail.unreadCount)
      }
      setNotifRefreshTick((t) => t + 1)
    }
    window.addEventListener('mayday:notifications-updated', onNotificationsUpdated)
    return () => window.removeEventListener('mayday:notifications-updated', onNotificationsUpdated)
  }, [])

  useEffect(() => {
    if (!notifPopoverOpen) return
    function onPointerDown(event) {
      if (notifWrapRef.current && !notifWrapRef.current.contains(event.target)) {
        setNotifPopoverOpen(false)
      }
    }
    function onKeyDown(event) {
      if (event.key === 'Escape') setNotifPopoverOpen(false)
    }
    document.addEventListener('pointerdown', onPointerDown)
    document.addEventListener('keydown', onKeyDown)
    return () => {
      document.removeEventListener('pointerdown', onPointerDown)
      document.removeEventListener('keydown', onKeyDown)
    }
  }, [notifPopoverOpen])

  useEffect(() => {
    if (!canViewNotif || !session?.accessToken) return
    const controller = new AbortController()
    let active = true
    notificationsApi
        .list({ page: 1, limit: 20 }, { accessToken: session.accessToken, signal: controller.signal })
        .then(({ items, unreadCount: serverUnread }) => {
          if (!active) return
          setNotifications(items)
          setUnreadCount(serverUnread)
        })
        .catch(() => {})
    return () => {
      active = false
      controller.abort()
    }
  }, [canViewNotif, session?.accessToken, pathname, notifRefreshTick])

  function handleSelectNotif(item) {
    setNotifPopoverOpen(false)
    setSelectedNotif(item)
  }

  function handleCloseSelectedNotif() {
    const current = selectedNotif
    setSelectedNotif(null)
    if (!current || isNotificationRead(current)) return

    const nextItem = { ...current, thoi_diem_doc: new Date().toISOString() }
    setNotifications((prev) =>
      prev.map((n) => (String(n.ma_thong_bao) === String(current.ma_thong_bao) ? nextItem : n)),
    )
    window.dispatchEvent(new CustomEvent('mayday:notifications-updated', { detail: { item: nextItem } }))

    if (session?.accessToken) {
      notificationsApi
        .markAsRead(current.ma_thong_bao, { accessToken: session.accessToken })
        .then((updated) => {
          const resolved = updated?.ma_thong_bao ? updated : nextItem
          setNotifications((prev) =>
            prev.map((n) => (String(n.ma_thong_bao) === String(current.ma_thong_bao) ? resolved : n)),
          )
          setUnreadCount((c) => Math.max(0, c - 1))
          window.dispatchEvent(new CustomEvent('mayday:notifications-updated', { detail: { item: resolved } }))
        })
        .catch(() => {
          // Thất bại -> giữ nguyên trạng thái cũ
        })
    }
  }
  return (
    <div className="app-shell resource-shell">
      <ResourceSidebar sections={sections} activeSectionId={activeSectionId} pathname={pathname} session={session}
        collapsed={sidebarCollapsed} onToggle={toggleSidebar} unreadNotifications={unreadCount} />
      <div className="workspace-body">
      <a className="skip-link" href="#main-content">Đến nội dung chính</a>
      <header className="app-header">
        <RouteLink className="brand" to={dashboardLink.path}><Icon name="brand-mark" /> DrMayDay</RouteLink>

        <div className="header-actions">
          {activeSectionId && onSearch && (
            <button className="icon-button header-search" type="button" onClick={onSearch}
              aria-label="Tìm nhanh cơ sở vật chất" title="Tìm nhanh cơ sở vật chất">
              <Icon name="search" />
            </button>
          )}
          {canViewNotif && (
            <div className="header-notif-wrap" ref={notifWrapRef}>
              <button
                type="button"
                className="icon-button header-notif-link"
                aria-label="Thông báo"
                title="Thông báo"
                aria-expanded={notifPopoverOpen}
                onClick={() => setNotifPopoverOpen((open) => !open)}
              >
                <Icon name="nav-bell" />
                {unreadCount > 0 && <span className="header-notif-badge">{unreadCount}</span>}
              </button>
              {notifPopoverOpen && (
                <div className="header-notif-popover" role="dialog" aria-label="Danh sách thông báo">
                  <div className="header-notif-popover-head">
                    <strong>Thông báo</strong>
                    {unreadCount > 0 && <span>{unreadCount} chưa đọc</span>}
                  </div>
                  <div className="header-notif-list">
                    {notifications.length === 0 ? (
                      <p className="header-notif-empty">Bạn đã xem hết thông báo</p>
                    ) : (
                      notifications.map((item) => {
                        const unread = !isNotificationRead(item)
                        return (
                          <button
                            key={item.ma_thong_bao}
                            type="button"
                            className={'header-notif-item' + (unread ? ' is-unread' : '')}
                            onClick={() => handleSelectNotif(item)}
                          >
                            <div className="header-notif-item-top">
                              <span className="header-notif-item-title">{item.tieu_de || 'Thông báo'}</span>
                              {unread && <span className="header-notif-dot" aria-label="Chưa đọc" />}
                            </div>
                            {item.noi_dung && <p className="header-notif-item-body">{item.noi_dung}</p>}
                            <span className="header-notif-item-meta">
                              {getNotificationTypeMeta(item.ma_loai_thong_bao).label} • {formatDateTime(item.thoi_diem_tao)}
                            </span>
                          </button>
                        )
                      })
                    )}
                  </div>
                  <div className="header-notif-footer">
                    <RouteLink
                      className="header-notif-popover-link"
                      to={notificationsLink.path}
                      onClick={() => setNotifPopoverOpen(false)}
                    >
                      Xem hộp thư thông báo
                    </RouteLink>
                  </div>
                </div>
              )}
            </div>
          )}
          <details className="account-menu" onKeyDown={(event) => {
            if (event.key !== 'Escape' || !event.currentTarget.open) return
            event.currentTarget.open = false
            event.currentTarget.querySelector('summary').focus()
          }}>
            <summary aria-label="Tài khoản">
              <span className="account-copy">
                <small>{getRoleLabel(session)}</small>
                <strong>{session.user?.full_name || 'DrMayDay'}</strong>
              </span>
              <span className="account-avatar"><Icon name="account" /></span>
            </summary>
            <div className="account-popover">
              {session.roles?.includes('patient') && <RouteLink className="button button-quiet" to="/account/profile">Thông tin cá nhân</RouteLink>}
              <RouteLink className="button button-quiet" to="/account/password">Đổi mật khẩu</RouteLink>
              <button className="button button-quiet" type="button" onClick={onSignOut}>Đăng xuất</button>
            </div>
          </details>
        </div>
      </header>

      <main className="app-main" id="main-content" tabIndex={-1}>{children}</main>
      </div>
      {selectedNotif && (
        <Modal className="modal-tight" title={selectedNotif.tieu_de || 'Chi tiết thông báo'} onDismiss={handleCloseSelectedNotif}>
          <div className="header-notif-detail">
            <p className="header-notif-detail-meta">
              {getNotificationTypeMeta(selectedNotif.ma_loai_thong_bao).label} • {formatDateTime(selectedNotif.thoi_diem_tao)}
            </p>
            <p className="header-notif-detail-body">{selectedNotif.noi_dung}</p>
            {getNotificationReferenceLabel(selectedNotif) && (
              <p className="header-notif-detail-ref">{getNotificationReferenceLabel(selectedNotif)}</p>
            )}
            <div className="header-notif-detail-actions">
              <button type="button" className="button button-primary" onClick={handleCloseSelectedNotif}>
                Đóng
              </button>
            </div>
          </div>
        </Modal>
      )}
    </div>
  )
}
