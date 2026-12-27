import { apiRequest } from '../../../shared/api/http.js'
import { isFlagTrue, normalizeTemplateStatus, parseDisplayCondition } from '../model/templates.js'

function buildQuery(paramsObj) {
  const params = new URLSearchParams()
  for (const [key, value] of Object.entries(paramsObj)) {
    if (value !== undefined && value !== null && String(value).trim() !== '') {
      params.set(key, String(value).trim())
    }
  }
  const qs = params.toString()
  return qs ? `?${qs}` : ''
}

function clean(value) {
  return typeof value === 'string' ? value.trim() : ''
}

function toPositiveInt(value, fallback = 1) {
  const parsed = Number.parseInt(String(value ?? '').trim(), 10)
  return Number.isFinite(parsed) && parsed >= 1 ? parsed : fallback
}

function serializeQuestionOptions(options) {
  return options.map((opt, idx) => ({
    option_text: clean(opt.optionText ?? opt.option_text),
    option_value: clean(opt.optionValue ?? opt.option_value),
    order: toPositiveInt(opt.order, idx + 1),
    trigger_image_upload: isFlagTrue(opt.triggerImageUpload ?? opt.trigger_image_upload),
  }))
}

export const templatesApi = {
  // tmpl02: GET /api/v1/templates/all
  listAll({ page = 1, limit = 20, isActive } = {}, options = {}) {
    const query = buildQuery({ page, limit, is_active: isActive })
    return apiRequest(`/v1/templates/all${query}`, {
      ...options,
      method: 'GET',
      successCodes: ['1000'],
    })
  },

  // tmpl01: POST /api/v1/templates
  create({ codeTemplate, name, description, version = '1', isActive = 'NHAP' } = {}, options = {}) {
    return apiRequest('/v1/templates', {
      ...options,
      method: 'POST',
      successCodes: ['1000', '1001'],
      body: {
        code_template: clean(codeTemplate),
        name: clean(name),
        description: clean(description),
        version: String(toPositiveInt(version, 1)),
        is_active: normalizeTemplateStatus(isActive),
      },
    })
  },

  // tmpl03: GET /api/v1/templates/:id
  detail(id, options = {}) {
    return apiRequest(`/v1/templates/${encodeURIComponent(id)}`, {
      ...options,
      method: 'GET',
      successCodes: ['1000'],
    })
  },

  // tmpl04: PUT /api/v1/templates/:id
  update(id, { name, description, version, isActive } = {}, options = {}) {
    const body = {}
    if (name !== undefined) body.name = clean(name)
    if (description !== undefined) body.description = clean(description)
    if (version !== undefined) body.version = toPositiveInt(version, 1)
    if (isActive !== undefined) body.is_active = normalizeTemplateStatus(isActive)
    return apiRequest(`/v1/templates/${encodeURIComponent(id)}`, {
      ...options,
      method: 'PUT',
      successCodes: ['1000'],
      body,
    })
  },

  // tmpl05: DELETE /api/v1/templates/:id
  remove(id, options = {}) {
    return apiRequest(`/v1/templates/${encodeURIComponent(id)}`, {
      ...options,
      method: 'DELETE',
      successCodes: ['1000'],
    })
  },

  // sec01: POST /api/v1/templates/:template_id/sections
  createSection(templateId, { title, order, isRequired = false, filledBy = 'patient' } = {}, options = {}) {
    return apiRequest(`/v1/templates/${encodeURIComponent(templateId)}/sections`, {
      ...options,
      method: 'POST',
      successCodes: ['1000', '1001'],
      body: {
        title: clean(title),
        order: toPositiveInt(order, 1),
        is_required: isFlagTrue(isRequired),
        filled_by: clean(filledBy) === 'patdoc' ? 'docpat' : (clean(filledBy) || 'patient'),
      },
    })
  },

  // sec02: PUT /api/v1/templates/sections/:id
  updateSection(id, { title, order, isRequired, filledBy } = {}, options = {}) {
    const body = {}
    if (title !== undefined) body.title = clean(title)
    if (order !== undefined) body.order = toPositiveInt(order, 1)
    if (isRequired !== undefined) body.is_required = isFlagTrue(isRequired)
    if (filledBy !== undefined) body.filled_by = clean(filledBy) === 'patdoc' ? 'docpat' : clean(filledBy)
    return apiRequest(`/v1/templates/sections/${encodeURIComponent(id)}`, {
      ...options,
      method: 'PUT',
      successCodes: ['1000'],
      body,
    })
  },

  // sec03: DELETE /api/v1/templates/sections/:id
  removeSection(id, options = {}) {
    return apiRequest(`/v1/templates/sections/${encodeURIComponent(id)}`, {
      ...options,
      method: 'DELETE',
      successCodes: ['1000'],
    })
  },

  // ques01: POST /api/v1/templates/sections/:section_id/questions
  createQuestion(sectionId, payload = {}, options = {}) {
    const rawParent = payload.parentQuestionId ?? payload.parent_question_id
    const parentIdNum = rawParent !== undefined && rawParent !== null && String(rawParent).trim() !== ''
      ? Number(rawParent)
      : NaN
    const body = {
      question_id: clean(payload.questionId ?? payload.question_id),
      question_text: clean(payload.questionText ?? payload.question_text),
      type_question: clean(payload.typeQuestion ?? payload.type_question) || 'text',
      placeholder: clean(payload.placeholder),
      order: toPositiveInt(payload.order, 1),
      is_required: isFlagTrue(payload.isRequired ?? payload.is_required),
      parent_question_id: Number.isFinite(parentIdNum) ? parentIdNum : undefined,
      show_if_answer: parseDisplayCondition(payload.showIfAnswer ?? payload.show_if_answer) ?? undefined,
      help_text: clean(payload.helpText ?? payload.help_text) || undefined,
      allow_image: isFlagTrue(payload.allowImage ?? payload.allow_image),
    }
    if (Array.isArray(payload.options) && payload.options.length > 0) {
      body.options = serializeQuestionOptions(payload.options)
    }
    return apiRequest(`/v1/templates/sections/${encodeURIComponent(sectionId)}/questions`, {
      ...options,
      method: 'POST',
      successCodes: ['1000', '1001'],
      body,
    })
  },

  // ques02: PUT /api/v1/templates/questions/:id
  updateQuestion(id, payload = {}, options = {}) {
    const body = {}
    if (payload.questionText !== undefined || payload.question_text !== undefined) {
      body.question_text = clean(payload.questionText ?? payload.question_text)
    }
    if (payload.placeholder !== undefined) body.placeholder = clean(payload.placeholder)
    if (payload.order !== undefined) body.order = toPositiveInt(payload.order, 1)
    if (payload.isRequired !== undefined || payload.is_required !== undefined) {
      body.is_required = isFlagTrue(payload.isRequired ?? payload.is_required)
    }
    if (payload.allowImage !== undefined || payload.allow_image !== undefined) {
      body.allow_image = isFlagTrue(payload.allowImage ?? payload.allow_image)
    }
    if (payload.parentQuestionId !== undefined || payload.parent_question_id !== undefined) {
      const rawParent = payload.parentQuestionId ?? payload.parent_question_id
      const parentIdNum = rawParent !== undefined && rawParent !== null && String(rawParent).trim() !== ''
        ? Number(rawParent)
        : NaN
      body.parent_question_id = Number.isFinite(parentIdNum) ? parentIdNum : null
    }
    if (payload.showIfAnswer !== undefined || payload.show_if_answer !== undefined) {
      body.show_if_answer = parseDisplayCondition(payload.showIfAnswer ?? payload.show_if_answer) ?? null
    }
    if (Array.isArray(payload.options)) {
      body.options = serializeQuestionOptions(payload.options)
    }
    return apiRequest(`/v1/templates/questions/${encodeURIComponent(id)}`, {
      ...options,
      method: 'PUT',
      successCodes: ['1000'],
      body,
    })
  },

  // ques03: DELETE /api/v1/templates/questions/:id
  removeQuestion(id, options = {}) {
    return apiRequest(`/v1/templates/questions/${encodeURIComponent(id)}`, {
      ...options,
      method: 'DELETE',
      successCodes: ['1000'],
    })
  },
}

export function templateErrorMessage(err, fallback = 'Không thể thực hiện thao tác trên mẫu phiếu.') {
  const code = String(err?.code ?? '')
  const msg = String(err?.message ?? '')

  if (code === '4101' || /template not found/i.test(msg)) {
    return 'Không tìm thấy mẫu phiếu khám.'
  }
  if (code === '4102' || /template code already exists/i.test(msg)) {
    return 'Mã mẫu phiếu đã tồn tại trong hệ thống.'
  }
  if (code === '4103' || /section not found/i.test(msg)) {
    return 'Không tìm thấy phần nội dung (section).'
  }
  if (code === '4104' || /question not found/i.test(msg)) {
    return 'Không tìm thấy câu hỏi.'
  }
  if (code === '4105' || /template in use cannot be deleted/i.test(msg)) {
    return 'Mẫu phiếu đang được liên kết với bệnh án nên không thể xóa.'
  }
  if (code === '3101' || err?.status === 403) {
    return 'Bạn không có quyền quản lý mẫu phiếu khám.'
  }
  return msg || fallback
}
