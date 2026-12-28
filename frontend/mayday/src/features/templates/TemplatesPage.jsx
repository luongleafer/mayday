import { AppShell } from '../../app/AppShell.jsx'
import { canAccess } from '../../app/permissions.js'
import { navigate, usePathname } from '../../app/navigation.js'
import { parseTemplatesRoute } from './model/templates.js'
import { TemplatesListView } from './TemplatesListView.jsx'
import { TemplateDetailView } from './TemplateDetailView.jsx'
import './templates.css'

export function TemplatesPage({ session, sections, onSignOut, onExpired }) {
  const pathname = usePathname()
  const route = parseTemplatesRoute(pathname)
  const allowed = canAccess(session, 'templates:view')

  if (!route) return null

  return (
    <AppShell sections={sections} activeSectionId="templates" session={session} onSignOut={onSignOut}>
      {!allowed ? (
        <div className="tmpl-card" role="alert">
          <h2>Không có quyền truy cập</h2>
          <p className="tmpl-muted">Chỉ Admin hoặc Bác sĩ được phân quyền mới có thể quản lý mẫu phiếu khám.</p>
          <div>
            <button type="button" className="button button-secondary" onClick={() => navigate('/dashboard')}>
              Về tổng quan
            </button>
          </div>
        </div>
      ) : route.view === 'detail' ? (
        <TemplateDetailView session={session} templateId={route.templateId} onExpired={onExpired} />
      ) : (
        <TemplatesListView session={session} onExpired={onExpired} />
      )}
    </AppShell>
  )
}
