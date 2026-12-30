import { ApiError, apiRequest } from '../../../shared/api/http.js'

const basePath = '/v1/medical_records'

function buildQuery(paramsObj) {
  const params = new URLSearchParams()
  for (const [key, value] of Object.entries(paramsObj)) {
    if (value !== undefined && value !== null && String(value).trim() !== '') {
      params.set(key, String(value).trim())
    }
  }
  const query = params.toString()
  return query ? `?${query}` : ''
}

export const medicalRecordsApi = {
  createSession(recordId, payload, options = {}) {
    return apiRequest(`/medical-records/${encodeURIComponent(recordId)}/session`, { ...options, method: 'POST', body: payload })
  },
  finishSession(sessionId, payload = {}, options = {}) {
    return apiRequest(`/sessions/${encodeURIComponent(sessionId)}/finish`, {
      ...options,
      method: 'POST',
      body: payload,
      successCodes: ['1000'],
    })
  },
  async visits(patientId, { page = 1, limit = 20 } = {}, options = {}) {
    const data = await apiRequest(`${basePath}/patients/${encodeURIComponent(patientId)}/visits${buildQuery({ page, limit })}`, options)
    if (!Array.isArray(data)) throw new ApiError('Dữ liệu lịch sử khám chưa đúng định dạng. Vui lòng thử lại.')
    return data
  },
  async visitDetail(sessionId, options = {}) {
    const data = await apiRequest(`${basePath}/visits/${encodeURIComponent(sessionId)}`, options)
    if (!data?.medical_session_id) throw new ApiError('Không đọc được thông tin phiên khám. Vui lòng thử lại.')
    return data
  },
  // medrec01
  getClassifyQuestions(options = {}) {
    return apiRequest(`${basePath}/classify-questions`, { ...options, returnEnvelope: true })
  },

  // medrec02
  classify(payload, options = {}) {
    return apiRequest(`${basePath}/classify`, {
      ...options,
      method: 'POST',
      body: payload,
    })
  },

  // medrec03
  create(payload, options = {}) {
    return apiRequest(basePath, {
      ...options,
      method: 'POST',
      body: payload,
      successCodes: ['1000'],
    })
  },

  createCustom(payload, options = {}) {
    return apiRequest(`${basePath}/custom`, {
      ...options,
      method: 'POST',
      body: payload,
      successCodes: ['1000'],
    })
  },

  // medrec04
  listAll({ status, patientId, assignedDoctorId, page = 1, limit = 20 } = {}, options = {}) {
    const query = buildQuery({
      status: status || undefined,
      patient_id: patientId || undefined,
      assigned_doctor_id: assignedDoctorId || undefined,
      page,
      limit,
    })
    return apiRequest(`${basePath}/all${query}`, options)
  },

  // medrec05
  detail(id, options = {}) {
    return apiRequest(`${basePath}/${encodeURIComponent(id)}`, options)
  },

  // medrec06
  summary(id, options = {}) {
    return apiRequest(`${basePath}/${encodeURIComponent(id)}/summary`, options)
  },

  // medrec07
  accept(id, options = {}) {
    return apiRequest(`${basePath}/${encodeURIComponent(id)}/accept`, {
      ...options,
      method: 'POST',
    })
  },

  // medrec08
  getAnswers(id, options = {}) {
    return apiRequest(`${basePath}/${encodeURIComponent(id)}/answers`, options)
  },

  // medrec10
  updateAnswers(id, answers, options = {}) {
    return apiRequest(`${basePath}/${encodeURIComponent(id)}/answers`, {
      ...options,
      method: 'PUT',
      body: Array.isArray(answers) ? { answers } : answers,
    })
  },

  getSessionAnswers(sessionId, options = {}) {
    return apiRequest(`/v1/sessions/${encodeURIComponent(sessionId)}/answers`, options)
  },

  updateSessionAnswers(sessionId, answers, options = {}) {
    return apiRequest(`/v1/sessions/${encodeURIComponent(sessionId)}/answers`, {
      ...options,
      method: 'PUT',
      body: Array.isArray(answers) ? { answers } : answers,
    })
  },

  // medrec11
  complete(id, { status = 'completed', instructions = '' } = {}, options = {}) {
    return apiRequest(`${basePath}/${encodeURIComponent(id)}`, {
      ...options,
      method: 'PUT',
      body: { status, instructions },
    })
  },

  // medrec13
  history(patientId, { status, page = 1, limit = 50 } = {}, options = {}) {
    const query = buildQuery({
      status: status || undefined,
      page,
      limit,
    })
    return apiRequest(`${basePath}/patients/${encodeURIComponent(patientId)}/history${query}`, options)
  },

  // medrec14
  remove(id, options = {}) {
    return apiRequest(`${basePath}/${encodeURIComponent(id)}`, {
      ...options,
      method: 'DELETE',
    })
  },

  // Optional template metadata lookup for answers labels
  getTemplateDetail(templateId, options = {}) {
    return apiRequest(`/v1/templates/${encodeURIComponent(templateId)}`, options)
  },
}

export function medicalRecordErrorMessage(error, context = {}) {
  if (!error) return 'Không thể hoàn tất yêu cầu.'
  const code = error.code ? String(error.code) : ''
  const recordCode = context.recordCode || ''

  const byCode = {
    '3101': 'Phiên đăng nhập đã hết hạn. Vui lòng đăng nhập lại.',
    '3102': recordCode
      ? `Chỉ quản trị viên mới có quyền xóa bệnh án. Bệnh án ${recordCode} vẫn được giữ nguyên.`
      : 'Chỉ quản trị viên mới có quyền xóa bệnh án.',
    '3103': 'Bạn không có quyền thực hiện thao tác dành cho bác sĩ.',
    '3105': 'Chỉ bác sĩ phụ trách mới có thể chốt bệnh án này. Nội dung chỉ dẫn đang nhập được giữ nguyên.',
    '3106': 'Bạn chỉ có thể xem hồ sơ của mình.',
    '4000': error.message || 'Tham số yêu cầu không hợp lệ.',
    '4001': 'Không tìm thấy bệnh án này.',
    '4003': 'Bệnh án đã chốt. Phiếu trả lời ở chế độ chỉ đọc và không thể chỉnh sửa.',
    '4004': 'Bệnh án không còn ở trạng thái chờ tiếp nhận.',
    '4005': 'Bệnh án đã được bác sĩ khác tiếp nhận.',
    '4006': 'Vui lòng trả lời đầy đủ các câu hỏi.',
    '4101': 'Mẫu phiếu đã chọn không còn khả dụng. Vui lòng phân loại lại.',
  }

  if (code && byCode[code]) return byCode[code]
  if (error.status === 404) return 'Không tìm thấy bệnh án này.'
  if (error.status === 403) return 'Bạn không có quyền truy cập tài nguyên này.'
  if (error instanceof ApiError && error.message) return error.message
  return 'Không kết nối được máy chủ. Vui lòng thử lại.'
}
