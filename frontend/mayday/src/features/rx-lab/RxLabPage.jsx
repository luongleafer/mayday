import { AppShell } from '../../app/AppShell.jsx'
import { canAccess } from '../../app/permissions.js'
import { navigate, usePathname } from '../../app/navigation.js'
import { parseRxLabRoute } from './model/rxLab.js'
import { PrescriptionsView } from './PrescriptionsView.jsx'
import { LabRequestsView } from './LabRequestsView.jsx'
import { LabResultsView } from './LabResultsView.jsx'
import './rx-lab.css'

const VIEW_PERMISSIONS = {
  prescriptions: 'prescriptions:view',
  'lab-requests': 'lab-requests:view',
  'lab-results': 'lab-results:view',
}

export function RxLabPage({ session, sections, onSignOut, onExpired }) {
  const pathname = usePathname()
  const route = parseRxLabRoute(pathname)

  if (!route) return null

  const requiredPerm = VIEW_PERMISSIONS[route.view]
  const allowed = canAccess(session, requiredPerm)

  return (
    <AppShell
      session={session}
      sections={sections}
      activePath={`/${route.view}`}
      onSignOut={onSignOut}
    >
      {!allowed ? (
        <div className="card rxlab-state-card" role="alert">
          <h2>Không có quyền truy cập</h2>
          <p>Tài khoản hiện tại không có quyền truy cập chức năng này.</p>
          <button
            type="button"
            className="btn-secondary"
            onClick={() => navigate('/dashboard')}
          >
            Về trang tổng quan
          </button>
        </div>
      ) : route.view === 'prescriptions' ? (
        <PrescriptionsView key={route.recordId}
          session={session}
          routeRecordId={route.recordId}
          onExpired={onExpired}
        />
      ) : route.view === 'lab-requests' ? (
        <LabRequestsView key={route.recordId}
          session={session}
          routeRecordId={route.recordId}
          onExpired={onExpired}
        />
      ) : (
        <LabResultsView key={route.recordId}
          session={session}
          routeRecordId={route.recordId}
          onExpired={onExpired}
        />
      )}
    </AppShell>
  )
}
