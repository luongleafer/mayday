export const STATUS_META = {
  draft: { label: 'Bản nháp', listLabel: 'Bản nháp', tone: 'draft' },
  pending: { label: 'Chờ tiếp nhận', listLabel: 'Chờ tiếp nhận', tone: 'pending' },
  in_progress: { label: 'Đang khám', listLabel: 'Đang khám', tone: 'in-progress' },
  completed: { label: 'Hoàn thành', listLabel: 'Đã chốt', tone: 'completed' },
  cancelled: { label: 'Đã hủy', listLabel: 'Đã hủy', tone: 'cancelled' },
}

export const STATUS_FILTERS = [
  { value: '', label: 'Tất cả' },
  { value: 'pending', label: 'Chờ tiếp nhận' },
  { value: 'in_progress', label: 'Đang khám' },
  { value: 'completed', label: 'Hoàn thành' },
]

export function getStatusMeta(status) {
  const key = String(status ?? '').toLowerCase()
  return STATUS_META[key] || { label: status || 'Không xác định', listLabel: status || 'Không xác định', tone: 'draft' }
}

export function formatRecordCode(id) {
  if (id === null || id === undefined || String(id).trim() === '') return '—'
  const raw = String(id).trim()
  if (/^MR\d+$/i.test(raw)) return raw.toUpperCase()
  const numeric = Number(raw)
  if (Number.isInteger(numeric) && numeric > 0) {
    return numeric < 1000 ? `MR${String(numeric).padStart(3, '0')}` : `MR${numeric}`
  }
  return raw
}

export function formatDateTime(value) {
  if (!value) return '—'
  const date = new Date(value)
  if (Number.isNaN(date.getTime())) return String(value)
  const day = String(date.getDate()).padStart(2, '0')
  const month = String(date.getMonth() + 1).padStart(2, '0')
  const year = date.getFullYear()
  const hours = String(date.getHours()).padStart(2, '0')
  const minutes = String(date.getMinutes()).padStart(2, '0')
  return `${day}/${month}/${year} • ${hours}:${minutes}`
}

export function formatDateOnly(value) {
  if (!value) return '—'
  const date = new Date(value)
  if (Number.isNaN(date.getTime())) return String(value)
  const day = String(date.getDate()).padStart(2, '0')
  const month = String(date.getMonth() + 1).padStart(2, '0')
  const year = date.getFullYear()
  return `${day}/${month}/${year}`
}

export function formatTimeAndDate(value) {
  if (!value) return ''
  const date = new Date(value)
  if (Number.isNaN(date.getTime())) return String(value)
  const day = String(date.getDate()).padStart(2, '0')
  const month = String(date.getMonth() + 1).padStart(2, '0')
  const year = date.getFullYear()
  const hours = String(date.getHours()).padStart(2, '0')
  const minutes = String(date.getMinutes()).padStart(2, '0')
  return `${hours}:${minutes} ngày ${day}/${month}/${year}`
}

export function getTemplateDisplayName(templateId, fallbackName = '') {
  if (fallbackName) return fallbackName
  const key = String(templateId ?? '').toUpperCase()
  if (key === 'TMPL_URT_ACUTE' || key === 'CAP') return 'Mẫu bệnh án Mề đay Cấp tính'
  if (key === 'TMPL_URT_CHRONIC' || key === 'MAN') return 'Mẫu bệnh án Mề đay Mạn tính'
  return templateId || 'Chưa xác định'
}

