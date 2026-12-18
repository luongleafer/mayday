import { canAccess, dashboardLink, getHomePath, getResourceLink } from '../../app/permissions.js'
import { navigate } from '../../app/navigation.js'
import { lazy, useEffect, useState } from 'react'
import { AppShell } from '../../app/AppShell.jsx'
import { usePathname } from '../../app/navigation.js'
import { RouteLink } from '../../app/RouteLink.jsx'
import { Icon } from '../../shared/ui/Icon.jsx'
import { loadBranches, loadDepartments, loadRooms } from './api/catalog.js'
import { QuickSearch } from './components/QuickSearch.jsx'
import { RequestPanel } from './components/RequestPanel.jsx'
import { useFacilityRequest } from './hooks/useFacilityRequest.js'
import { createCatalog } from './model/rows.js'
import { facilitySections, getFacilityRoute } from './model/sections.js'
import { parseMedicalRecordRoute } from '../medical-records/model/medicalRecords.js'
import { parseRxLabRoute } from '../rx-lab/model/rxLab.js'
import { parseNotificationsRoute } from '../notifications/model/notifications.js'
import { parseTemplatesRoute } from '../templates/model/templates.js'
import { parseAdminRoute } from '../admin/model/admin.js'
import './facilities.css'
import { parseLesionRoute } from '../lesions/api.js'

const FacilityPage = lazy(() => import('./FacilityPage.jsx').then(module => ({ default: module.FacilityPage })))
const DashboardHome = lazy(() => import('../dashboard/DashboardHome.jsx').then(module => ({ default: module.DashboardHome })))
const Uas7Page = lazy(() => import('../uas7/Uas7Page.jsx').then(module => ({ default: module.Uas7Page })))
const MediaPage = lazy(() => import('../media/MediaPage.jsx').then(module => ({ default: module.MediaPage })))
const LesionsPage = lazy(() => import('../lesions/LesionsPage.jsx').then(module => ({ default: module.LesionsPage })))
const PatientsPage = lazy(() => import('../patients/PatientsPage.jsx').then(module => ({ default: module.PatientsPage })))
const MedicalRecordsPage = lazy(() => import('../medical-records/MedicalRecordsPage.jsx').then(module => ({ default: module.MedicalRecordsPage })))
const RxLabPage = lazy(() => import('../rx-lab/RxLabPage.jsx').then(module => ({ default: module.RxLabPage })))
const NotificationsPage = lazy(() => import('../notifications/NotificationsPage.jsx').then(module => ({ default: module.NotificationsPage })))
const TemplatesPage = lazy(() => import('../templates/TemplatesPage.jsx').then(module => ({ default: module.TemplatesPage })))
const UsersPage = lazy(() => import('../admin/UsersPage.jsx').then(module => ({ default: module.UsersPage })))
const RolesPermissionsPage = lazy(() => import('../admin/RolesPermissionsPage.jsx').then(module => ({ default: module.RolesPermissionsPage })))

const emptyCatalog = createCatalog([], [], [])

function requestStatus(requests) {
  const failed = requests.find((request) => request.status === 'error')
  if (failed) return failed
  return requests.every((request) => request.status === 'success')
    ? { status: 'success' }
    : { status: 'loading' }
}

