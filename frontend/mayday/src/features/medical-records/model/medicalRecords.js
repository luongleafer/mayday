import {
  QUESTION_DESCRIPTIONS,
  QUESTION_SECTION_TITLES,
  getQuestionDescription,
} from './questionDescriptions.js'

export { QUESTION_DESCRIPTIONS, QUESTION_SECTION_TITLES, getQuestionDescription }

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
  const visit = clean.match(/^\/(medical-history|my-history)\/visits\/([1-9]\d*)$/)
  if (visit) return { view: 'visit-detail', scope: visit[1] === 'my-history' ? 'patient' : 'staff', sessionId: visit[2] }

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

export function canCreateCustomRecord(session) {
  return isDoctor(session)
}

const FINISH_VISIT_FIELDS = ['next_date', 'follow_up_date', 'summary', 'planned', 'instruction', 'instructions']

export function canFinishVisitSession(session, detail, patientSelf = false) {
  if (patientSelf || !isDoctor(session) || !detail) return false
  const status = String(detail.status ?? '').trim().toLowerCase()
  if (['completed', 'finished', 'done', 'cancelled'].includes(status)) return false
  if (FINISH_VISIT_FIELDS.some((field) => detail[field] != null)) return false
  return true
}

export function buildFinishSessionPayload({ nextDate = '', summary = '', planned = '', instruction = '' } = {}) {
  const payload = {}
  const cleanDate = String(nextDate ?? '').trim()
  if (cleanDate) {
    if (!/^\d{4}-\d{2}-\d{2}$/.test(cleanDate)) {
      throw new Error('Ngày hẹn tái khám không hợp lệ.')
    }
    payload.next_date = cleanDate
  }
  const cleanSummary = String(summary ?? '').trim()
  if (cleanSummary) payload.summary = cleanSummary
  const cleanPlanned = String(planned ?? '').trim()
  if (cleanPlanned) payload.planned = cleanPlanned
  const cleanInstruction = String(instruction ?? '').trim()
  if (cleanInstruction) payload.instruction = cleanInstruction
  return payload
}

export function buildCustomRecordPayload({ templateId, patientId }) {
  const parsedTemplateId = Number(templateId)
  if (!Number.isSafeInteger(parsedTemplateId) || parsedTemplateId <= 0) {
    throw new Error('Vui lòng chọn mẫu phiếu khám hợp lệ.')
  }
  const parsedPatientId = Number(patientId)
  if (!Number.isSafeInteger(parsedPatientId) || parsedPatientId <= 0) {
    throw new Error('Thiếu mã bệnh nhân hợp lệ.')
  }
  return {
    template_id: parsedTemplateId,
    patient_id: parsedPatientId,
  }
}

