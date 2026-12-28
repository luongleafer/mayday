import { AppShell } from '../../app/AppShell.jsx'
import { RouteLink } from '../../app/RouteLink.jsx'
import { usePathname } from '../../app/navigation.js'
import { canAccess, getHomePath } from '../../app/permissions.js'
import { medicalRecordsApi } from './api/medicalRecords.js'
import { CompleteMedicalRecordView } from './CompleteMedicalRecordView.jsx'
import { CreateMedicalRecordView } from './CreateMedicalRecordView.jsx'
import { MedicalHistoryView } from './MedicalHistoryView.jsx'
import { VisitHistoryView } from './VisitHistoryView.jsx'
import { MedicalRecordAnswersView } from './MedicalRecordAnswersView.jsx'
import { MedicalRecordDetailView } from './MedicalRecordDetailView.jsx'
import { MedicalRecordListView } from './MedicalRecordListView.jsx'
import { isPatientOnly, parseMedicalRecordRoute } from './model/medicalRecords.js'
import './medical-records.css'

function activeNavId(route) {
  if (!route) return undefined
  if (route.view === 'visit-detail') return route.scope === 'patient' ? 'my-history' : 'medical-history'
  if (route.view === 'history' || route.view === 'history-lookup') return 'medical-history'
  if (route.view === 'my-history') return 'my-history'
  if (route.scope === 'patient') return 'my-medical-record'
  return 'medical-records'
}

export function MedicalRecordsPage({ session, sections, onSignOut, onExpired = () => {}, api = medicalRecordsApi }) {
  const pathname = usePathname()
  const route = parseMedicalRecordRoute(pathname)
  const homePath = getHomePath(session, sections) || '/dashboard'
  const patientOnly = isPatientOnly(session)

  const staffAllowed = canAccess(session, 'medical-records:view')
  const historyAllowed = canAccess(session, 'medical-history:view')
  const myRecordsAllowed = canAccess(session, 'my-medical-record:view')
  const myHistoryAllowed = canAccess(session, 'my-history:view')

  function isRouteAuthorized(r) {
    if (!r) return false
    if (r.view === 'visit-detail') return r.scope === 'patient'
      ? patientOnly
      : session.roles.includes('doctor')
    if (r.scope === 'patient') {
      if (r.view === 'my-history') return myHistoryAllowed || myRecordsAllowed
      return myRecordsAllowed
    }
    if (r.view === 'history' || r.view === 'history-lookup') return historyAllowed
    return staffAllowed
  }

  let content
  if (!route) {
    content = (
      <section className="mr-card mr-state-card">
        <h2>Không tìm thấy trang</h2>
        <p>Đường dẫn không tồn tại.</p>
        <RouteLink className="button button-primary" to={homePath}>Về trang được cấp quyền</RouteLink>
      </section>
    )
  } else if (!isRouteAuthorized(route)) {
    content = (
      <div className="mr-page page-motion">
        <header className="mr-heading">
          <div>
            <h1>Không có quyền truy cập</h1>
            <p>Thông tin hồ sơ không được hiển thị.</p>
          </div>
        </header>
        <section className="mr-card mr-state-card" role="alert">
          <h2>{patientOnly ? 'Bạn chỉ có thể xem hồ sơ của mình' : 'Bạn không có quyền truy cập chức năng này'}</h2>
          <p>{patientOnly ? 'Vui lòng quay về bệnh án của bạn để tiếp tục.' : 'Vui lòng quay lại trang được cấp quyền.'}</p>
          <RouteLink className="button button-primary" to={patientOnly ? '/my-medical-record' : homePath}>
            {patientOnly ? 'Về bệnh án của tôi' : 'Về trang được cấp quyền'}
          </RouteLink>
        </section>
      </div>
    )
  } else if (route.view === 'visit-detail') {
    content = (
      <VisitHistoryView
        key={pathname}
        session={session}
        patientId={route.scope === 'patient' ? session.userId : route.patientId}
        patientSelf={route.scope === 'patient'}
        sessionId={route.sessionId}
        api={api}
        onExpired={onExpired}
      />
    )
  } else if (['history', 'my-history'].includes(route.view) && canAccess(session, 'visits:view')) {
    content = (
      <VisitHistoryView
        key={pathname}
        session={session}
        patientId={route.scope === 'patient' ? session.userId : route.patientId}
        patientSelf={route.scope === 'patient'}
        api={api}
        onExpired={onExpired}
      />
    )
  } else if (route.view === 'list') {
    content = <MedicalRecordListView key={pathname} session={session} onExpired={onExpired} api={api} />
  } else if (route.view === 'create') {
    content = (
      <CreateMedicalRecordView
        key={pathname}
        session={session}
        patientId={route.patientId}
        scope={route.scope}
        onExpired={onExpired}
        api={api}
      />
    )
  } else if (route.view === 'detail') {
    content = (
      <MedicalRecordDetailView
        key={pathname}
        session={session}
        recordId={route.recordId}
        scope={route.scope}
        onExpired={onExpired}
        api={api}
      />
    )
  } else if (route.view === 'complete') {
    content = (
      <CompleteMedicalRecordView
        key={pathname}
        session={session}
        recordId={route.recordId}
        onExpired={onExpired}
        api={api}
      />
    )
  } else if (route.view === 'answers') {
    content = (
      <MedicalRecordAnswersView
        key={pathname}
        session={session}
        recordId={route.recordId}
        scope={route.scope}
        onExpired={onExpired}
        api={api}
      />
    )
  } else {
    content = (
      <MedicalHistoryView
        key={pathname}
        session={session}
        mode={route.view}
        patientId={route.patientId}
        onExpired={onExpired}
        api={api}
      />
    )
  }

  return (
    <AppShell
      sections={sections}
      activeSectionId={activeNavId(route)}
      session={session}
      onSignOut={onSignOut}
    >
      {content}
    </AppShell>
  )
}
