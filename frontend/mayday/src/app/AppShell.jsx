import { ResourceSidebar } from './ResourceSidebar.jsx'
import { usePathname } from './navigation.js'
import { Icon } from '../shared/ui/Icon.jsx'
import { RouteLink } from './RouteLink.jsx'
import { dashboardLink } from './permissions.js'
import { getRoleLabel } from '../features/auth/session.js'

export function AppShell({ sections, activeSectionId, session, onSearch, onSignOut, children }) {
  const pathname = usePathname()
  return (
    <div className="app-shell resource-shell">
      <ResourceSidebar sections={sections} activeSectionId={activeSectionId} pathname={pathname} session={session} onSignOut={onSignOut} />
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
              <button className="button button-quiet" type="button" onClick={onSignOut}>Đăng xuất</button>
            </div>
          </details>
        </div>
      </header>

      <main className="app-main" id="main-content" tabIndex={-1}>{children}</main>
      </div>
    </div>
  )
}
