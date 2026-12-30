import { useState } from 'react'
import { navigate } from '../../app/navigation.js'
import { DeleteDialog } from './components/DeleteDialog.jsx'
import { FacilityDetail } from './components/FacilityDetail.jsx'
import { FacilityList } from './components/FacilityList.jsx'
import { RecordEditor } from './components/RecordEditor.jsx'
import { useFacilityRequest } from './hooks/useFacilityRequest.js'
import { getFacilityRoute } from './model/sections.js'

export function FacilityPage({ section, recordId, catalog, catalogRequest, roomDataReady, version, accessToken, onExpired, onRetry, onSaved }) {
  const [action, setAction] = useState(null)
  const detail = useFacilityRequest(recordId ? section.api.detail : null, { id: recordId, version, accessToken, onExpired })
  const detailView = detail.status === 'success' && section.id !== 'branches' && catalogRequest.status !== 'success'
    ? catalogRequest : detail
  const close = () => setAction(null)
  const edit = (record, mode = 'edit', hasDetail = false) => setAction({ mode, record, hasDetail })
  const remove = (record) => setAction({ mode: 'delete', record })

  function finish(message) {
    close()
    onSaved(message)
    const currentRoute = getFacilityRoute(window.location.pathname)
    if (action.mode === 'delete' && recordId && currentRoute?.section.id === section.id && currentRoute.recordId === recordId) {
      navigate(section.path)
    }
  }

  return (
    <>
      {recordId ? (
        <FacilityDetail section={section} request={detailView} catalog={catalog} catalogReady={roomDataReady}
          onRetry={onRetry} onEdit={edit} onRemove={remove} />
      ) : (
        <FacilityList key={section.id} section={section} catalog={catalog} request={catalogRequest} onRetry={onRetry}
          onAdd={() => setAction({ mode: 'create' })} onEdit={edit} onRemove={remove} />
      )}
      {action?.mode === 'delete' ? (
        <DeleteDialog section={section} record={action.record} catalog={catalog} accessToken={accessToken}
          onExpired={onExpired} onDismiss={close} onRemoved={finish} />
      ) : action && (
        <RecordEditor key={action.mode + '/' + (action.record?.id ?? '')} section={section} action={action}
          catalog={catalog} catalogRequest={catalogRequest} accessToken={accessToken} onRetry={onRetry}
          onExpired={onExpired} onDismiss={close} onSaved={finish} />
      )}
    </>
  )
}
