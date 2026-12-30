export function formatPatientCode(userId) {
  if (userId === null || userId === undefined || String(userId).trim() === '') return '—'
  const raw = String(userId).trim()
  if (/^P\d+$/i.test(raw)) return raw.toUpperCase()
  const numeric = Number(raw)
  if (Number.isInteger(numeric) && numeric > 0) {
    return numeric < 1000 ? `P${String(numeric).padStart(3, '0')}` : `P${numeric}`
  }
  return raw
}

export function normalizePhone(value) {
  return String(value ?? '').replace(/[\s.-]+/g, '').trim()
}

export function formatPhoneDisplay(phone) {
  const digits = normalizePhone(phone)
  if (!digits) return '—'
  if (/^0\d{9}$/.test(digits)) {
    return `${digits.slice(0, 4)} ${digits.slice(4, 7)} ${digits.slice(7)}`
  }
  return digits
}

export function formatGenderLabel(gender) {
  const value = String(gender ?? '').toLowerCase()
  if (value === 'nam' || value === 'male') return 'Nam'
  if (value === 'nu' || value === 'nữ' || value === 'female') return 'Nữ'
  if (value === 'other' || value === 'khac' || value === 'khác') return 'Khác'
  return '—'
}

export function validateCreatePatient(values) {
  const errors = {}
  const fullName = String(values.fullName ?? '').trim()
  const phone = normalizePhone(values.phone)
  const password = String(values.password ?? '')

  if (!fullName) {
    errors.fullName = 'Vui lòng nhập họ tên bệnh nhân.'
  }

  if (!phone) {
    errors.phone = 'Vui lòng nhập số điện thoại.'
  } else if (!/^0\d{8,10}$/.test(phone)) {
    errors.phone = 'Số điện thoại không đúng định dạng (9–11 chữ số, bắt đầu bằng 0).'
  }

  if (!password.trim()) {
    errors.password = 'Vui lòng nhập mật khẩu khởi tạo.'
  } else if (password.trim().length < 6) {
    errors.password = 'Mật khẩu khởi tạo cần tối thiểu 6 ký tự.'
  }

  return errors
}

function buildPatientOptionalPayload(values) {
  const payload = {}
  const optionalMap = [
    ['gender', values.gender],
    ['date_of_birth', values.dateOfBirth],
    ['province', values.province],
    ['ward', values.ward],
    ['address_detail', values.addressDetail],
    ['his_code', values.hisCode],
    ['occupation', values.occupation],
    ['ethnic', values.ethnic],
    ['insurance_card_number', values.insuranceCardNumber],
    ['insurance_expire_date', values.insuranceExpireDate],
    ['guardian_info', values.guardianInfo],
    ['guardian_phone', values.guardianPhone ? normalizePhone(values.guardianPhone) : ''],
  ]

  for (const [key, raw] of optionalMap) {
    const cleaned = String(raw ?? '').trim()
    if (cleaned) payload[key] = cleaned
  }

  return payload
}

export function buildCreatePatientPayload(values) {
  return {
    full_name: String(values.fullName ?? '').trim(),
    phone: normalizePhone(values.phone),
    password: String(values.password ?? '').trim(),
    ...buildPatientOptionalPayload(values),
  }
}

export function paginationBounds(page, limit, totalRecords, currentCount) {
  const safeTotal = Math.max(0, Number(totalRecords) || 0)
  const totalPages = Math.max(1, Math.ceil(safeTotal / Math.max(1, limit)))
  if (safeTotal === 0 || currentCount === 0) {
    return { start: 0, end: 0, total: safeTotal, totalPages }
  }
  const start = (page - 1) * limit + 1
  const end = Math.min(safeTotal, start + currentCount - 1)
  return { start, end, total: safeTotal, totalPages }
}
