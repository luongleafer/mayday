import { formatDateOnly, getStatusMeta } from '../../medical-records/model/medicalRecords.js'

export function parseRxLabRoute(pathname) {
  const clean = (pathname || '').replace(/\/+$/, '') || '/'
  if (clean === '/prescriptions') return { view: 'prescriptions', recordId: null }
  const rxMatch = clean.match(/^\/prescriptions\/([^/]+)$/)
  if (rxMatch) return { view: 'prescriptions', recordId: decodeURIComponent(rxMatch[1]) }

  if (clean === '/lab-requests') return { view: 'lab-requests', recordId: null }
  const labReqMatch = clean.match(/^\/lab-requests\/([^/]+)$/)
  if (labReqMatch) return { view: 'lab-requests', recordId: decodeURIComponent(labReqMatch[1]) }

  if (clean === '/lab-results') return { view: 'lab-results', recordId: null }
  const labResMatch = clean.match(/^\/lab-results\/([^/]+)$/)
  if (labResMatch) return { view: 'lab-results', recordId: decodeURIComponent(labResMatch[1]) }

  return null
}

/**
 * Normalizes user input such as "MR001", "mr 12", or "12" into numeric record id "1" or "12".
 * Returns "" if invalid.
 */
export function parseRecordIdInput(raw) {
  const text = String(raw ?? '').trim()
  if (!text) return ''
  const mrMatch = text.match(/^MR[-\s_]*0*(\d+)$/i)
  if (mrMatch) return String(Number(mrMatch[1]))
  if (/^\d+$/.test(text)) return String(Number(text))
  return ''
}

export function createEmptyMedicineRow(id = 1) {
  return {
    rowKey: `rx-row-${id}-${Date.now()}`,
    medicineName: '',
    dosage: '',
    frequency: '',
    duration: '',
    instruction: '',
  }
}

export function createEmptyLabTestRow(id = 1) {
  return {
    rowKey: `lab-row-${id}-${Date.now()}`,
    testCode: '',
    description: '',
  }
}

export function validatePrescriptionForm({ recordId, items }) {
  const errors = {}
  const parsedId = parseRecordIdInput(recordId)
  if (!parsedId) {
    errors.recordId = 'Vui lòng chọn hoặc nhập mã bệnh án hợp lệ.'
  }

  const list = Array.isArray(items) ? items : []
  if (list.length === 0) {
    errors.itemsEmpty = 'Vui lòng chọn ít nhất một thuốc.'
  } else {
    const rowErrors = {}
    list.forEach((item, index) => {
      if (!String(item?.medicineName ?? '').trim()) {
        rowErrors[index] = 'Vui lòng nhập tên thuốc.'
      }
    })
    if (Object.keys(rowErrors).length > 0) {
      errors.rowErrors = rowErrors
    }
  }

  return {
    valid: Object.keys(errors).length === 0,
    errors,
    parsedRecordId: parsedId,
  }
}

export function validateLabRequestForm({ recordId, items }) {
  const errors = {}
  const parsedId = parseRecordIdInput(recordId)
  if (!parsedId) {
    errors.recordId = 'Vui lòng chọn hoặc nhập mã bệnh án hợp lệ.'
  }

  const list = Array.isArray(items) ? items : []
  if (list.length === 0) {
    errors.itemsEmpty = 'Vui lòng chọn ít nhất một xét nghiệm.'
  } else {
    const rowErrors = {}
    list.forEach((item, index) => {
      if (!String(item?.testCode ?? '').trim()) {
        rowErrors[index] = 'Vui lòng chọn xét nghiệm.'
      }
    })
    if (Object.keys(rowErrors).length > 0) {
      errors.rowErrors = rowErrors
    }
  }

  return {
    valid: Object.keys(errors).length === 0,
    errors,
    parsedRecordId: parsedId,
  }
}

export function formatLabStatusLabel(status) {
  const normalized = String(status ?? '').trim().toLowerCase()
  if (!normalized || normalized === 'requested' || normalized === 'pending' || normalized === 'chờ thực hiện') {
    return { label: 'Đã chỉ định', tone: 'info', cancelled: false }
  }
  if (normalized === 'in_progress' || normalized === 'processing' || normalized === 'dang_xu_ly' || normalized === 'đang thực hiện') {
    return { label: 'Đang thực hiện', tone: 'warn', cancelled: false }
  }
  if (normalized === 'completed' || normalized === 'done' || normalized === 'hoan_thanh' || normalized === 'đã có kết quả') {
    return { label: 'Đã có kết quả', tone: 'ok', cancelled: false }
  }
  if (normalized === 'cancelled' || normalized === 'canceled' || normalized === 'huy' || normalized === 'đã hủy') {
    return { label: 'Đã hủy', tone: 'neutral', cancelled: true }
  }
  return { label: status, tone: 'neutral', cancelled: false }
}

