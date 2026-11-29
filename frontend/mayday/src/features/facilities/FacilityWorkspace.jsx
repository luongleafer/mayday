import { useEffect, useState } from 'react'
import { AppShell } from '../../app/AppShell.jsx'
import { usePathname } from '../../app/navigation.js'
import { RouteLink } from '../../app/RouteLink.jsx'
import { Icon } from '../../shared/ui/Icon.jsx'
import { FacilityPage } from './FacilityPage.jsx'
import { loadBranches, loadDepartments, loadRooms } from './api/catalog.js'
import { QuickSearch } from './components/QuickSearch.jsx'
import { RequestPanel } from './components/RequestPanel.jsx'
import { useFacilityRequest } from './hooks/useFacilityRequest.js'
import { createCatalog } from './model/rows.js'
import { facilitySections, getFacilityRoute } from './model/sections.js'
import './facilities.css'

const emptyCatalog = createCatalog([], [], [])

function requestStatus(requests) {
  const failed = requests.find((request) => request.status === 'error')
  if (failed) return failed
  return requests.every((request) => request.status === 'success')
    ? { status: 'success' }
    : { status: 'loading' }
}

export function FacilityWorkspace({ session, onExpired, onSignOut }) {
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