export function parseMedicalRecordRoute(pathname) {
  const clean = pathname.replace(/\/+$/, '') || '/'

  if (clean === '/medical-records') return { view: 'list', scope: 'staff' }
  if (clean === '/medical-records/new') return { view: 'create', scope: 'staff', patientId: null }

  const patientCreateMatch = clean.match(/^\/patients\/([1-9]\d*)\/medical-records\/new$/)
  if (patientCreateMatch) return { view: 'create', scope: 'staff', patientId: patientCreateMatch[1] }

  const staffAnswersMatch = clean.match(/^\/medical-records\/([1-9]\d*)\/answers$/)
  if (staffAnswersMatch) return { view: 'answers', scope: 'staff', recordId: staffAnswersMatch[1] }

  const staffCompleteMatch = clean.match(/^\/medical-records\/([1-9]\d*)\/complete$/)
  if (staffCompleteMatch) return { view: 'complete', scope: 'staff', recordId: staffCompleteMatch[1] }

  const staffDetailMatch = clean.match(/^\/medical-records\/([1-9]\d*)$/)
  if (staffDetailMatch) return { view: 'detail', scope: 'staff', recordId: staffDetailMatch[1] }

  if (clean === '/medical-history') return { view: 'history-lookup', scope: 'staff' }

  const staffHistoryMatch = clean.match(/^\/medical-history\/([1-9]\d*)$/)
  if (staffHistoryMatch) return { view: 'history', scope: 'staff', patientId: staffHistoryMatch[1] }

  if (clean === '/my-medical-record') return { view: 'my-records', scope: 'patient' }
  if (clean === '/my-medical-record/new') return { view: 'create', scope: 'patient', patientId: null }

  const myAnswersMatch = clean.match(/^\/my-medical-record\/([1-9]\d*)\/answers$/)
  if (myAnswersMatch) return { view: 'answers', scope: 'patient', recordId: myAnswersMatch[1] }

  const myDetailMatch = clean.match(/^\/my-medical-record\/([1-9]\d*)$/)
  if (myDetailMatch) return { view: 'detail', scope: 'patient', recordId: myDetailMatch[1] }

  if (clean === '/my-history') return { view: 'my-history', scope: 'patient' }

  return null
}

export function isClinician(session) {
  return (session?.roles ?? []).some((role) => ['admin', 'doctor', 'receptionist'].includes(role))
}

export function isDoctor(session) {
  return (session?.roles ?? []).includes('doctor')
}

export function isPatientOnly(session) {
  return (session?.roles ?? []).includes('patient') && !isClinician(session)
}

export function canAcceptRecord(session, status) {
  return isDoctor(session) && String(status).toLowerCase() === 'pending'
}

export function canCompleteRecord(session, status) {
  return isDoctor(session) && String(status).toLowerCase() === 'in_progress'
}

export function canEditAnswers(session, status) {
  const normalized = String(status ?? '').toLowerCase()
  if (normalized === 'completed' || normalized === 'cancelled') return false
  if (isPatientOnly(session)) return normalized === 'pending' || normalized === 'draft'
  if (isDoctor(session)) return normalized === 'in_progress'
  return false
}

export function canDeleteRecord(session) {
  return (session?.roles ?? []).some((role) => ['admin', 'doctor'].includes(role))
}

export function extractUnansweredQuestionIds(questions, selectedMap) {
  return (questions ?? [])
    .filter((question) => question.required !== false)
    .filter((question) => {
      const val = selectedMap[question.question_id]
      return val === undefined || val === null || String(val).trim() === ''
    })
    .map((question) => question.question_id)
}

function stringifyAnswerValue(value) {
  if (value === null || value === undefined) return ''
  if (typeof value === 'string') return value
  if (typeof value === 'number' || typeof value === 'boolean') return String(value)
  if (Array.isArray(value)) return value.join(', ')
  try {
    return JSON.stringify(value)
  } catch {
    return String(value)
  }
}

const KNOWN_QUESTION_LABELS = {
  duration_weeks: 'Thời gian khởi phát đợt tổn thương (tuần)',
  has_prior_episodes: 'Tiền sử các đợt phát ban tương tự trước đây',
  treated_before: 'Đã từng điều trị trước khi đến khám',
  family_history: 'Tiền sử gia đình dị ứng / mề đay',
  loaiBenhAn: 'Loại bệnh án',
  thoiGianKhoiPhatTuan: 'Thời gian khởi phát (tuần)',
  daDieuTriTruocKham: 'Đã điều trị trước khám',
  tienSuGiaDinh: 'Tiền sử gia đình',
  tienSuGiaDinhGhiRo: 'Chi tiết tiền sử gia đình',
  chanDoanTuyenTruoc: 'Chẩn đoán tuyến trước',
  chanDoanBanDauPhongKham: 'Chẩn đoán ban đầu tại phòng khám',
  ketQuaDieuTriBaoHiem: 'Kết quả điều trị',
}

