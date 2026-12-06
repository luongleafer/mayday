import { AppShell } from '../../app/AppShell.jsx'
import { RouteLink } from '../../app/RouteLink.jsx'
import { getVisibleResourceGroups } from '../../app/permissions.js'
import { Icon } from '../../shared/ui/Icon.jsx'
import './dashboard.css'

function firstName(session) {
  const name = session.user?.full_name?.trim()
  const last = name?.split(/\s+/).at(-1)
  return name && /^\d+$/.test(last) ? name : last || 'bạn'
}

export function DashboardHome({ sections, session, onSignOut }) {
  const groups = getVisibleResourceGroups(session, sections)

  return (
    <AppShell sections={sections} session={session} onSignOut={onSignOut}>
      <main className="dashboard-page" aria-labelledby="dashboard-title">
        <p className="dashboard-eyebrow">DRMAYDAY · KHÔNG GIAN LÀM VIỆC</p>
        <header className="dashboard-intro">
          <div>
            <h1 id="dashboard-title">Chào mừng trở lại, {firstName(session)}</h1>
            <p>Chọn một nhóm chức năng để tiếp tục công việc của bạn.</p>
          </div>
          <span className="dashboard-role">{session.isAdmin ? 'Quản trị viên' : 'Không gian làm việc'}</span>
        </header>

        <div className="dashboard-section-heading">
          <div>
            <h2>Chức năng của bạn</h2>
            <p>Các mục hiển thị theo quyền của tài khoản.</p>
          </div>
          <span>{groups.length} nhóm</span>
        </div>

        <div className="dashboard-module-grid">
          {groups.map((group) => (
            <section className="dashboard-module" key={group.id} aria-labelledby={'module-' + group.id}>
              <header className="dashboard-module-header">
                <span className="dashboard-module-icon"><Icon name={group.icon} /></span>
                <div>
                  <h3 id={'module-' + group.id}>{group.label}</h3>
                  <p>{group.items.length} mục có thể truy cập</p>
                </div>
              </header>
              <ul>
                {group.items.map((item) => (
                  <li key={item.id}>
                    <RouteLink to={item.path}>
                      <span>{item.label}</span>
                      <span className="dashboard-module-arrow" aria-hidden="true">→</span>
                    </RouteLink>
                  </li>
                ))}
              </ul>
            </section>
          ))}
        </div>

        <aside className="dashboard-note" role="note">
          <Icon name="info" />
          <p>Màn hình bệnh án, UAS7, đơn thuốc và xét nghiệm sẽ hiển thị khi các module tương ứng được nối vào hệ thống.</p>
        </aside>
      </main>
    </AppShell>
  )
}
