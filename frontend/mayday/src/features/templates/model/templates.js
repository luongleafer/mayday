export function parseTemplatesRoute(pathname) {
  const clean = (pathname || '').replace(/\/+$/, '') || '/'
  if (clean === '/templates') return { view: 'list', templateId: null }
  const match = clean.match(/^\/templates\/([^/]+)$/)
  if (match) return { view: 'detail', templateId: decodeURIComponent(match[1]) }
  return null
}

export const FILLED_BY_LABELS = {
  patient: 'Bệnh nhân',
  doctor: 'Bác sĩ',
  docpat: 'Bệnh nhân & Bác sĩ',
  patdoc: 'Bệnh nhân & Bác sĩ',
}

export const QUESTION_TYPE_LABELS = {
  text: 'Văn bản',
  number: 'Số',
  date: 'Ngày',
  yesno: 'Có / Không',
  radio: 'Chọn một',
  checkbox: 'Chọn nhiều',
}

export const TEMPLATE_STATUS_LABELS = {
  NHAP: 'Nháp',
  DANG_DUNG: 'Đang dùng',
  NGUNG_DUNG: 'Ngừng dùng',
}

export function normalizeTemplateStatus(raw) {
  if (raw === 'NHAP' || raw === 'DANG_DUNG' || raw === 'NGUNG_DUNG') return raw
  if (raw === '1' || raw === 1 || raw === true || raw === 'true') return 'DANG_DUNG'
  if (raw === '0' || raw === 0 || raw === false || raw === 'false') return 'NGUNG_DUNG'
  return 'NHAP'
}

export function isFlagTrue(val) {
  return val === true || val === 1 || val === '1' || val === 'true'
}

export function isTemplateActive(tmpl) {
  return normalizeTemplateStatus(tmpl?.is_active) === 'DANG_DUNG'
}

export function templateStatusPillClass(raw) {
  const status = normalizeTemplateStatus(raw)
  if (status === 'DANG_DUNG') return 'tmpl-pill-ok'
  if (status === 'NHAP') return 'tmpl-pill-draft'
  return 'tmpl-pill-muted'
}

export function parseDisplayCondition(raw) {
  if (raw === undefined || raw === null || raw === '') return null
  let obj = raw
  if (typeof raw === 'string') {
    const trimmed = raw.trim()
    if (!trimmed) return null
    try {
      const parsed = JSON.parse(trimmed)
      if (Array.isArray(parsed)) {
        const list = parsed.map((v) => String(v).trim()).filter(Boolean)
        return list.length > 0 ? { thuoc_tap_gia_tri: list } : null
      }
      if (parsed && typeof parsed === 'object') {
        obj = parsed
      } else if (parsed !== undefined && parsed !== null) {
        return { gia_tri: String(parsed) }
      } else {
        return null
      }
    } catch {
      return { gia_tri: trimmed }
    }
  }
  if (!obj || typeof obj !== 'object') return null

  const condition = {}
  if (obj.gia_tri !== undefined && obj.gia_tri !== null && String(obj.gia_tri).trim() !== '') {
    condition.gia_tri = String(obj.gia_tri).trim()
  } else if (obj.equals !== undefined && obj.equals !== null && String(obj.equals).trim() !== '') {
    condition.gia_tri = String(obj.equals).trim()
  } else if (obj.value !== undefined && obj.value !== null && String(obj.value).trim() !== '') {
    condition.gia_tri = String(obj.value).trim()
  }

  const rawList = Array.isArray(obj.thuoc_tap_gia_tri)
    ? obj.thuoc_tap_gia_tri
    : Array.isArray(obj.in)
      ? obj.in
      : null
  if (rawList) {
    const list = rawList.map((v) => String(v).trim()).filter(Boolean)
    if (list.length > 0) condition.thuoc_tap_gia_tri = list
  }

  if (obj.gia_tri_nho_nhat !== undefined && obj.gia_tri_nho_nhat !== null && String(obj.gia_tri_nho_nhat).trim() !== '') {
    const min = Number(obj.gia_tri_nho_nhat)
    if (Number.isFinite(min)) condition.gia_tri_nho_nhat = min
  }

  if (obj.gia_tri_lon_nhat !== undefined && obj.gia_tri_lon_nhat !== null && String(obj.gia_tri_lon_nhat).trim() !== '') {
    const max = Number(obj.gia_tri_lon_nhat)
    if (Number.isFinite(max)) condition.gia_tri_lon_nhat = max
  }

  return Object.keys(condition).length > 0 ? condition : null
}

