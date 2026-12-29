import { useEffect, useState } from 'react'
import { medicalRecordsApi, medicalRecordErrorMessage } from '../medical-records/api/medicalRecords.js'
import {
  formatDateTime,
  formatRecordCode,
  getStatusMeta,
  isClinician,
  isDoctor,
  isPatientOnly,
} from '../medical-records/model/medicalRecords.js'
import { formatPatientCode } from '../patients/model/patients.js'
import { StatusBadge } from '../medical-records/components/StatusBadge.jsx'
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
  onlyAssignedInProgress = false,
}) {
  const [records, setRecords] = useState([])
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
        if (isClinician(session)) {
          const doctorFilter = onlyAssignedInProgress && isDoctor(session) && session?.userId
            ? { status: 'in_progress', assignedDoctorId: session.userId }
            : {}
          const data = await medicalRecordsApi.listAll(
            { ...doctorFilter, page: 1, limit: 100 },
            { accessToken: session.accessToken, signal: controller.signal },
          )
          items = Array.isArray(data?.items) ? data.items : Array.isArray(data) ? data : []
          if (onlyAssignedInProgress) {
            items = items.filter((item) => {
              const inProgress = String(item?.status ?? '').toLowerCase() === 'in_progress'
              if (!inProgress) return false
              if (isDoctor(session) && session?.userId) {
                return String(item?.assigned_doctor_id ?? '') === String(session.userId)
              }
              return true
            })
          }
        } else if (isPatientOnly(session) && session?.userId) {
          const data = await medicalRecordsApi.history(
            session.userId,
            { page: 1, limit: 50 },
            { accessToken: session.accessToken, signal: controller.signal },
          )
          items = Array.isArray(data?.items) ? data.items : Array.isArray(data) ? data : []
        }
        if (!active) return
        setRecords(items)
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
  }, [session?.accessToken, session?.userId, routeRecordId])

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
        let resolvedDetail = data
        if (!Array.isArray(data?.sessions) && data?.patient_id) {
          try {
            const visits = await medicalRecordsApi.visits(
              data.patient_id,
              { page: 1, limit: 100 },
              { accessToken: session.accessToken, signal: controller.signal },
            )
            if (!active) return
            resolvedDetail = {
              ...data,
              sessions: visits.filter((item) => String(item?.medical_record_id) === cleanId),
            }
          } catch {
            // Keep detail without fallback sessions when visits lookup is unavailable.
          }
        }
        if (!active) return
        onRecordLoaded?.(resolvedDetail)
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

  return (
    <div className="rxlab-record-stack">
      <div className="rxlab-card rxlab-selector-card">
        <div className="rxlab-selector-grid">
          <label className="rxlab-field">
            <span className="rxlab-field-label">Chọn bệnh nhân</span>
            <select
              className="rxlab-input-sm"
              value={parseRecordIdInput(selectedRecordId)}
              onChange={handleSelectChange}
              disabled={loadingList || records.length === 0}
            >
              <option value="">
                {loadingList
                  ? 'Đang tải danh sách bệnh nhân...'
                  : records.length === 0
                    ? (onlyAssignedInProgress
                      ? 'Không có bệnh án đang khám do bạn phụ trách'
                      : 'Chưa có bệnh nhân nào')
                    : (onlyAssignedInProgress
                      ? '-- Chọn bệnh nhân đang khám --'
                      : '-- Chọn bệnh nhân --')}
              </option>
              {records.map((item) => {
                const id = String(item.medical_record_id ?? item.record_id ?? item.id)
                const patientName = item.patient_name || item.full_name || 'Bệnh nhân'
                const statusMeta = getStatusMeta(item.status)
                return (
                  <option key={id} value={id}>
                    {patientName} ({statusMeta.label})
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

        {listError && <div className="rxlab-inline-warn">{listError}</div>}
        {detailError && !recordDetail && <div className="rxlab-inline-error">{detailError}</div>}
      </div>

      {recordDetail && (
        <div className="rxlab-card rxlab-summary-card">
          <div className="rxlab-summary-head">
            <h2 className="rxlab-summary-name">
              {recordDetail.patient_name || recordDetail.full_name || 'Bệnh nhân'}
            </h2>
            {recordDetail.status && <StatusBadge status={recordDetail.status} />}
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
