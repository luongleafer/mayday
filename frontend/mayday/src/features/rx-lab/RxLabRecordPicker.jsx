import { useEffect, useState } from 'react'
import { medicalRecordsApi, medicalRecordErrorMessage } from '../medical-records/api/medicalRecords.js'
import {
  formatDateTime,
  formatRecordCode,
  isClinician,
  isDoctor,
  isPatientOnly,
} from '../medical-records/model/medicalRecords.js'
import { formatPatientCode } from '../patients/model/patients.js'
import { StatusBadge } from '../medical-records/components/StatusBadge.jsx'
import { formatRecordPickerOptionLabel, parseRecordIdInput } from './model/rxLab.js'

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
  doctorScope = 'assigned',
}) {
  const [records, setRecords] = useState([])
  const [search, setSearch] = useState('')
  const [sortOrder, setSortOrder] = useState('newest')
  const [loadingList, setLoadingList] = useState(true)
  const [listError, setListError] = useState('')
  const [loadingDetail, setLoadingDetail] = useState(false)
  const [detailError, setDetailError] = useState('')

  const lookupId = allowManualLookup ? parseRecordIdInput(search) : ''

  useEffect(() => {
    const controller = new AbortController()
    let active = true

    async function loadRecords() {
      setLoadingList(true)
      setListError('')
      try {
        let items = []
        if (isClinician(session)) {
          const restrictToAssigned = isDoctor(session) && session?.userId && doctorScope !== 'participated'
          const doctorFilter = restrictToAssigned
            ? {
              assignedDoctorId: session.userId,
              ...(onlyAssignedInProgress ? { status: 'in_progress' } : {}),
            }
            : onlyAssignedInProgress
              ? { status: 'in_progress' }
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
              if (restrictToAssigned) {
                return String(item?.assigned_doctor_id ?? '') === String(session.userId)
              }
              return true
            })
          } else if (restrictToAssigned) {
            items = items.filter((item) => String(item?.assigned_doctor_id ?? '') === String(session.userId))
          }
        } else if (isPatientOnly(session) && session?.userId) {
          const data = await medicalRecordsApi.history(
            session.userId,
            { page: 1, limit: 50 },
            { accessToken: session.accessToken, signal: controller.signal },
          )
          items = Array.isArray(data?.items) ? data.items : Array.isArray(data) ? data : []
          const needEnrich = items.filter(
            (item) =>
              item?.medical_record_id != null &&
              !item.template_id &&
              !item.record_type &&
              !item.assigned_doctor_name &&
              !item.created_at,
          )
          if (needEnrich.length > 0) {
            const settled = await Promise.allSettled(
              needEnrich.map((item) =>
                medicalRecordsApi.detail(item.medical_record_id, {
                  accessToken: session.accessToken,
                  signal: controller.signal,
                }),
              ),
            )
            if (!active) return
            const detailById = new Map()
            settled.forEach((res) => {
              if (res.status === 'fulfilled' && res.value?.medical_record_id != null) {
                detailById.set(String(res.value.medical_record_id), res.value)
              }
            })
            items = items.map((item) => {
              const detail = detailById.get(String(item.medical_record_id))
              return detail ? { ...item, ...detail } : item
            })
          }
        }
        if (!active) return
        setRecords(items)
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
  const visibleRecords = records
    .filter((item) => {
      const id = String(item.medical_record_id ?? item.record_id ?? item.id)
      const query = search.trim().toLocaleLowerCase('vi')
      return !query || id === parseRecordIdInput(query)
        || formatRecordPickerOptionLabel(item, { patientOnly: isPatientOnly(session) }).toLocaleLowerCase('vi').includes(query)

    })
    .sort((a, b) => sortOrder === 'oldest'
      ? Number(a.medical_record_id ?? a.record_id ?? a.id) - Number(b.medical_record_id ?? b.record_id ?? b.id)
      : Number(b.medical_record_id ?? b.record_id ?? b.id) - Number(a.medical_record_id ?? a.record_id ?? a.id))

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
    setSearch('')
    setDetailError('')
    if (!value) onRecordLoaded?.(null)
    onSelectRecordId(value)
  }

  function handleManualSubmit(event) {
    event.preventDefault()
    if (!lookupId || loadingDetail) return
    setDetailError('')
    onSelectRecordId(lookupId)
  }

  return (
    <div className="rxlab-record-stack">
      <div className="rxlab-card rxlab-selector-card">
        <div className="rxlab-selector-grid">
          <form className="rxlab-search-form" onSubmit={handleManualSubmit}>
            <label className="rxlab-field">
              <span className="rxlab-field-label">Tìm bệnh án</span>
              <input className="rxlab-input-sm" type="search" value={search} onChange={(event) => setSearch(event.target.value)} placeholder="Nhập tên bệnh nhân hoặc mã bệnh án" />
            </label>
            {lookupId && <button type="submit" className="button button-primary" disabled={loadingDetail}>Mở {formatRecordCode(lookupId)}</button>}
          </form>
          <label className="rxlab-field">
            <span className="rxlab-field-label">Sắp xếp</span>
            <select className="rxlab-input-sm" value={sortOrder} onChange={(event) => setSortOrder(event.target.value)}>
              <option value="newest">Mới nhất trước</option>
              <option value="oldest">Cũ nhất trước</option>
            </select>
          </label>
          {search.trim() && <label className="rxlab-field rxlab-record-field">
            <span className="rxlab-field-label">Kết quả tìm kiếm ({visibleRecords.length})</span>
            <select
              className="rxlab-input-sm rxlab-record-list"
              size={Math.min(6, Math.max(2, visibleRecords.length + 1))}
              value={parseRecordIdInput(selectedRecordId)}
              onChange={handleSelectChange}
              disabled={loadingList || records.length === 0}
            >
              <option value="">
                {loadingList
                  ? 'Đang tải danh sách hồ sơ bệnh án...'
                  : records.length === 0
                    ? (onlyAssignedInProgress
                      ? 'Không có hồ sơ bệnh án đang khám do bạn phụ trách'
                      : 'Chưa có hồ sơ bệnh án nào')
                    : (onlyAssignedInProgress
                      ? '-- Chọn hồ sơ bệnh án --'
                      : '-- Chọn hồ sơ bệnh án --')}
              </option>
              {visibleRecords.map((item) => {
                const id = String(item.medical_record_id ?? item.record_id ?? item.id)
                return (
                  <option key={id} value={id}>
                    {formatRecordCode(id)} · {isPatientOnly(session) ? formatRecordPickerOptionLabel(item, { patientOnly: true }).split(' • ')[0] : item.patient_name || item.full_name || 'Bệnh nhân'}
                  </option>
                )
              })}
            </select>
          </label>}

        </div>

        {listError && <div className="rxlab-inline-warn">{listError}</div>}
        {detailError && !recordDetail && <div className="rxlab-inline-error">{detailError}</div>}
      </div>

      {recordDetail && (
        <div className="rxlab-card rxlab-summary-card">
          <div className="rxlab-summary-head">
            <h2 className="rxlab-summary-name">
              {recordDetail.patient_name ||
                recordDetail.full_name ||
                (isPatientOnly(session) ? session?.user?.full_name : '') ||
                'Bệnh nhân'}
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
