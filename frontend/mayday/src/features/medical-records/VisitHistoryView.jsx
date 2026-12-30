import { useEffect, useState } from 'react'
import { RouteLink } from '../../app/RouteLink.jsx'
import { getRouteState } from '../../app/navigation.js'
import { canFinishVisitSession, formatDateOnly, formatRecordCode } from './model/medicalRecords.js'
import { medicalRecordErrorMessage } from './api/medicalRecords.js'
import { FinishVisitModal } from './components/FinishVisitModal.jsx'
import { PageSizeSelect, PaginationNumbers } from '../../shared/ui/PaginationNumbers.jsx'

const PAGE_LIMIT = 10

export function VisitHistoryView({ session, patientId, patientSelf, sessionId, api, onExpired }) {
  const [page, setPage] = useState(1)
  const [pageSize, setPageSize] = useState(PAGE_LIMIT)
  const [version, setVersion] = useState(0)
  const [finishOpen, setFinishOpen] = useState(false)
  const [banner, setBanner] = useState(null)
  const [state, setState] = useState({ status: 'loading', data: null, error: null })

  useEffect(() => {
    if (!sessionId && !patientId) return undefined
    const controller = new AbortController()
    let active = true
    const options = { accessToken: session.accessToken, signal: controller.signal }
    const request = sessionId
      ? api.visitDetail(sessionId, options)
      : api.visits(patientId, { page, limit: pageSize }, options)

    request
      .then((data) => {
        if (active) setState({ status: 'success', data, error: null })
      })
      .catch((error) => {
        if (!active || error.name === 'AbortError') return
        if (error.status === 401) onExpired?.(session.accessToken)
        else setState({ status: 'error', data: null, error })
      })

    return () => {
      active = false
      controller.abort()
    }
  }, [session.accessToken, patientId, sessionId, page, pageSize, version, api, onExpired])

  const detail = sessionId ? state.data : null
  const items = !sessionId && Array.isArray(state.data) ? state.data : []
  const showFinishVisit = Boolean(sessionId) && state.status === 'success' && canFinishVisitSession(session, detail, patientSelf)
  const followUpDate = detail?.follow_up_date || detail?.next_date
  const instructionsText = detail?.instructions || detail?.instruction || ''
  const routePatient = getRouteState()?.patient
  const detailPatientId = detail?.patient_id || patientId
  const historyPath = patientSelf ? '/my-history' : detailPatientId ? `/medical-history/${detailPatientId}` : '/medical-history'
  const recordsPath = patientSelf ? '/my-medical-record' : '/medical-records'
  const title = sessionId ? 'Chi tiết phiên khám' : patientSelf ? 'Lịch sử khám của tôi' : 'Lịch sử phiên khám'
  const denied = state.error?.status === 403 || ['1009', '3106'].includes(String(state.error?.code))
  const visitPath = (id) => `${patientSelf ? '/my-history/visits/' : '/medical-history/visits/'}${id}`
  const retry = () => {
    setState({ status: 'loading', data: null, error: null })
    setVersion((current) => current + 1)
  }

  if (!sessionId && !patientId) {
    return (
      <section className="mr-card mr-state-card" role="alert">
        <h1>Chưa xác định được bệnh nhân</h1>
        <p>Vui lòng đăng nhập lại để xem lịch sử của bạn.</p>
      </section>
    )
  }

  return (
    <div className="mr-page page-motion">
      <nav className="breadcrumb" aria-label="Đường dẫn">
        <RouteLink to={sessionId ? historyPath : patientSelf ? '/my-medical-record' : '/medical-history'}>
          {sessionId ? 'Lịch sử khám' : patientSelf ? 'Bệnh án của tôi' : 'Tra cứu bệnh nhân'}
        </RouteLink>
        <span aria-hidden="true">›</span>
        <strong>{title}</strong>
      </nav>

      <header className="mr-heading">
        <div>
          <h1>{title}</h1>
          <p>
            {sessionId
              ? 'Thông tin được ghi nhận trong một lần khám.'
              : routePatient?.full_name || (patientSelf ? 'Các lần khám đã được ghi nhận, mới nhất trước.' : `Bệnh nhân #${patientId} · Các lần khám mới nhất trước`)}
          </p>
        </div>
        <div className="mr-heading-actions">
          {showFinishVisit && (
            <button
              className="button button-primary"
              type="button"
              onClick={() => setFinishOpen(true)}
            >
              Kết thúc phiên khám
            </button>
          )}
          <RouteLink className="button button-secondary" to={sessionId ? historyPath : recordsPath}>
            {sessionId ? 'Về lịch sử khám' : 'Xem hồ sơ bệnh án'}
          </RouteLink>
        </div>
      </header>

      {banner && (
        <div className={`mr-banner mr-banner-${banner.tone || 'success'}`} role={banner.tone === 'error' ? 'alert' : 'status'}>
          <span>{banner.text}</span>
          <button
            className="mr-banner-close"
            type="button"
            aria-label="Đóng thông báo"
            onClick={() => setBanner(null)}
          >
            ×
          </button>
        </div>
      )}

      {state.status === 'loading' && (
        <section className="mr-card mr-state-card" role="status">
          {sessionId ? 'Đang tải chi tiết phiên khám…' : 'Đang tải lịch sử phiên khám…'}
        </section>
      )}

      {state.status === 'error' && (
        <section className="mr-card mr-state-card" role="alert">
          <h2>{denied ? 'Bạn không có quyền xem phiên khám này' : state.error.status === 404 ? 'Không tìm thấy dữ liệu phiên khám' : 'Chưa tải được thông tin phiên khám'}</h2>
          <p>{denied ? 'Vui lòng dùng tài khoản được cấp quyền. Bệnh nhân chỉ xem được lịch sử của mình.' : medicalRecordErrorMessage(state.error)}</p>
          {!denied && <button type="button" className="button button-secondary" onClick={retry}>Thử lại</button>}
        </section>
      )}

      {state.status === 'success' && !sessionId && (
        <>
          {!items.length ? (
            <section className="mr-card mr-state-card">
              <h2>{page > 1 ? 'Đã hết danh sách phiên khám' : 'Chưa có phiên khám'}</h2>
              <p>{page > 1 ? 'Quay lại trang trước để xem các phiên đã tải.' : 'Hồ sơ bệnh án có thể đã được tạo nhưng chưa phát sinh phiên khám.'}</p>
            </section>
          ) : (
            <>
              <p className="mr-muted" role="status">Trang {page} · {items.length} phiên khám</p>
              <div className="mr-history-list">
                {items.map((visit) => (
                  <article key={visit.medical_session_id} className="mr-card mr-history-card">
                    <div className="mr-history-card-top">
                      <h2>
                        <RouteLink to={visitPath(visit.medical_session_id)}>
                          Phiên khám #{visit.medical_session_id}{visit.visit_number != null ? ` · Lần ${visit.visit_number}` : ''}
                        </RouteLink>
                      </h2>
                      <span>{formatDateOnly(visit.visit_date)}</span>
                    </div>
                    <p>Bác sĩ: {visit.doctor_name || (visit.doctor_id ? `#${visit.doctor_id}` : 'Chưa ghi nhận')} · Hồ sơ {formatRecordCode(visit.medical_record_id)}</p>
                    <p className="visit-summary">{visit.summary || 'Chưa có tóm tắt buổi khám.'}</p>
                    {visit.follow_up_date && <p>Hẹn tái khám: <strong>{formatDateOnly(visit.follow_up_date)}</strong></p>}
                    <RouteLink className="button button-secondary" to={visitPath(visit.medical_session_id)}>Xem chi tiết phiên khám</RouteLink>
                  </article>
                ))}
              </div>
            </>
          )}
          <footer className="mr-list-footer">
            <PageSizeSelect
              label="Số phiên mỗi trang"
              value={pageSize}
              onChange={(nextSize) => {
                setState({ status: 'loading', data: null, error: null })
                setPage(1)
                setPageSize(nextSize)
              }}
            />
            <span className="mr-muted">
              {items.length
                ? `Hiển thị ${(page - 1) * pageSize + 1}–${(page - 1) * pageSize + items.length} phiên khám`
                : '0 phiên khám'}
            </span>
            <nav className="patients-pagination-controls" aria-label="Phân trang lịch sử khám">
              <button className="button button-secondary patients-page-btn" type="button" disabled={page <= 1} onClick={() => { setState({ status: 'loading', data: null, error: null }); setPage((current) => current - 1) }}>Trang trước</button>
              <div className="patients-page-numbers">
                <PaginationNumbers
                  currentPage={page}
                  totalPages={items.length >= pageSize ? page + 1 : page}
                  buttonClass="patients-page-num"
                  onPageChange={(nextPage) => { setState({ status: 'loading', data: null, error: null }); setPage(nextPage) }}
                />
              </div>
              <button className="button button-secondary patients-page-btn" type="button" disabled={items.length < pageSize} onClick={() => { setState({ status: 'loading', data: null, error: null }); setPage((current) => current + 1) }}>Trang sau</button>
            </nav>
          </footer>
        </>
      )}

      {state.status === 'success' && sessionId && detail && (
        <>
          <section className="mr-card">
            <h2>Thông tin phiên khám #{detail.medical_session_id}</h2>
            <dl className="mr-meta-grid">
              <div><dt>Ngày khám</dt><dd>{formatDateOnly(detail.visit_date)}</dd></div>
              <div><dt>Lần khám</dt><dd>{detail.visit_number ?? 'Chưa ghi nhận'}</dd></div>
              <div><dt>Bác sĩ</dt><dd>{detail.doctor_name || (detail.doctor_id ? `Bác sĩ #${detail.doctor_id}` : 'Chưa ghi nhận')}</dd></div>
              <div><dt>Loại bệnh án</dt><dd>{detail.record_type === 'CAP' ? 'Cấp tính' : detail.record_type === 'MAN' ? 'Mạn tính' : detail.record_type || 'Chưa ghi nhận'}</dd></div>
              <div><dt>Hồ sơ bệnh án</dt><dd><RouteLink to={`${patientSelf ? '/my-medical-record/' : '/medical-records/'}${detail.medical_record_id}`}>{formatRecordCode(detail.medical_record_id)}</RouteLink></dd></div>
              <div><dt>Hẹn tái khám</dt><dd>{followUpDate ? formatDateOnly(followUpDate) : 'Chưa có lịch hẹn'}</dd></div>
            </dl>
          </section>
          <section className="mr-card"><h2>Tóm tắt buổi khám</h2><p className="visit-summary">{detail.summary || 'Chưa có tóm tắt buổi khám.'}</p></section>
          {detail.planned && (
            <section className="mr-card"><h2>Hướng xử trí lần sau</h2><p className="visit-summary">{detail.planned}</p></section>
          )}
          <section className="mr-card"><h2>Chỉ dẫn của bác sĩ</h2><p className="visit-summary">{instructionsText || 'Chưa có chỉ dẫn được ghi nhận.'}</p></section>
        </>
      )}

      {finishOpen && sessionId && detail && (
        <FinishVisitModal
          sessionId={sessionId}
          detail={detail}
          session={session}
          api={api}
          onExpired={onExpired}
          onDismiss={() => setFinishOpen(false)}
          onFinished={() => {
            setFinishOpen(false)
            setBanner({ tone: 'success', text: `Đã kết thúc phiên khám #${sessionId}.` })
            setState({ status: 'loading', data: null, error: null })
            setVersion((current) => current + 1)
          }}
        />
      )}
    </div>
  )
}