export function formatShowIfAnswer(raw) {
  const cond = parseDisplayCondition(raw)
  if (!cond) return 'được trả lời'
  const parts = []
  if (cond.gia_tri !== undefined) parts.push(cond.gia_tri)
  if (cond.thuoc_tap_gia_tri) parts.push(`[${cond.thuoc_tap_gia_tri.join(', ')}]`)
  if (cond.gia_tri_nho_nhat !== undefined && cond.gia_tri_lon_nhat !== undefined) {
    parts.push(`${cond.gia_tri_nho_nhat} – ${cond.gia_tri_lon_nhat}`)
  } else if (cond.gia_tri_nho_nhat !== undefined) {
    parts.push(`≥ ${cond.gia_tri_nho_nhat}`)
  } else if (cond.gia_tri_lon_nhat !== undefined) {
    parts.push(`≤ ${cond.gia_tri_lon_nhat}`)
  }
  return parts.join(' & ') || 'được trả lời'
}

export function shouldShowQuestion(question, answersByQuestionId = {}) {
  const parentId = String(question?.parent_question_id ?? '').trim()
  if (!parentId) return true

  const parentAnswer = answersByQuestionId[parentId]
  if (parentAnswer === undefined || parentAnswer === null || parentAnswer === '') return false
  if (Array.isArray(parentAnswer) && parentAnswer.length === 0) return false

  const cond = parseDisplayCondition(question?.show_if_answer)
  if (!cond) return true

  const values = Array.isArray(parentAnswer) ? parentAnswer : [parentAnswer]

  if (cond.gia_tri !== undefined) {
    const matchExact = values.some((val) => String(val) === cond.gia_tri)
    if (!matchExact) return false
  }

  if (cond.thuoc_tap_gia_tri) {
    const matchSet = values.some((val) => cond.thuoc_tap_gia_tri.includes(String(val)))
    if (!matchSet) return false
  }

  if (cond.gia_tri_nho_nhat !== undefined || cond.gia_tri_lon_nhat !== undefined) {
    const matchRange = values.some((val) => {
      const str = String(val).trim()
      if (!str) return false
      const num = Number(str)
      if (!Number.isFinite(num)) return false
      if (cond.gia_tri_nho_nhat !== undefined && num < cond.gia_tri_nho_nhat) return false
      if (cond.gia_tri_lon_nhat !== undefined && num > cond.gia_tri_lon_nhat) return false
      return true
    })
    if (!matchRange) return false
  }

  return true
}

export function validateTemplateForm({ codeTemplate, name }) {
  const errors = {}
  if (!String(codeTemplate ?? '').trim()) errors.codeTemplate = 'Vui lòng nhập mã mẫu phiếu.'
  if (!String(name ?? '').trim()) errors.name = 'Vui lòng nhập tên mẫu phiếu.'
  return { valid: Object.keys(errors).length === 0, errors }
}

export function validateSectionForm({ title }) {
  const errors = {}
  if (!String(title ?? '').trim()) errors.title = 'Vui lòng nhập tiêu đề phần.'
  return { valid: Object.keys(errors).length === 0, errors }
}

export function validateQuestionForm({ questionId, questionText, typeQuestion, options }) {
  const errors = {}
  if (!String(questionId ?? '').trim()) errors.questionId = 'Vui lòng nhập mã câu hỏi.'
  if (!String(questionText ?? '').trim()) errors.questionText = 'Vui lòng nhập nội dung câu hỏi.'
  if (typeQuestion === 'radio' || typeQuestion === 'checkbox') {
    const validOptions = (Array.isArray(options) ? options : []).filter(
      (opt) => String(opt?.optionText ?? opt?.option_text ?? '').trim() !== '',
    )
    if (validOptions.length === 0) {
      errors.options = 'Câu hỏi trắc nghiệm cần ít nhất một lựa chọn.'
    }
  }
  return { valid: Object.keys(errors).length === 0, errors }
}
