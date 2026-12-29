import { readListPage } from '../../shared/pagination.js'
import { ListPagination } from '../../shared/ui/ListPagination.jsx'
import { usePagination } from '../../shared/hooks/usePagination.js'
import { useEffect, useState } from 'react'
import { medicalRecordsApi, medicalRecordErrorMessage } from '../medical-records/api/medicalRecords.js'
import {
  formatDateTime,
  formatRecordCode,
  getStatusMeta,
  isClinician,
  isPatientOnly,
} from '../medical-records/model/medicalRecords.js'
import { formatPatientCode } from '../patients/model/patients.js'
import { parseRecordIdInput } from './model/rxLab.js'

export function RxLabRecordPicker({
  session,
  routeRecordId,
  selectedRecordId,
  onSelectRecordId,
  recordDetail,
  onRecordLoaded,
  onRecordError,
  onExpired,
  allowManualLookup = true,
}) {
  const { page, setPage, pageSize, changePageSize } = usePagination()
  const [records, setRecords] = useState([])
  const [totalRecords, setTotalRecords] = useState(undefined)
  const [loadingList, setLoadingList] = useState(true)
  const [listError, setListError] = useState('')
  const [manualInput, setManualInput] = useState(routeRecordId ? formatRecordCode(routeRecordId) : '')
  const [prevRouteRecordId, setPrevRouteRecordId] = useState(routeRecordId)
  const [loadingDetail, setLoadingDetail] = useState(false)
  const [detailError, setDetailError] = useState('')

  if (routeRecordId !== prevRouteRecordId) {
    setPrevRouteRecordId(routeRecordId)
    setManualInput(routeRecordId ? formatRecordCode(routeRecordId) : '')
  }

  useEffect(() => {
    const controller = new AbortController()
    let active = true

    async function loadRecords() {
      setLoadingList(true)
      setListError('')
      try {
        let items = []
        let total
        if (isClinician(session)) {
          const data = await medicalRecordsApi.listAll(
            { page, limit: pageSize },
            { accessToken: session.accessToken, signal: controller.signal, returnEnvelope: true },
          )
          ;({ items, totalRecords: total } = readListPage(data))
        } else if (isPatientOnly(session) && session?.userId) {
          const data = await medicalRecordsApi.history(
            session.userId,
            { page, limit: pageSize },
            { accessToken: session.accessToken, signal: controller.signal, returnEnvelope: true },
          )
          ;({ items, totalRecords: total } = readListPage(data))
        }
        if (!active) return
        setRecords(items)
        setTotalRecords(total)
        if (!routeRecordId && !selectedRecordId && items.length > 0) {
          const firstId = String(items[0].medical_record_id ?? items[0].record_id ?? items[0].id ?? '')
          if (firstId) {
            onSelectRecordId(firstId)
            setManualInput(formatRecordCode(firstId))
          }
        }
      } catch (err) {
        if (!active || err?.name === 'AbortError') return
        if (err?.status === 401) {
          onExpired?.()
          return
        }
        setListError(medicalRecordErrorMessage(err, 'Không thể tải danh sách hồ sơ bệnh án.'))
      } finally {
        if (active) setLoadingList(false)
      }
    }

    loadRecords()
    return () => {
      active = false
      controller.abort()
    }
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [session?.accessToken, session?.userId, routeRecordId, page, pageSize])

  const cleanId = parseRecordIdInput(selectedRecordId)

  useEffect(() => {
    if (!cleanId) {
      return
    }

    const controller = new AbortController()
    let active = true

    async function loadDetail() {
      setLoadingDetail(true)
      setDetailError('')
      try {
        const data = await medicalRecordsApi.detail(cleanId, {
          accessToken: session.accessToken,
          signal: controller.signal,
        })
        if (!active) return
        onRecordLoaded?.(data)
        onRecordError?.(null)
      } catch (err) {
        if (!active || err?.name === 'AbortError') return
        if (err?.status === 401) {
          onExpired?.()
          return
        }
        const matched = records.find(
          (item) => String(item.medical_record_id ?? item.record_id ?? item.id) === cleanId,
        )
        if (matched && err?.status !== 403 && err?.code !== '3106') {
          onRecordLoaded?.(matched)
          onRecordError?.(null)
        } else {
          onRecordLoaded?.(null)
          onRecordError?.(err)
          setDetailError(medicalRecordErrorMessage(err, 'Không tìm thấy hồ sơ bệnh án.'))
        }
      } finally {
        if (active) setLoadingDetail(false)
      }
    }

    loadDetail()
    return () => {
      active = false
      controller.abort()
    }
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [selectedRecordId, session?.accessToken])

  function handleSelectChange(event) {
    const value = event.target.value
    setDetailError('')
    if (!value) onRecordLoaded?.(null)
    onSelectRecordId(value)
    setManualInput(value ? formatRecordCode(value) : '')
  }

  function handleManualSubmit(event) {
    event.preventDefault()
    const parsed = parseRecordIdInput(manualInput)
    if (!parsed) {
      setDetailError('Mã bệnh án không hợp lệ (ví dụ: MR001 hoặc 1).')
      return
    }
    setDetailError('')
    onSelectRecordId(parsed)
  }

  const recordStatus = recordDetail ? getStatusMeta(recordDetail.status) : null

  return (
    <div className="rxlab-record-stack">
      <div className="rxlab-card rxlab-selector-card">
        <div className="rxlab-selector-grid">
          <label className="rxlab-field">
            <span className="rxlab-field-label">Chọn bệnh án</span>
            <select
              className="rxlab-input-sm"
              value={parseRecordIdInput(selectedRecordId)}
              onChange={handleSelectChange}
              disabled={loadingList || records.length === 0}
            >
              <option value="">
                {loadingList
                  ? 'Đang tải danh sách bệnh án...'
                  : records.length === 0
                    ? 'Chưa có bệnh án nào'
                    : '-- Chọn bệnh án --'}
              </option>
              {records.map((item) => {
                const id = String(item.medical_record_id ?? item.record_id ?? item.id)
                const patientName = item.patient_name || item.full_name || 'Bệnh nhân'
                const statusMeta = getStatusMeta(item.status)
                return (
                  <option key={id} value={id}>
                    {formatRecordCode(id)} • {patientName} ({statusMeta.label})
                  </option>
                )
              })}
            </select>
          </label>

          {allowManualLookup && (
            <form className="rxlab-lookup-form" onSubmit={handleManualSubmit}>
              <label className="rxlab-field">
                <span className="rxlab-field-label">Mã bệnh án</span>
                <div className="rxlab-lookup-row">
                  <input
                    className="rxlab-input-sm"
                    type="text"
                    value={manualInput}
                    onChange={(e) => setManualInput(e.target.value)}
                    placeholder="Ví dụ: MR001 hoặc 1"
                  />
                  <button type="submit" className="button button-primary rxlab-lookup-btn" disabled={loadingDetail}>
                    {loadingDetail ? 'Đang kiểm tra...' : 'Kiểm tra lại'}
                  </button>
                </div>
              </label>
            </form>
          )}
        </div>

        {!listError && <ListPagination page={page} pageSize={pageSize} totalItems={totalRecords} rowCount={records.length} hasNext={records.length === pageSize}
          disabled={loadingList} itemLabel="bệnh án" onPageChange={setPage} onPageSizeChange={changePageSize} />}
        {listError && <div className="rxlab-inline-warn">{listError}</div>}
        {detailError && !recordDetail && <div className="rxlab-inline-error">{detailError}</div>}
      </div>

      {recordDetail && (
        <div className="rxlab-card rxlab-summary-card">
          <div className="rxlab-summary-head">
            <h2 className="rxlab-summary-name">
              {recordDetail.patient_name || recordDetail.full_name || 'Bệnh nhân'}
            </h2>
            {recordStatus && (
              <span className={`rxlab-status-pill rxlab-status-${recordStatus.tone}`}>
                {recordStatus.label}
              </span>
            )}
          </div>

          <div className="rxlab-meta-grid">
            <div className="rxlab-meta-item">
              <span className="rxlab-meta-label">Mã bệnh án</span>
              <strong className="rxlab-meta-val">
                {formatRecordCode(recordDetail.medical_record_id ?? recordDetail.record_id ?? selectedRecordId)}
              </strong>
            </div>
            <div className="rxlab-meta-item">
              <span className="rxlab-meta-label">Mã bệnh nhân</span>
              <strong className="rxlab-meta-val">
                {recordDetail.patient_id ? formatPatientCode(recordDetail.patient_id) : '—'}
              </strong>
            </div>
            <div className="rxlab-meta-item">
              <span className="rxlab-meta-label">Bác sĩ phụ trách</span>
              <strong className="rxlab-meta-val">
                {recordDetail.assigned_doctor_name ||
                  recordDetail.doctor_name ||
                  (recordDetail.assigned_doctor_id || recordDetail.doctor_id
                    ? `Bác sĩ #${recordDetail.assigned_doctor_id || recordDetail.doctor_id}`
                    : '—')}
              </strong>
            </div>
            <div className="rxlab-meta-item">
              <span className="rxlab-meta-label">Ngày khám</span>
              <strong className="rxlab-meta-val">
                {formatDateTime(recordDetail.created_at || recordDetail.visit_date)}
              </strong>
            </div>
          </div>
        </div>
      )}
    </div>
  )
}
