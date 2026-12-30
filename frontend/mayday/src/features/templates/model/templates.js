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
  date: 'Ngày tháng',
  yesno: 'Có / Không',
  radio: 'Chọn một',
  checkbox: 'Chọn nhiều',
}

export const TEMPLATE_STATUS_LABELS = {
  NHAP: 'Bản nháp',
  DANG_DUNG: 'Đang dùng',
  NGUNG_DUNG: 'Ngừng dùng',
}

export const TEMPLATE_SHARE_SCOPE_LABELS = {
  RIENG_TU: 'Riêng tư',
  CONG_KHAI: 'Công khai',
}

export function templateEditChanges(values, initial) {
  return Object.fromEntries(['codeTemplate', 'name', 'description', 'version', 'isActive', 'phamViChiaSe']
    .filter(key => String(values[key] ?? '') !== String(initial[key] ?? ''))
    .map(key => [key, values[key]]))
}

export function isTemplateActive(tmpl) {
  if (tmpl?.status) return tmpl.status === 'DANG_DUNG'
  const raw = tmpl?.is_active
  return raw === 'DANG_DUNG' || raw === '1' || raw === 1 || raw === true || raw === 'true'
}

/** Returns true when the template is in NHAP (draft) status and its sections can be edited or deleted. */
export function isTemplateDraft(tmpl) {
  return templateStatus(tmpl) === 'NHAP'
}

export function templateStatus(tmpl) {
  const status = String(tmpl?.status ?? tmpl?.is_active ?? '').trim()
  if (TEMPLATE_STATUS_LABELS[status]) return status
  if (status === '0') return 'NGUNG_DUNG'
  // Legacy boolean flags do not distinguish a draft from a published template.
  return ''
}

export function templateStatusLabel(tmpl) {
  const raw = templateStatus(tmpl)
  if (TEMPLATE_STATUS_LABELS[raw]) return TEMPLATE_STATUS_LABELS[raw]
  return isTemplateActive(tmpl) ? 'Đang dùng' : 'Ngừng dùng'
}

export function templateStatusTone(tmpl) {
  if (isTemplateActive(tmpl)) return 'ok'
  if (isTemplateDraft(tmpl)) return 'draft'
  return 'muted'
}

export function isSystemSharedTemplate(tmpl) {
  const type = String(tmpl?.loai_mau ?? tmpl?.loaiMau ?? '').trim().toUpperCase()
  return Boolean(type && type !== 'BENH_AN')
}

export function canManageTemplate(tmpl, session) {
  if (!tmpl || !session) return false
  const isAdmin = (session.roles ?? []).includes('admin')
  if (isSystemSharedTemplate(tmpl)) {
    return isAdmin
  }
  if (tmpl.ma_nguoi_tao == null || session.userId == null) {
    return false
  }
  return String(tmpl.ma_nguoi_tao) === String(session.userId)
}

export function templateShareScope(tmpl) {
  const raw = String(tmpl?.pham_vi_chia_se ?? tmpl?.phamViChiaSe ?? '').trim().toUpperCase()
  if (TEMPLATE_SHARE_SCOPE_LABELS[raw]) return raw
  if (isSystemSharedTemplate(tmpl)) return 'CONG_KHAI'
  return ''
}

export function templateShareScopeLabel(tmpl) {
  const scope = templateShareScope(tmpl)
  return TEMPLATE_SHARE_SCOPE_LABELS[scope] || '—'
}

export function templateShareScopeTone(tmpl) {
  const scope = templateShareScope(tmpl)
  if (scope === 'CONG_KHAI') return 'info'
  if (scope === 'RIENG_TU') return 'muted'
  return 'draft'
}

export function formatDisplayCondition(rule) {
  if (!rule) return ''
  if (typeof rule === 'string') return rule.trim()
  if (typeof rule === 'object') {
    if (rule.gia_tri !== undefined && rule.gia_tri !== null && String(rule.gia_tri).trim() !== '') {
      return String(rule.gia_tri)
    }
    if (Array.isArray(rule.thuoc_tap_gia_tri) && rule.thuoc_tap_gia_tri.length > 0) {
      return rule.thuoc_tap_gia_tri.join(', ')
    }
    const min = rule.gia_tri_nho_nhat
    const max = rule.gia_tri_lon_nhat
    if (min !== undefined && min !== null && max !== undefined && max !== null) {
      return `${min}–${max}`
    }
    if (min !== undefined && min !== null) return `>= ${min}`
    if (max !== undefined && max !== null) return `<= ${max}`
  }
  return ''
}

export function parseDisplayCondition(input) {
  if (input === undefined || input === null) return undefined
  if (typeof input === 'object') return input
  const raw = String(input).trim()
  if (!raw) return undefined
  try {
    const parsed = JSON.parse(raw)
    if (Array.isArray(parsed)) {
      return { thuoc_tap_gia_tri: parsed.map((v) => String(v)) }
    }
    if (parsed && typeof parsed === 'object') {
      if (
        parsed.gia_tri !== undefined ||
        parsed.thuoc_tap_gia_tri !== undefined ||
        parsed.gia_tri_nho_nhat !== undefined ||
        parsed.gia_tri_lon_nhat !== undefined
      ) {
        return parsed
      }
      if (parsed.equals !== undefined) return { gia_tri: String(parsed.equals) }
      if (Array.isArray(parsed.in)) return { thuoc_tap_gia_tri: parsed.in.map((v) => String(v)) }
      if (parsed.value !== undefined) return { gia_tri: String(parsed.value) }
    }
  } catch {
    // plain string rule
  }
  return { gia_tri: raw }
}