export function eligibleSessions(detail, recordId) {
  if (String(detail?.medical_record_id) !== String(recordId)) return []
  return Array.isArray(detail.sessions)
    ? detail.sessions.filter(item => item?.medical_session_id != null)
    : []
}

export function resolveSessionId(sessions, choice) {
  if (sessions.length === 1) return String(sessions[0].medical_session_id)
  return sessions.some(item => String(item.medical_session_id) === choice) ? choice : ''
}

export function evaluateRecordWriteEligibility(record, session) {
  if (!record) return { eligible: false, reason: '' }
  const roles = session?.roles ?? []
  if (!roles.includes('doctor')) {
    return {
      eligible: false,
      reason: 'Chỉ bác sĩ phụ trách mới có quyền kê đơn thuốc hoặc tạo yêu cầu xét nghiệm.',
    }
  }
  const status = String(record.status ?? '').toLowerCase()
  if (status !== 'in_progress') {
    if (status === 'pending' || status === 'draft') {
      return {
        eligible: false,
        reason: 'Hồ sơ bệnh án chưa được tiếp nhận khám. Vui lòng tiếp nhận bệnh án trước khi kê đơn hoặc chỉ định xét nghiệm.',
      }
    }
    if (status === 'completed' || status === 'cancelled') {
      return {
        eligible: false,
        reason: 'Hồ sơ bệnh án đã kết thúc. Không thể kê đơn thuốc hoặc tạo yêu cầu xét nghiệm mới.',
      }
    }
    return {
      eligible: false,
      reason: 'Chỉ có thể kê đơn thuốc hoặc tạo yêu cầu xét nghiệm cho hồ sơ đang khám.',
    }
  }
  const assignedId = record.assigned_doctor_id ?? record.doctor_id
  if (assignedId == null || String(assignedId).trim() === '') {
    return {
      eligible: false,
      reason: 'Hồ sơ bệnh án chưa có bác sĩ phụ trách phiên khám hiện tại.',
    }
  }
  if (session?.userId != null && String(assignedId) !== String(session.userId)) {
    return {
      eligible: false,
      reason: 'Bạn không phải bác sĩ đang phụ trách hồ sơ bệnh án này.',
    }
  }
  return { eligible: true, reason: '' }
}

function formatPickerRecordType(item, patientOnly) {
  const key = String(item?.record_type ?? item?.template_id ?? '').trim().toUpperCase()
  if (key === 'TMPL_URT_ACUTE' || key === 'CAP') {
    return patientOnly ? 'Mề đay Cấp tính' : 'Cấp tính'
  }
  if (key === 'TMPL_URT_CHRONIC' || key === 'MAN') {
    return patientOnly ? 'Mề đay Mạn tính' : 'Mạn tính'
  }
  if (key) {
    return patientOnly ? 'Bệnh án tùy chỉnh' : 'Tùy chỉnh'
  }
  return ''
}

export function formatRecordPickerOptionLabel(item, { patientOnly = false } = {}) {
  const rawDate = item?.created_at || item?.visit_date
  const formattedDate = rawDate ? formatDateOnly(rawDate) : ''
  const dateText = formattedDate && formattedDate !== '—' ? formattedDate : ''
  const typeText = formatPickerRecordType(item, patientOnly)
  const statusLabel = item?.status ? getStatusMeta(item.status).label : ''

  if (patientOnly) {
    const rawDoctor = String(item?.assigned_doctor_name ?? item?.doctor_name ?? '').trim()
    const doctorText = rawDoctor
      ? (/^BS\.?\s/i.test(rawDoctor) ? rawDoctor : `BS. ${rawDoctor}`)
      : ''
    return [dateText, typeText, doctorText, statusLabel].filter(Boolean).join(' • ') || 'Hồ sơ bệnh án'
  }

  const patientName = String(item?.patient_name ?? item?.full_name ?? '').trim() || 'Bệnh nhân'
  return [patientName, dateText, typeText, statusLabel].filter(Boolean).join(' • ')
}
