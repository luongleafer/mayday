import { Icon } from '../shared/ui/Icon.jsx'
import { RouteLink } from './RouteLink.jsx'

export function AppShell({ sections, activeSectionId, session, onSearch, onSignOut, children }) {
  return (
    <div className="app-shell">
      <a className="skip-link" href="#main-content">Đến nội dung chính</a>
      <header className="app-header">
        <RouteLink className="brand" to={sections[0].path}><Icon name="brand-mark" /> DrMayDay</RouteLink>

        <nav className="facility-nav" aria-label="Cơ sở vật chất">
          {sections.map(({ id, label, path }) => (
            <RouteLink
              key={id}
              to={path}
              className={id === activeSectionId ? 'facility-nav-item is-active' : 'facility-nav-item'}
              aria-current={id === activeSectionId ? 'page' : undefined}
            >
              {label}
            </RouteLink>
          ))}
        </nav>

        <div className="header-actions">
          <button className="icon-button header-search" type="button" onClick={onSearch} aria-label="Tìm nhanh cơ sở vật chất" title="Tìm nhanh cơ sở vật chất">
            <Icon name="search" />
          </button>
          <details className="account-menu" onKeyDown={(event) => {
            if (event.key !== 'Escape' || !event.currentTarget.open) return
            event.currentTarget.open = false
            event.currentTarget.querySelector('summary').focus()
          }}>
            <summary aria-label="Tài khoản">
              <span className="account-copy">
                <small>{session.isAdmin ? 'Quản trị viên' : 'Tài khoản'}</small>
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
  )
}
