import { createElement, lazy, Suspense, useEffect } from 'react'
import { usePathname, navigate } from './navigation.js'
import { AppShell } from './AppShell.jsx'
import { getHomePath } from './permissions.js'
import { RouteLink } from './RouteLink.jsx'
import { getAppRoute, canAccessRoute } from './routes.js'
import { facilitySections } from '../features/facilities/model/sections.js'

const pages = {
  account: lazy(() => import('../features/auth/AccountPage.jsx').then(module => ({ default: module.AccountPage }))),
  dashboard: lazy(() => import('../features/dashboard/DashboardHome.jsx').then(module => ({ default: module.DashboardHome }))),
  facilities: lazy(() => import('../features/facilities/FacilityWorkspace.jsx').then(module => ({ default: module.FacilityWorkspace }))),
  uas7: lazy(() => import('../features/uas7/Uas7Page.jsx').then(module => ({ default: module.Uas7Page }))),
  media: lazy(() => import('../features/media/MediaPage.jsx').then(module => ({ default: module.MediaPage }))),
  lesions: lazy(() => import('../features/lesions/LesionsPage.jsx').then(module => ({ default: module.LesionsPage }))),
  patients: lazy(() => import('../features/patients/PatientsPage.jsx').then(module => ({ default: module.PatientsPage }))),
  'medical-records': lazy(() => import('../features/medical-records/MedicalRecordsPage.jsx').then(module => ({ default: module.MedicalRecordsPage }))),
  'rx-lab': lazy(() => import('../features/rx-lab/RxLabPage.jsx').then(module => ({ default: module.RxLabPage }))),
  notifications: lazy(() => import('../features/notifications/NotificationsPage.jsx').then(module => ({ default: module.NotificationsPage }))),
  templates: lazy(() => import('../features/templates/TemplatesPage.jsx').then(module => ({ default: module.TemplatesPage }))),
  users: lazy(() => import('../features/admin/UsersPage.jsx').then(module => ({ default: module.UsersPage }))),
  'roles-permissions': lazy(() => import('../features/admin/RolesPermissionsPage.jsx').then(module => ({ default: module.RolesPermissionsPage }))),
}

export function AppRouter(props) {
  const pathname = usePathname()
  const { session, onSignOut } = props
  const route = getAppRoute(pathname)
  const home = getHomePath(session, facilitySections)
  const page = route && pages[route.page]

  useEffect(() => {
    if (pathname === '/' && home && home !== '/') navigate(home)
  }, [pathname, home])

  if (page && canAccessRoute(session, route)) {
    const key = ['media', 'lesions', 'account'].includes(route.page) ? pathname : route.page + (route.props?.initialTab ?? '')
    return <Suspense fallback={<div className="app-loading" role="status">Đang tải chức năng…</div>}>
      {createElement(page, { key, ...props, sections: facilitySections, ...route.props })}
    </Suspense>
  }

  return <AppShell sections={facilitySections} session={session} onSignOut={onSignOut}>
    <section className="access-state" aria-labelledby="access-title">
      <h1 id="access-title">{route ? 'Không có quyền truy cập' : 'Không tìm thấy trang'}</h1>
      <p>{route ? 'Bạn không có quyền truy cập chức năng này.' : 'Đường dẫn không tồn tại.'}</p>
      {home && <RouteLink className="button button-primary" to={home}>Về trang được phép truy cập</RouteLink>}
    </section>
  </AppShell>
}
