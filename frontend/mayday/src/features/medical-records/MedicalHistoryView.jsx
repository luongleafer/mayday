import { readListPage } from '../../shared/pagination.js'
import { ListPagination } from '../../shared/ui/ListPagination.jsx'
import { usePagination } from '../../shared/hooks/usePagination.js'
import { useEffect, useState } from 'react'
import { RouteLink } from '../../app/RouteLink.jsx'
import { getRouteState, navigate } from '../../app/navigation.js'
import { patientErrorMessage, patientsApi } from '../patients/api/patients.js'
import { MatchText } from '../../shared/ui/MatchText.jsx'
import { formatPatientCode, formatPhoneDisplay } from '../patients/model/patients.js'
import { medicalRecordErrorMessage, medicalRecordsApi } from './api/medicalRecords.js'
import { StatusBadge } from './components/StatusBadge.jsx'
import {
  formatDateTime,
  formatRecordCode,
  isPatientOnly,
} from './model/medicalRecords.js'

export function MedicalHistoryView({
  session,
  mode, // 'history-lookup' | 'history' | 'my-records' | 'my-history'
  patientId: routePatientId,
  onExpired,
  api = medicalRecordsApi,
  patientApi = patientsApi,
}) {
  const patientSelf = mode === 'my-records' || mode === 'my-history' || isPatientOnly(session)
  const effectivePatientId = patientSelf ? session.userId : routePatientId
  const routeState = getRouteState()
  const initialPatient = patientSelf
    ? {
        user_id: session.userId,
        full_name: session.user?.full_name || 'Bệnh nhân',
        phone: session.user?.phone || '',
      }
    : routeState?.patient && String(routeState.patient.user_id) === String(effectivePatientId)
      ? routeState.patient
      : null

  const [patientInfo, setPatientInfo] = useState(initialPatient)
  const [lookupInput, setLookupInput] = useState('')
  const [lookupResults, setLookupResults] = useState([])
  const [lookupStatus, setLookupStatus] = useState('idle')
  const [lookupError, setLookupError] = useState('')

  const { page, setPage, pageSize, changePageSize } = usePagination()
  const [version, setVersion] = useState(0)
  const [state, setState] = useState({ status: effectivePatientId ? 'loading' : 'idle', items: [], error: null })
  const [summaries, setSummaries] = useState({})

  useEffect(() => {
    if (!effectivePatientId) return
    const controller = new AbortController()
    let active = true

    api.history(effectivePatientId, { page, limit: pageSize }, { accessToken: session.accessToken, signal: controller.signal, returnEnvelope: true })
      .then((data) => {
        if (!active) return
        const { items, totalRecords } = readListPage(data)
        setState({ status: 'success', items, totalRecords, error: null })

        // Enrich patient_name / created_at from summary if missing
        const idsToFetch = items
          .filter((item) => (!item.patient_name || !item.created_at) && item.medical_record_id)
          .map((item) => item.medical_record_id)

        if (idsToFetch.length > 0) {
          Promise.allSettled(
            idsToFetch.map((id) =>
              api.summary(id, { accessToken: session.accessToken, signal: controller.signal })
                .then((summary) => [String(id), summary]),
            ),
          ).then((results) => {
            if (!active) return
            const next = {}
            for (const res of results) {
              if (res.status === 'fulfilled' && res.value?.[1]) {
                next[res.value[0]] = res.value[1]
              }
            }
            if (Object.keys(next).length > 0) {
              setSummaries((current) => ({ ...current, ...next }))
            }
          })
        }
      })
      .catch((error) => {
        if (!active || error.name === 'AbortError') return
        if (error.status === 401) {
          onExpired?.(session.accessToken)
          return
        }
        setState({ status: 'error', items: [], error })
      })

    return () => {
      active = false
      controller.abort()
    }
  }, [effectivePatientId, page, pageSize, version, session.accessToken, onExpired, api])

  const [resultQuery, setResultQuery] = useState('')

  async function handleLookupSubmit(event) {
    event.preventDefault()
    const trimmed = lookupInput.trim()
    if (/^[1-9]\d*$/.test(trimmed)) {
      navigate(`/medical-history/${trimmed}`)
      return
    }
    setLookupStatus('loading')
    setLookupError('')
    try {
      const { items } = await patientApi.search(
        { keyword: trimmed, page: 1, limit: 10 },
        { accessToken: session.accessToken },
      )
      setLookupResults(items)
      setResultQuery(trimmed)
      setLookupStatus('success')
    } catch (error) {
      if (error.status === 401) {
        onExpired?.(session.accessToken)
        return
      }
      setLookupError(patientErrorMessage(error))
      setLookupStatus('error')
    }
  }

  // Staff landing on /medical-history without a patientId
  if (!patientSelf && !effectivePatientId) {
    return (
      <div className="mr-page page-motion">
        <nav className="breadcrumb" aria-label="Đường dẫn">
          <span>Bệnh nhân &amp; bệnh án</span>
          <span aria-hidden="true">›</span>
          <strong>Lịch sử khám</strong>
        </nav>

        <header className="mr-heading">
          <div>
            <h1>Lịch sử khám</h1>
            <p>Tra cứu lịch sử các lần khám và bệnh án của từng bệnh nhân.</p>
          </div>
          <RouteLink className="button button-secondary" to="/patients">
            Về danh sách bệnh nhân
          </RouteLink>
        </header>

        <section className="mr-card mr-patient-picker">
          <h2>Chọn bệnh nhân để xem lịch sử khám</h2>
          <form className="mr-inline-search" onSubmit={handleLookupSubmit}>
            <input
              className="text-input"
              type="search"
              placeholder="Nhập tên, số điện thoại hoặc mã số bệnh nhân"
              value={lookupInput}
              onChange={(event) => setLookupInput(event.target.value)}
            />
            <button className="button button-primary" type="submit" disabled={lookupStatus === 'loading'}>
              {lookupStatus === 'loading' ? 'Đang tìm…' : 'Tra cứu'}
            </button>
          </form>
          {lookupError && <p className="field-error">{lookupError}</p>}
          {lookupResults.length > 0 && (
            <ul className="mr-picker-list">
              {lookupResults.map((patient) => (
                <li key={patient.user_id}>
                  <div>
                    <strong><MatchText query={resultQuery}>{patient.full_name}</MatchText></strong>
                    <span>{formatPatientCode(patient.user_id)} • <MatchText query={resultQuery}>{formatPhoneDisplay(patient.phone)}</MatchText></span>
                  </div>
                  <button
                    className="button button-secondary"
                    type="button"
                    onClick={() => {
                      setPatientInfo(patient)
                      navigate(`/medical-history/${patient.user_id}`, { patient })
                    }}
                  >
                    Xem lịch sử
                  </button>
                </li>
              ))}
            </ul>
          )}
          {lookupStatus === 'success' && lookupResults.length === 0 && (
            <p className="mr-muted">Không tìm thấy bệnh nhân phù hợp với từ khóa vừa nhập.</p>
          )}
        </section>
      </div>
    )
  }

  // Patient account without userId in token/profile
  if (patientSelf && !effectivePatientId) {
    return (
      <div className="mr-page page-motion">
        <section className="mr-card mr-state-card" role="alert">
          <h2>Không xác định được tài khoản bệnh nhân</h2>
          <p>Phiên đăng nhập hiện tại không có mã định danh bệnh nhân. Vui lòng đăng nhập lại.</p>
        </section>
      </div>
    )
  }

  const firstSummaryName = Object.values(summaries).find((s) => s?.patient_name)?.patient_name
  const displayName = patientInfo?.full_name || firstSummaryName || `Bệnh nhân #${effectivePatientId}`
  const displayCode = formatPatientCode(effectivePatientId)
  const displayPhone = patientInfo?.phone ? formatPhoneDisplay(patientInfo.phone) : ''
  const subtitleText = [displayName, displayCode, displayPhone].filter(Boolean).join(' • ')

  const createPath = patientSelf
    ? '/my-medical-record/new'
    : `/patients/${effectivePatientId}/medical-records/new`

  const isForbidden = state.status === 'error'
    && (String(state.error?.code) === '3106' || state.error?.status === 403)

  if (isForbidden) {
    return (
      <div className="mr-page page-motion">
        <nav className="breadcrumb" aria-label="Đường dẫn">
          <span>Hồ sơ của tôi</span>
          <span aria-hidden="true">›</span>
          <strong>Bệnh án của tôi</strong>
        </nav>
        <header className="mr-heading">
          <div>
            <h1>Không có quyền truy cập</h1>
            <p>Thông tin hồ sơ không được hiển thị.</p>
          </div>
        </header>
        <section className="mr-card mr-state-card" role="alert">
          <h2>Bạn chỉ có thể xem hồ sơ của mình</h2>
          <p>Vui lòng quay về bệnh án của bạn để tiếp tục.</p>
          <RouteLink className="button button-primary" to="/my-medical-record">
            Về bệnh án của tôi
          </RouteLink>
        </section>
      </div>
    )
  }

  const pageTitle = mode === 'my-records' ? 'Bệnh án của tôi' : 'Lịch sử khám'

  return (
    <div className="mr-page page-motion">
      <nav className="breadcrumb" aria-label="Đường dẫn">
        {mode === 'my-records' ? (
          <>
            <span>Hồ sơ của tôi</span>
            <span aria-hidden="true">›</span>
            <strong>Bệnh án của tôi</strong>
          </>
        ) : mode === 'my-history' ? (
          <>
            <span>Hồ sơ của tôi</span>
            <span aria-hidden="true">›</span>
            <strong>Lịch sử của tôi</strong>
          </>
        ) : (
          <>
            <span>Bệnh nhân &amp; bệnh án</span>
            <span aria-hidden="true">›</span>
            <RouteLink to="/medical-history">Lịch sử khám</RouteLink>
            <span aria-hidden="true">›</span>
            <strong>Chi tiết lịch sử bệnh nhân {displayCode}</strong>
          </>
        )}
      </nav>

      <header className="mr-heading">
        <div>
          <h1>{pageTitle}</h1>
          <p>{subtitleText}</p>
        </div>
      </header>

      <div className="mr-action-bar">
        {mode === 'my-history' && (
          <RouteLink className="button button-secondary" to="/my-medical-record">
            Về bệnh án của tôi
          </RouteLink>
        )}
        {!patientSelf && (
          <RouteLink className="button button-secondary" to="/patients">
            Về bệnh nhân
          </RouteLink>
        )}
        <button
          className="button button-primary"
          type="button"
          onClick={() => navigate(createPath, patientInfo ? { patient: patientInfo } : null)}
        >
          Tạo bệnh án
        </button>
      </div>

      {state.status === 'loading' && (
        <section className="mr-card mr-state-card" role="status">
          <p>Đang tải danh sách bệnh án…</p>
        </section>
      )}

      {state.status === 'error' && !isForbidden && (
        <section className="mr-card mr-state-card" role="alert">
          <h2>Không thể tải lịch sử khám</h2>
          <p>{medicalRecordErrorMessage(state.error)}</p>
          <button
            className="button button-secondary"
            type="button"
            onClick={() => {
              setState((current) => ({ ...current, status: 'loading', error: null }))
              setVersion((v) => v + 1)
            }}
          >
            Thử lại
          </button>
        </section>
      )}

      {state.status === 'success' && state.items.length === 0 && (
        <section className="mr-card mr-state-card">
          <h2>Chưa có lịch sử khám</h2>
          <p>{displayName} chưa có bệnh án trong hệ thống.</p>
          <button
            className="button button-primary"
            type="button"
            onClick={() => navigate(createPath, patientInfo ? { patient: patientInfo } : null)}
          >
            Tạo bệnh án
          </button>
        </section>
      )}

      {state.status === 'success' && state.items.length > 0 && (
        <>
          <p className="mr-muted mr-count-line">
            {state.items.length} bệnh án • Mới nhất trước
          </p>
          <div className="mr-history-list">
            {state.items.map((record) => {
              const summary = summaries[String(record.medical_record_id)]
              const code = formatRecordCode(record.medical_record_id)
              const name = record.patient_name || summary?.patient_name || displayName
              const createdAt = formatDateTime(record.created_at || summary?.created_at)
              const doctor = record.assigned_doctor_name
                || (record.assigned_doctor_id ? `Bác sĩ #${record.assigned_doctor_id}` : 'Chưa có bác sĩ phụ trách')
              const detailLink = patientSelf
                ? `/my-medical-record/${record.medical_record_id}`
                : `/medical-records/${record.medical_record_id}`

              return (
                <article key={record.medical_record_id} className="mr-card mr-history-card">
                  <div className="mr-history-card-top">
                    <h3>
                      <RouteLink className="mr-code-link" to={detailLink}>
                        {code} · {name}
                      </RouteLink>
                    </h3>
                    <StatusBadge status={record.status} variant={patientSelf ? 'list' : 'default'} />
                  </div>
                  <p className="mr-muted">
                    Ngày tạo: {createdAt} &nbsp;•&nbsp; Bác sĩ phụ trách: {doctor}
                  </p>
                  <RouteLink className="mr-detail-link" to={detailLink}>
                    Xem chi tiết bệnh án
                  </RouteLink>
                </article>
              )
            })}
          </div>
        </>
      )}
      {state.status === 'success' && <ListPagination page={page} pageSize={pageSize}
        totalItems={state.totalRecords} rowCount={state.items.length} hasNext={state.items.length === pageSize} itemLabel="bệnh án"
        onPageChange={value => { setState(current => ({ ...current, status: 'loading' })); setPage(value) }}
        onPageSizeChange={value => { setState(current => ({ ...current, status: 'loading' })); changePageSize(value) }} />}
    </div>
  )
}
