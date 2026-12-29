import { useEffect, useState } from 'react'
import { RouteLink } from '../../app/RouteLink.jsx'
import { getRouteState, navigate } from '../../app/navigation.js'
import { ActionsMenu } from '../../shared/ui/ActionsMenu.jsx'
import { PageSizeSelect, PaginationNumbers } from '../../shared/ui/PaginationNumbers.jsx'
import { paginationBounds } from '../patients/model/patients.js'
import { medicalRecordErrorMessage, medicalRecordsApi } from './api/medicalRecords.js'
import { StatusBadge } from './components/StatusBadge.jsx'
import { MedicalRecordSearch } from './components/MedicalRecordSearch.jsx'
import {
  STATUS_FILTERS,
  formatDateOnly,
  formatRecordCode,
  getStatusMeta,
} from './model/medicalRecords.js'

const PAGE_LIMIT = 10

export function MedicalRecordListView({ session, onExpired, api = medicalRecordsApi }) {
  const initialFlash = getRouteState()?.flash || null
  const [flash, setFlash] = useState(initialFlash)
  const [statusFilter, setStatusFilter] = useState('')
  const [page, setPage] = useState(1)
  const [pageSize, setPageSize] = useState(PAGE_LIMIT)
  const [patientFilter, setPatientFilter] = useState(null)
  const [version, setVersion] = useState(0)
  const [state, setState] = useState({ status: 'loading', items: [], totalRecords: 0, error: null })
  const [summaries, setSummaries] = useState({})

  useEffect(() => {
    const controller = new AbortController()
    let active = true

    api.listAll(
      { status: statusFilter || undefined, patientId: patientFilter?.user_id, page, limit: pageSize },
      { accessToken: session.accessToken, signal: controller.signal, returnEnvelope: true },
    )
      .then((envelope) => {
        if (!active) return
        const raw = envelope?.data ?? envelope
        const items = Array.isArray(raw) ? raw : Array.isArray(raw?.items) ? raw.items : []
        const parsedTotal = Number(envelope?.total_records ?? envelope?.total ?? raw?.total_records ?? raw?.total ?? 0)
        const totalRecords = Number.isFinite(parsedTotal) && parsedTotal > 0
          ? parsedTotal
          : (page - 1) * pageSize + items.length
        setState({ status: 'success', items, totalRecords, error: null })

        // Enrich patient_name, assigned_doctor_name, and created_at via medrec06 when missing from list items
        const missingNameIds = items
          .filter((item) => (!item.patient_name || (!item.assigned_doctor_name && item.assigned_doctor_id)) && item.medical_record_id)
          .map((item) => item.medical_record_id)

        if (missingNameIds.length > 0) {
          Promise.allSettled(
            missingNameIds.map((id) =>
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
        setState({ status: 'error', items: [], totalRecords: 0, error })
      })

    return () => {
      active = false
      controller.abort()
    }
  }, [statusFilter, patientFilter, page, pageSize, version, session.accessToken, onExpired, api])

  const activeFilterMeta = statusFilter ? getStatusMeta(statusFilter) : null
  const bounds = paginationBounds(page, pageSize, state.totalRecords, state.items.length)

  return (
    <div className="mr-page page-motion">
      <nav className="breadcrumb" aria-label="Đường dẫn">
        <span>{session.isAdmin ? 'Quản lý bệnh án' : 'Bệnh nhân & bệnh án'}</span>
        <span aria-hidden="true">›</span>
        <strong>Bệnh án</strong>
      </nav>

      <header className="mr-heading">
        <div>
          <h1>Bệnh án</h1>
          <p>Theo dõi và xử lý hồ sơ khám trong toàn viện.</p>
        </div>
        <RouteLink className="button button-primary" to="/medical-records/new">
          Tạo bệnh án
        </RouteLink>
      </header>

      {flash && (
        <div className={`mr-banner mr-banner-${flash.tone || 'success'}`} role="status">
          <span>{flash.text}</span>
          <button
            className="mr-banner-close"
            type="button"
            aria-label="Đóng thông báo"
            onClick={() => setFlash(null)}
          >
            ×
          </button>
        </div>
      )}

      <MedicalRecordSearch session={session} api={api} onExpired={onExpired} patient={patientFilter} onSelect={patient => {
        setState(current => ({ ...current, status: 'loading', error: null }))
        setPage(1)
        setPatientFilter(patient)
      }} />
      <div className="mr-filter-pills" role="group" aria-label="Lọc theo trạng thái">
        {STATUS_FILTERS.map((filter) => (
          <button
            key={filter.value || 'all'}
            type="button"
            className={'mr-filter-pill' + (statusFilter === filter.value ? ' is-active' : '')}
            onClick={() => {
              setState((current) => ({ ...current, status: 'loading', error: null }))
              setPage(1)
              setStatusFilter(filter.value)
            }}
          >
            {filter.label}
          </button>
        ))}
      </div>

      {state.status === 'loading' && (
        <section className="mr-card mr-state-card" role="status">
          <p>Đang tải danh sách bệnh án…</p>
        </section>
      )}

      {state.status === 'error' && (
        <section className="mr-card mr-state-card" role="alert">
          <h2>Không thể tải danh sách bệnh án</h2>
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
          <h2>{patientFilter ? 'Không có bệnh án phù hợp cho bệnh nhân đã chọn' : statusFilter ? 'Không có bệnh án theo bộ lọc' : 'Chưa có bệnh án nào'}</h2>
          <p>
            {statusFilter
              ? `Chưa có bệnh án ${activeFilterMeta?.label} trong danh sách hiện tại.`
              : 'Hệ thống chưa ghi nhận hồ sơ bệnh án nào.'}
          </p>
          {statusFilter ? (
            <button
              className="button button-primary"
              type="button"
              onClick={() => {
                setState((current) => ({ ...current, status: 'loading', error: null }))
                setPage(1)
                setStatusFilter('')
              }}
            >
              Xóa bộ lọc
            </button>
          ) : (
            <RouteLink className="button button-primary" to="/medical-records/new">
              Tạo bệnh án
            </RouteLink>
          )}
        </section>
      )}

      {state.status === 'success' && state.items.length > 0 && (
        <>
          <section className="mr-table-card" aria-label="Bảng danh sách bệnh án">
            <div className="mr-table-wrap">
              <table className="mr-table">
                <thead>
                  <tr>
                    <th>MÃ BỆNH ÁN</th>
                    <th>BỆNH NHÂN</th>
                    <th>TRẠNG THÁI</th>
                    <th>BÁC SĨ PHỤ TRÁCH</th>
                    <th>NGÀY TẠO</th>
                    <th>NGƯỜI TẠO</th>
                    <th className="mr-table-actions-col">Thao tác</th>
                  </tr>
                </thead>
                <tbody>
                  {state.items.map((record) => {
                    const summary = summaries[String(record.medical_record_id)]
                    const code = formatRecordCode(record.medical_record_id)
                    const patientName = record.patient_name
                      || summary?.patient_name
                      || (record.patient_id ? `Bệnh nhân #${record.patient_id}` : '—')
                    const doctorText = record.assigned_doctor_name
                      || summary?.assigned_doctor_name
                      || (record.assigned_doctor_id ? `Bác sĩ #${record.assigned_doctor_id}` : 'Chưa có bác sĩ phụ trách')
                    const createdDate = formatDateOnly(record.created_at || summary?.created_at)
                    const isCompleted = String(record.status).toLowerCase() === 'completed'

                    return (
                      <tr key={record.medical_record_id}>
                        <td>
                          <RouteLink className="mr-code-link" to={`/medical-records/${record.medical_record_id}`}>
                            {code}
                          </RouteLink>
                        </td>
                        <td>{patientName}</td>
                        <td><StatusBadge status={record.status} /></td>
                        <td className={record.assigned_doctor_id ? '' : 'mr-muted'}>{doctorText}</td>
                        <td>{createdDate === '—' ? 'Chưa ghi nhận' : createdDate}</td>
                        <td>{record.created_by_name || summary?.created_by_name || (record.created_by ? `Người dùng #${record.created_by}` : 'Chưa ghi nhận')}</td>
                        <td className="mr-row-icons">
                          <ActionsMenu label={code} actions={[
                            { label: isCompleted ? 'Xem phiếu trả lời (chỉ đọc)' : 'Phiếu trả lời', onSelect: () => { navigate(`/medical-records/${record.medical_record_id}/answers`) } },
                            { label: 'Xem chi tiết bệnh án', onSelect: () => { navigate(`/medical-records/${record.medical_record_id}`) } },
                          ]} />
                        </td>
                      </tr>
                    )
                  })}
                </tbody>
              </table>
            </div>
          <footer className="mr-list-footer">
            <PageSizeSelect
              label="Số bệnh án mỗi trang"
              value={pageSize}
              onChange={(nextSize) => {
                setState((current) => ({ ...current, status: 'loading', error: null }))
                setPage(1)
                setPageSize(nextSize)
              }}
            />
            <span className="mr-pagination-summary">
              Hiển thị {bounds.start}–{bounds.end} trong {bounds.total} bệnh án
            </span>
            <div className="patients-pagination-controls">
              <button
                className="button button-secondary patients-page-btn"
                type="button"
                disabled={page <= 1}
                onClick={() => {
                  setState((current) => ({ ...current, status: 'loading', error: null }))
                  setPage((p) => Math.max(1, p - 1))
                }}
              >
                Trang trước
              </button>
              <div className="patients-page-numbers">
                <PaginationNumbers
                  currentPage={page}
                  totalPages={bounds.totalPages}
                  buttonClass="patients-page-num"
                  onPageChange={(nextPage) => {
                    setState((current) => ({ ...current, status: 'loading', error: null }))
                    setPage(nextPage)
                  }}
                />
              </div>
              <button
                className="button button-secondary patients-page-btn"
                type="button"
                disabled={page >= bounds.totalPages}
                onClick={() => {
                  setState((current) => ({ ...current, status: 'loading', error: null }))
                  setPage((p) => Math.min(bounds.totalPages, p + 1))
                }}
              >
                Trang sau
              </button>
            </div>
          </footer>
          </section>
        </>
      )}
    </div>
  )
}