export function shouldShowQuestion(question, answersByQuestionId = {}) {
  const parentId = String(question?.parent_question_id ?? '').trim()
  if (!parentId) return true

  const parentAnswer = answersByQuestionId[parentId]
  if (parentAnswer === undefined || parentAnswer === null || parentAnswer === '') return false

  const rawRule = question?.show_if_answer
  if (!rawRule || (typeof rawRule === 'string' && !rawRule.trim())) return true

  if (typeof rawRule === 'object') {
    const min = rawRule.gia_tri_nho_nhat
    const max = rawRule.gia_tri_lon_nhat
    if (min !== undefined || max !== undefined) {
      const num = Number(parentAnswer)
      if (!Number.isFinite(num)) return false
      if (min !== undefined && min !== null && num < Number(min)) return false
      if (max !== undefined && max !== null && num > Number(max)) return false
      return true
    }
    let expectedValues = []
    if (rawRule.gia_tri !== undefined && rawRule.gia_tri !== null) {
      expectedValues = [String(rawRule.gia_tri)]
    } else if (Array.isArray(rawRule.thuoc_tap_gia_tri)) {
      expectedValues = rawRule.thuoc_tap_gia_tri.map((v) => String(v))
    } else {
      return true
    }
    if (Array.isArray(parentAnswer)) {
      return parentAnswer.some((val) => expectedValues.includes(String(val)))
    }
    return expectedValues.includes(String(parentAnswer))
  }

  const trimmedRule = String(rawRule).trim()
  let expectedValues = [trimmedRule]
  try {
    const parsed = JSON.parse(trimmedRule)
    if (Array.isArray(parsed)) {
      expectedValues = parsed.map((v) => String(v))
    } else if (parsed && typeof parsed === 'object') {
      if (parsed.gia_tri !== undefined) expectedValues = [String(parsed.gia_tri)]
      else if (Array.isArray(parsed.thuoc_tap_gia_tri)) expectedValues = parsed.thuoc_tap_gia_tri.map((v) => String(v))
      else if (parsed.equals !== undefined) expectedValues = [String(parsed.equals)]
      else if (Array.isArray(parsed.in)) expectedValues = parsed.in.map((v) => String(v))
      else if (parsed.value !== undefined) expectedValues = [String(parsed.value)]
    } else if (parsed !== undefined && parsed !== null) {
      expectedValues = [String(parsed)]
    }
  } catch {
    // plain string rule
  }

  if (Array.isArray(parentAnswer)) {
    return parentAnswer.some((val) => expectedValues.includes(String(val)))
  }
  return expectedValues.includes(String(parentAnswer))
}

export function validateTemplateForm({ codeTemplate, name }) {
  const errors = {}
  const code = String(codeTemplate ?? '').trim()
  if (!code) {
    errors.codeTemplate = 'Vui lòng nhập mã mẫu phiếu.'
  } else if (!/^[A-Z0-9_]+$/.test(code)) {
    errors.codeTemplate = 'Mã mẫu chỉ gồm chữ in hoa (A-Z), số (0-9) và dấu gạch dưới (_), VD: TMPL_URT.'
  }
  if (!String(name ?? '').trim()) errors.name = 'Vui lòng nhập tên mẫu phiếu.'
  return { valid: Object.keys(errors).length === 0, errors }
}

export function validateSectionForm({ title }) {
  const errors = {}
  if (!String(title ?? '').trim()) errors.title = 'Vui lòng nhập tiêu đề nội dung.'
  return { valid: Object.keys(errors).length === 0, errors }
}

export function validateQuestionForm({ questionId, questionText, typeQuestion, options, minValue, maxValue }) {
  const errors = {}
  if (!String(questionId ?? '').trim()) errors.questionId = 'Vui lòng nhập mã câu hỏi.'
  if (!String(questionText ?? '').trim()) errors.questionText = 'Vui lòng nhập nội dung câu hỏi.'
  if (typeQuestion === 'number') {
    const hasMin = minValue !== undefined && minValue !== null && String(minValue).trim() !== ''
    const hasMax = maxValue !== undefined && maxValue !== null && String(maxValue).trim() !== ''
    const numMin = hasMin ? Number(minValue) : null
    const numMax = hasMax ? Number(maxValue) : null
    if (hasMin && !Number.isFinite(numMin)) {
      errors.minValue = 'Giá trị nhỏ nhất phải là số hợp lệ.'
    }
    if (hasMax && !Number.isFinite(numMax)) {
      errors.maxValue = 'Giá trị lớn nhất phải là số hợp lệ.'
    }
    if (hasMin && hasMax && Number.isFinite(numMin) && Number.isFinite(numMax) && numMin > numMax) {
      errors.maxValue = 'Giá trị lớn nhất phải lớn hơn hoặc bằng giá trị nhỏ nhất.'
    }
  }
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