export function FacilityWorkspace(props) {
  const pathname = usePathname()
  const { session, onSignOut } = props
  const isDashboard = pathname === '/' || pathname === dashboardLink.path
  const section = pathname === '/' ? null : getFacilityRoute(pathname)?.section
  const link = isDashboard ? dashboardLink : getResourceLink(pathname, facilitySections)
  const allowed = canAccess(session, (isDashboard ? dashboardLink.id : section?.id ?? link?.id) + ':view')
  const home = getHomePath(session, facilitySections)
  useEffect(() => {
    if (pathname === '/' && home && home !== '/') navigate(home)
  }, [pathname, home])
  if (isDashboard && allowed) return <DashboardHome sections={facilitySections} session={session} onSignOut={onSignOut} onExpired={props.onExpired} />
  const lesionRoute = parseLesionRoute(pathname)
  if (lesionRoute && canAccess(session, 'lesions:view')) return <LesionsPage key={pathname} {...props} route={lesionRoute} sections={facilitySections} />
  if (['/media', '/media/answer-images'].includes(pathname) && canAccess(session, 'media:view')) {
    return <MediaPage key={pathname} {...props} sections={facilitySections} answers={pathname.endsWith('/answer-images')} />
  }
  if (/^\/uas7(?:\/.*)?$/.test(pathname) && canAccess(session, 'uas7:view')) return <Uas7Page {...props} sections={facilitySections} />
  if (/^\/patients\/?$/.test(pathname)) return <PatientsPage {...props} sections={facilitySections} />
  if (parseMedicalRecordRoute(pathname)) return <MedicalRecordsPage {...props} sections={facilitySections} />
  if (parseRxLabRoute(pathname)) return <RxLabPage {...props} sections={facilitySections} />
  if (parseNotificationsRoute(pathname)) return <NotificationsPage {...props} sections={facilitySections} />
  if (parseTemplatesRoute(pathname)) return <TemplatesPage {...props} sections={facilitySections} />
  const adminRoute = parseAdminRoute(pathname)
  if (adminRoute?.section === 'users') return <UsersPage {...props} route={adminRoute} sections={facilitySections} />
  if (adminRoute?.section === 'roles') {
    return <RolesPermissionsPage {...props} initialTab="roles" activeSectionId="roles" sections={facilitySections} />
  }
  if (adminRoute?.section === 'permissions') {
    return <RolesPermissionsPage {...props} initialTab="permissions" activeSectionId="permissions" sections={facilitySections} />
  }
  if (adminRoute?.section === 'roles-permissions') {
    return <RolesPermissionsPage {...props} initialTab="roles" activeSectionId="roles-permissions" showTabs sections={facilitySections} />
  }
  if (section && allowed) return <FacilityContent {...props} />
  return <AppShell sections={facilitySections} session={session} onSignOut={onSignOut}>
    <section className="access-state" aria-labelledby="access-title">
      <h1 id="access-title">{allowed ? link.label : section || link ? 'Access denied' : 'Không tìm thấy trang'}</h1>
      <p>{allowed ? 'Chức năng này chưa được triển khai trong phiên bản hiện tại.' : section || link ? 'Bạn không có quyền truy cập tài nguyên này.' : 'Đường dẫn không tồn tại.'}</p>
      {home && <RouteLink className="button button-primary" to={home}>Về trang được phép truy cập</RouteLink>}
    </section>
  </AppShell>
}

function FacilityContent({ session, onExpired, onSignOut }) {
  const pathname = usePathname()
  const route = getFacilityRoute(pathname)
  const [version, setVersion] = useState(0)
  const [searchOpen, setSearchOpen] = useState(false)
  const [notice, setNotice] = useState(null)
  const { accessToken } = session
  const branchRequest = useFacilityRequest(loadBranches, { version, accessToken, onExpired })
  const departmentRequest = useFacilityRequest(loadDepartments, { version, accessToken, onExpired })
  const roomRequest = useFacilityRequest(loadRooms, { version, accessToken, onExpired })
  const catalog = createCatalog(
    branchRequest.data ?? emptyCatalog.branches,
    departmentRequest.data ?? emptyCatalog.departments,
    roomRequest.data ?? emptyCatalog.rooms,
  )
  const requiredRequests = route?.section.id === 'branches'
    ? [branchRequest]
    : route?.section.id === 'departments'
      ? [branchRequest, departmentRequest]
      : [branchRequest, departmentRequest, roomRequest]
  const catalogRequest = requestStatus(requiredRequests)
  const searchRequest = requestStatus([branchRequest, departmentRequest, roomRequest])
  const refresh = () => setVersion((current) => current + 1)

  useEffect(() => {
    if (!notice) return
    const timeout = window.setTimeout(() => setNotice(null), 5000)
    return () => window.clearTimeout(timeout)
  }, [notice])

  function saved(message) {
    refresh()
    setNotice({ message })
  }

  return (
    <AppShell sections={facilitySections} activeSectionId={route?.section.id} session={session}
      onSearch={() => setSearchOpen(true)} onSignOut={onSignOut}>
      <div className="toast-region" aria-live="polite">
        {notice && (
          <div className="toast">
            <span className="toast-mark"><Icon name="check-white" /></span>
            <span>{notice.message}</span>
            <button className="icon-button" type="button" aria-label="Đóng thông báo" onClick={() => setNotice(null)}><Icon name="close" /></button>
          </div>
        )}
      </div>
      {route ? (
        <FacilityPage key={pathname} {...route} catalog={catalog} catalogRequest={catalogRequest}
          roomDataReady={roomRequest.status === 'success'} version={version}
          accessToken={accessToken} onExpired={onExpired} onRetry={refresh} onSaved={saved} />
      ) : (
        <div className="detail-card page-motion">
          <RequestPanel request={{ status: 'error', error: { status: 404 } }}
            back={<RouteLink className="button button-primary" to={facilitySections[0].path}>Về danh sách chi nhánh</RouteLink>} />
        </div>
      )}
      {searchOpen && <QuickSearch catalog={catalog} request={searchRequest} onRetry={refresh} onDismiss={() => setSearchOpen(false)} />}
    </AppShell>
  )
}
