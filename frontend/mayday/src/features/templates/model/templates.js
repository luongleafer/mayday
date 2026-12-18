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
  patdoc: 'Bệnh nhân & Bác sĩ',
}

export const QUESTION_TYPE_LABELS = {
  text: 'Văn bản',
  number: 'Số',
  radio: 'Chọn một',
  checkbox: 'Chọn nhiều',
}

export function isTemplateActive(tmpl) {
  const raw = tmpl?.is_active
  return raw === '1' || raw === 1 || raw === true || raw === 'true'
}

export function shouldShowQuestion(question, answersByQuestionId = {}) {
  const parentId = String(question?.parent_question_id ?? '').trim()
  if (!parentId) return true

  const parentAnswer = answersByQuestionId[parentId]
  if (parentAnswer === undefined || parentAnswer === null || parentAnswer === '') return false

  const rawRule = String(question?.show_if_answer ?? '').trim()
  if (!rawRule) return true

  let expectedValues = [rawRule]
  try {
    const parsed = JSON.parse(rawRule)
    if (Array.isArray(parsed)) {
      expectedValues = parsed.map((v) => String(v))
    } else if (parsed && typeof parsed === 'object') {
      if (parsed.equals !== undefined) expectedValues = [String(parsed.equals)]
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
