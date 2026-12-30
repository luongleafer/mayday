import { ApiError, apiRequest } from '../../../shared/api/http.js'
import { parseDisplayCondition } from '../model/templates.js'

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

function toBool(value, fallback = false) {
  if (value === undefined || value === null || value === '') return fallback
  if (typeof value === 'boolean') return value
  const str = String(value).trim().toLowerCase()
  return str === '1' || str === 'true'
}

function toIntOrUndefined(value) {
  if (value === undefined || value === null || String(value).trim() === '') return undefined
  const num = Number(value)
  return Number.isInteger(num) && num > 0 ? num : undefined
}

function templateWriteStatus(value) {
  const status = value == null ? '' : String(value).trim()
  if (!status || status === 'NHAP' || status === '1') return '1'
  if (status === 'NGUNG_DUNG' || status === '0') return '0'
  throw new ApiError('Chưa hỗ trợ phát hành mẫu sang trạng thái Đang dùng.')
}

export const templatesApi = {
  publish(id, options = {}) {
    return apiRequest(`/v1/templates/${encodeURIComponent(id)}/publish`, {
      ...options, method: 'POST', successCodes: ['1000'],
    })
  },
  nextVersionInfo(id, options = {}) {
    return apiRequest(`/v1/templates/${encodeURIComponent(id)}/next-version`, {
      ...options,
      method: 'GET',
      successCodes: ['1000'],
    })
  },
  createNewVersion(sourceId, { description, version, phamViChiaSe } = {}, options = {}) {
    const body = {}
    if (description !== undefined) body.description = clean(description)
    const parsedVersion = toIntOrUndefined(version)
    if (parsedVersion !== undefined) body.version = String(parsedVersion)
    if (phamViChiaSe != null && String(phamViChiaSe).trim() !== '') {
      body.pham_vi_chia_se = clean(phamViChiaSe).toUpperCase()
    }
    return apiRequest(`/v1/templates/${encodeURIComponent(sourceId)}/new-version`, {
      ...options,
      method: 'POST',
      successCodes: ['1000'],
      body,
    })
  },
  // tmpl02: GET /api/v1/templates/all (backend uses 0-indexed page)
  listAll({ page = 1, limit = 20, isActive, phamViChiaSe, usableOnly } = {}, options = {}) {
    const zeroBasedPage = Math.max(0, Number(page || 1) - 1)
    const query = buildQuery({
      page: zeroBasedPage,
      limit,
      is_active: isActive,
      pham_vi_chia_se: phamViChiaSe,
      usable_only: usableOnly ? 'true' : undefined,
    })
    return apiRequest(`/v1/templates/all${query}`, {
      ...options,
      method: 'GET',
      successCodes: ['1000'],
    })
  },

  // tmpl01: POST /api/v1/templates
  create({ codeTemplate, name, description, version = '1', isActive = 'NHAP', phamViChiaSe } = {}, options = {}) {
    const parsedVersion = parseInt(String(version ?? '1'), 10)
    const body = {
      code_template: clean(codeTemplate).toUpperCase(),
      name: clean(name),
      description: clean(description),
      version: String(Number.isFinite(parsedVersion) && parsedVersion > 0 ? parsedVersion : 1),
      is_active: templateWriteStatus(isActive),
    }
    if (phamViChiaSe != null && String(phamViChiaSe).trim() !== '') {
      body.pham_vi_chia_se = clean(phamViChiaSe).toUpperCase()
    }
    return apiRequest('/v1/templates', {
      ...options,
      method: 'POST',
      successCodes: ['1000'],
      body,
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
  update(id, { codeTemplate, name, description, version, isActive, phamViChiaSe } = {}, options = {}) {
    const body = {}
    if (codeTemplate !== undefined) body.code_template = clean(codeTemplate).toUpperCase()
    if (name !== undefined) body.name = clean(name)
    if (description !== undefined) body.description = clean(description)
    const parsedVersion = toIntOrUndefined(version)
    if (parsedVersion !== undefined) body.version = parsedVersion
    if (isActive != null && String(isActive).trim() !== '') body.is_active = templateWriteStatus(isActive)
    if (phamViChiaSe != null && String(phamViChiaSe).trim() !== '') {
      body.pham_vi_chia_se = clean(phamViChiaSe).toUpperCase()
    }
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
      successCodes: ['1000'],
      body: {
        title: clean(title),
        order: String(toIntOrUndefined(order) ?? 1),
        is_required: toBool(isRequired, false) ? '1' : '0',
        filled_by: filledBy === 'docpat' ? 'patdoc' : clean(filledBy) || 'patient',
      },
    })
  },

  // sec02: PUT /api/v1/templates/sections/:id
  updateSection(id, { title, order, isRequired, filledBy } = {}, options = {}) {
    const body = {}
    if (title !== undefined) body.title = clean(title)
    const parsedOrder = toIntOrUndefined(order)
    if (parsedOrder !== undefined) body.order = String(parsedOrder)
    if (isRequired !== undefined) body.is_required = toBool(isRequired, false) ? '1' : '0'
    if (filledBy !== undefined && clean(filledBy) !== '') body.filled_by = filledBy === 'docpat' ? 'patdoc' : clean(filledBy)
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
    const type = clean(payload.typeQuestion ?? payload.type_question) || 'text'
    const minRaw = payload.minValue ?? payload.min_value
    const maxRaw = payload.maxValue ?? payload.max_value
    const body = {
      question_id: clean(payload.questionId ?? payload.question_id).toUpperCase(),
      question_text: clean(payload.questionText ?? payload.question_text),
      type_question: type,
      order: String(toIntOrUndefined(payload.order) ?? 1),
      is_required: toBool(payload.isRequired ?? payload.is_required, false) ? '1' : '0',
      parent_question_id: toIntOrUndefined(payload.parentQuestionId ?? payload.parent_question_id),
      show_if_answer: parseDisplayCondition(payload.showIfAnswer ?? payload.show_if_answer),
      help_text: clean(payload.helpText ?? payload.help_text) || undefined,
      allow_image: toBool(payload.allowImage ?? payload.allow_image, false),
    }
    if (type === 'number') {
      const unitVal = clean(payload.unit)
      if (unitVal) body.unit = unitVal
      if (minRaw !== undefined && minRaw !== null && String(minRaw).trim() !== '') {
        body.min_value = Number(minRaw)
      }
      if (maxRaw !== undefined && maxRaw !== null && String(maxRaw).trim() !== '') {
        body.max_value = Number(maxRaw)
      }
    }
    if (Array.isArray(payload.options) && payload.options.length > 0) {
      body.options = payload.options.map((opt, idx) => ({
        option_text: clean(opt.optionText ?? opt.option_text),
        option_value: clean(opt.optionValue ?? opt.option_value) || clean(opt.optionText ?? opt.option_text),
        order: toIntOrUndefined(opt.order) ?? idx + 1,
        trigger_image_upload: toBool(opt.triggerImageUpload ?? opt.trigger_image_upload, false),
      }))
    }
    return apiRequest(`/v1/templates/sections/${encodeURIComponent(sectionId)}/questions`, {
      ...options,
      method: 'POST',
      successCodes: ['1000'],
      body,
    })
  },

  // ques02: PUT /api/v1/templates/questions/:id
  updateQuestion(id, payload = {}, options = {}) {
    const body = {}
    if (payload.questionText !== undefined || payload.question_text !== undefined) {
      body.question_text = clean(payload.questionText ?? payload.question_text)
    }
    const type = payload.typeQuestion !== undefined || payload.type_question !== undefined
      ? clean(payload.typeQuestion ?? payload.type_question)
      : undefined
    if (type !== undefined) {
      body.type_question = type
    }
    if (type === undefined || type === 'number') {
      if (payload.unit !== undefined) body.unit = clean(payload.unit)
      const minRaw = payload.minValue ?? payload.min_value
      const maxRaw = payload.maxValue ?? payload.max_value
      if (minRaw !== undefined && minRaw !== null && String(minRaw).trim() !== '') {
        body.min_value = Number(minRaw)
      }
      if (maxRaw !== undefined && maxRaw !== null && String(maxRaw).trim() !== '') {
        body.max_value = Number(maxRaw)
      }
    }
    const parsedOrder = toIntOrUndefined(payload.order)
    if (parsedOrder !== undefined) body.order = parsedOrder
    if (payload.isRequired !== undefined || payload.is_required !== undefined) {
      body.is_required = toBool(payload.isRequired ?? payload.is_required, false)
    }
    if (payload.parentQuestionId !== undefined || payload.parent_question_id !== undefined) {
      const parsedParent = toIntOrUndefined(payload.parentQuestionId ?? payload.parent_question_id)
      if (parsedParent !== undefined) {
        body.parent_question_id = parsedParent
      } else {
        body.clear_parent = true
      }
    }
    if (payload.showIfAnswer !== undefined || payload.show_if_answer !== undefined) {
      const cond = parseDisplayCondition(payload.showIfAnswer ?? payload.show_if_answer)
      if (cond !== undefined) {
        body.show_if_answer = cond
      } else {
        body.clear_show_if_answer = true
      }
    }
    if (Array.isArray(payload.options)) {
      body.options = payload.options.map((opt, idx) => ({
        option_text: clean(opt.optionText ?? opt.option_text),
        option_value: clean(opt.optionValue ?? opt.option_value) || clean(opt.optionText ?? opt.option_text),
        order: toIntOrUndefined(opt.order) ?? idx + 1,
        trigger_image_upload: toBool(opt.triggerImageUpload ?? opt.trigger_image_upload, false),
      }))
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
  if (code === '4102' || code === '9996' || /template code already exists|user existed/i.test(msg)) {
    return 'Mã mẫu phiếu đã tồn tại trong hệ thống.'
  }
  if (code === '4103' || /section not found/i.test(msg)) {
    return 'Không tìm thấy phần nội dung (section).'
  }
  if (code === '4104' || /question not found/i.test(msg)) {
    return 'Không tìm thấy câu hỏi.'
  }
  if (code === '4105' || /template in use cannot be deleted|being used by medical records/i.test(msg)) {
    return 'Mẫu phiếu đang được liên kết với bệnh án nên không thể xóa.'
  }
  if (code === '9992') {
    return 'Không tìm thấy dữ liệu mẫu phiếu.'
  }
  if (code === '1002') {
    return msg && !/^parameter is not enough\.?$/i.test(msg.trim())
      ? msg
      : 'Vui lòng nhập đầy đủ các trường bắt buộc.'
  }
  if (code === '1003') {
    return msg && !/^parameter type is invalid\.?$/i.test(msg.trim())
      ? msg
      : 'Kiểu dữ liệu gửi lên không hợp lệ.'
  }
  if (code === '1004') {
    return msg && !/^parameter value is invalid\.?$/i.test(msg.trim())
      ? msg
      : 'Giá trị tham số không hợp lệ.'
  }
  if (code === '3101' || code === '1009' || err?.status === 403) {
    return msg && !/^(not access\.?|không thể hoàn tất yêu cầu\.?|unauthorized|forbidden)$/i.test(msg.trim())
      ? msg
      : 'Bạn không có quyền quản lý mẫu phiếu khám.'
  }
  return msg || fallback
}