export function extractUnansweredQuestionIds(questions, selectedMap) {
  return (questions ?? [])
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

export function formatQuestionLabel(questionId, explicitText = '', lookupTable = QUESTION_DESCRIPTIONS) {
  const mappedDescription = getQuestionDescription(questionId, lookupTable)
  if (mappedDescription) return mappedDescription
  if (explicitText && String(explicitText).trim()) return String(explicitText).trim()
  const key = String(questionId ?? '').trim()
  if (key && Object.prototype.hasOwnProperty.call(KNOWN_QUESTION_LABELS, key)) {
    return KNOWN_QUESTION_LABELS[key]
  }
  return key.replace(/[_-]+/g, ' ').trim() || 'Câu hỏi'
}

export function parseQuestionVersionPrefix(questionId) {
  const raw = String(questionId ?? '').trim()
  if (!raw || !raw.includes('.')) {
    return { prefix: '', segments: [], sectionKey: '', sectionSlug: '' }
  }
  const match = raw.match(/^(\d+(?:\.\d+)*)(?:\.([a-z0-9-]+)(?:_|$)|(?:_|$))/i)
  if (!match) {
    return { prefix: '', segments: [], sectionKey: '', sectionSlug: '' }
  }
  const prefix = match[1]
  const segments = prefix.split('.').map((part) => Number(part))
  const sectionSlug = match[2] || ''
  const sectionKey = sectionSlug ? `${prefix}.${sectionSlug}` : prefix
  return { prefix, segments, sectionKey, sectionSlug }
}

export function compareQuestionVersionPrefixes(questionIdA, questionIdB) {
  const a = parseQuestionVersionPrefix(questionIdA)
  const b = parseQuestionVersionPrefix(questionIdB)

  const aHas = a.segments.length > 0
  const bHas = b.segments.length > 0
  if (aHas && !bHas) return -1
  if (!aHas && bHas) return 1
  if (!aHas && !bHas) return 0

  const len = Math.min(a.segments.length, b.segments.length)
  for (let i = 0; i < len; i += 1) {
    if (a.segments[i] !== b.segments[i]) {
      return a.segments[i] - b.segments[i]
    }
  }
  return a.segments.length - b.segments.length
}

export function sortAnswersByVersionPrefix(items = []) {
  return [...items].sort((left, right) =>
    compareQuestionVersionPrefixes(left?.question_id, right?.question_id),
  )
}

function resolveSectionSubtitle(parsed, sectionTitles = QUESTION_SECTION_TITLES) {
  if (
    parsed.sectionKey
    && sectionTitles
    && Object.prototype.hasOwnProperty.call(sectionTitles, parsed.sectionKey)
  ) {
    return String(sectionTitles[parsed.sectionKey]).trim()
  }
  if (
    parsed.prefix
    && sectionTitles
    && Object.prototype.hasOwnProperty.call(sectionTitles, parsed.prefix)
  ) {
    return String(sectionTitles[parsed.prefix]).trim()
  }
  if (parsed.sectionSlug) {
    return parsed.sectionSlug.replace(/[-_]+/g, ' ').trim()
  }
  return ''
}

export function groupAnswersByVersionPrefix(items = [], sectionTitles = QUESTION_SECTION_TITLES) {
  const sorted = sortAnswersByVersionPrefix(items)
  const groups = []
  const byPrefix = new Map()

  for (const item of sorted) {
    const parsed = parseQuestionVersionPrefix(item?.question_id)
    const groupKey = parsed.prefix || ''
    let group = byPrefix.get(groupKey)
    if (!group) {
      group = {
        key: groupKey || 'other',
        prefix: groupKey,
        sectionKeys: [],
        subtitles: [],
        title: '',
        items: [],
      }
      byPrefix.set(groupKey, group)
      groups.push(group)
    }

    if (parsed.sectionKey && !group.sectionKeys.includes(parsed.sectionKey)) {
      group.sectionKeys.push(parsed.sectionKey)
    }
    const subtitle = resolveSectionSubtitle(parsed, sectionTitles)
    if (subtitle && !group.subtitles.includes(subtitle)) {
      group.subtitles.push(subtitle)
    }
    group.items.push(item)
  }

  return groups.map((group) => {
    const subtitleText = group.subtitles.join(' / ')
    const title = group.prefix
      ? subtitleText
        ? `${group.prefix}. ${subtitleText}`
        : group.prefix
      : 'Thông tin khác'
    return {
      key: group.key,
      prefix: group.prefix,
      sectionKey: group.sectionKeys[0] || group.prefix,
      title,
      items: group.items,
    }
  })
}

export function normalizeAnswersResponse(raw, lookupTable = QUESTION_DESCRIPTIONS) {
  if (!raw) return { items: [], latestUpdatedAt: null, sessions: [], rawInstructions: null }

  if (Array.isArray(raw)) {
    let latestUpdatedAt = null
    const items = sortAnswersByVersionPrefix(raw.map((entry, index) => {
      const updated = entry.updated_at || entry.created_at || null
      if (updated && (!latestUpdatedAt || String(updated) > String(latestUpdatedAt))) {
        latestUpdatedAt = updated
      }
      const value = entry.answer_value ?? entry.answer_text
      const optionText = code => (entry.options || []).find(option => String(option.option_value) === String(code))?.option_text || String(code)
      const text = typeof value === 'boolean' ? value ? 'Có' : 'Không' : Array.isArray(value) ? value.map(optionText).join(', ') : value == null ? '' : typeof value === 'object' ? stringifyAnswerValue(value) : optionText(value)
      const hasQuestionId =
        entry.question_id !== null
        && entry.question_id !== undefined
        && String(entry.question_id).trim() !== ''
      const questionId = hasQuestionId ? entry.question_id : `question_${index + 1}`
      return {
        key: entry.id ? String(entry.id) : `${questionId}-${index}`,
        question_id: questionId,
        question_text: formatQuestionLabel(entry.question_id, entry.question_text, lookupTable),
        question_option_id: entry.question_option_id ?? null,
        answer_text: text,
        answer_value: entry.answer_value ?? null,
        updated_at: updated,
      }
    }))
    return { items, latestUpdatedAt, sessions: [], rawInstructions: null }
  }

  // Fallback for BenhAnResponse object shape returned by local Spring Boot controller
  if (typeof raw === 'object') {
    if (Array.isArray(raw.answers)) {
      const preVisitForm = raw.pre_visit_form ?? raw.preVisitForm ?? null
      return {
        ...normalizeAnswersResponse(raw.answers, lookupTable),
        templateId: raw.template_id ?? raw.templateId ?? null,
        formId: raw.form_id ?? raw.formId ?? null,
        editable: typeof raw.editable === 'boolean' ? raw.editable : null,
        preVisitForm,
        preVisitItems: preVisitForm ? normalizeAnswersResponse(preVisitForm, lookupTable).items : [],
      }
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
          question_text: formatQuestionLabel(key, '', lookupTable),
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

export function buildTemplateQuestionMap(templateDetail, lookupTable = QUESTION_DESCRIPTIONS) {
  const map = new Map()
  if (!templateDetail || !Array.isArray(templateDetail.sections)) return map
  for (const section of templateDetail.sections) {
    if (!Array.isArray(section.questions)) continue
    for (const q of section.questions) {
      if (q?.question_id) {
        map.set(q.question_id, {
          question_id: q.question_id,
          question_text: formatQuestionLabel(q.question_id, q.question_text, lookupTable),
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