export function formatQuestionLabel(questionId, explicitText = '') {
  if (explicitText && String(explicitText).trim()) return String(explicitText).trim()
  if (KNOWN_QUESTION_LABELS[questionId]) return KNOWN_QUESTION_LABELS[questionId]
  return String(questionId ?? '').replace(/[_-]+/g, ' ').trim() || 'Câu hỏi'
}

export function normalizeAnswersResponse(raw) {
  if (!raw) return { items: [], latestUpdatedAt: null, sessions: [], rawInstructions: null }

  if (Array.isArray(raw)) {
    let latestUpdatedAt = null
    const items = raw.map((entry, index) => {
      const updated = entry.updated_at || entry.created_at || null
      if (updated && (!latestUpdatedAt || String(updated) > String(latestUpdatedAt))) {
        latestUpdatedAt = updated
      }
      const text = entry.answer_text !== null && entry.answer_text !== undefined
        ? String(entry.answer_text)
        : stringifyAnswerValue(entry.answer_value)
      return {
        key: entry.id ? String(entry.id) : `${entry.question_id || 'q'}-${index}`,
        question_id: entry.question_id || `question_${index + 1}`,
        question_text: formatQuestionLabel(entry.question_id, entry.question_text),
        question_option_id: entry.question_option_id ?? null,
        answer_text: text,
        answer_value: entry.answer_value ?? null,
        updated_at: updated,
      }
    })
    return { items, latestUpdatedAt, sessions: [], rawInstructions: null }
  }

  // Fallback for BenhAnResponse object shape returned by local Spring Boot controller
  if (typeof raw === 'object') {
    if (Array.isArray(raw.answers)) {
      return normalizeAnswersResponse(raw.answers)
    }

    const items = []
    const fieldOrder = [
      'loaiBenhAn',
      'thoiGianKhoiPhatTuan',
      'daDieuTriTruocKham',
      'tienSuGiaDinh',
      'tienSuGiaDinhGhiRo',
      'chanDoanTuyenTruoc',
      'chanDoanBanDauPhongKham',
      'ketQuaDieuTriBaoHiem',
    ]
    for (const key of fieldOrder) {
      const val = raw[key]
      if (val !== null && val !== undefined && String(val).trim() !== '') {
        const display = typeof val === 'boolean' ? (val ? 'Có' : 'Không') : String(val)
        items.push({
          key,
          question_id: key,
          question_text: formatQuestionLabel(key),
          question_option_id: null,
          answer_text: display,
          answer_value: null,
          updated_at: raw.thoiDiemKhamLanDau || null,
        })
      }
    }

    const sessions = Array.isArray(raw.lichSuPhienKham) ? raw.lichSuPhienKham : []
    const lastWithDanDo = [...sessions].reverse().find((s) => s?.danDo)
    return {
      items,
      latestUpdatedAt: raw.thoiDiemKhamLanDau || null,
      sessions,
      rawInstructions: lastWithDanDo?.danDo || null,
    }
  }

  return { items: [], latestUpdatedAt: null, sessions: [], rawInstructions: null }
}

export function buildTemplateQuestionMap(templateDetail) {
  const map = new Map()
  if (!templateDetail || !Array.isArray(templateDetail.sections)) return map
  for (const section of templateDetail.sections) {
    if (!Array.isArray(section.questions)) continue
    for (const q of section.questions) {
      if (q?.question_id) {
        map.set(q.question_id, {
          question_id: q.question_id,
          question_text: q.question_text || formatQuestionLabel(q.question_id),
          type_question: q.type_question || 'text',
          options: Array.isArray(q.options) ? q.options : [],
          section_title: section.title || '',
        })
      }
    }
  }
  return map
}

export function extractTemplatePreviewItems(classifyData) {
  const sections = classifyData?.structure?.sections
  if (!Array.isArray(sections)) return []
  return sections.map((section, index) => ({
    id: section.section_id || `sec-${index}`,
    title: section.title || `Phần ${index + 1}`,
    fields: Array.isArray(section.fields) ? section.fields : [],
  }))
}
