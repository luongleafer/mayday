import { ApiError, apiRequest } from '../../../shared/api/http.js'

const basePath = '/v1/doctor/patients'

function buildSearchQuery({ keyword, gender, minYear, maxYear, sortBy, sortDir, page = 1, limit = 10 } = {}) {
  const params = new URLSearchParams()
  if (keyword && keyword.trim()) params.set('keyword', keyword.trim())
  if (gender) params.set('gender', gender)
  if (minYear !== undefined && minYear !== null && String(minYear).trim() !== '') {
    params.set('min_year', String(minYear).trim())
  }
  if (maxYear !== undefined && maxYear !== null && String(maxYear).trim() !== '') {
    params.set('max_year', String(maxYear).trim())
  }
  if (sortBy) {
    params.set('sort_by', sortBy)
    params.set('sort_dir', sortDir || 'asc')
  }
  params.set('page', String(page))
  params.set('limit', String(limit))
  return params.toString()
}

export const patientsApi = {
  async search(filters = {}, options = {}) {
    const query = buildSearchQuery(filters)
    const envelope = await apiRequest(`${basePath}?${query}`, {
      ...options,
      returnEnvelope: true,
    })
    const items = Array.isArray(envelope?.data) ? envelope.data : []
    const parsedTotal = Number(envelope?.total_records)
    const totalRecords = Number.isFinite(parsedTotal) && parsedTotal >= 0 ? parsedTotal : items.length
    return { items, totalRecords }
  },

  create(payload, options = {}) {
    return apiRequest(basePath, {
      ...options,
      method: 'POST',
      body: payload,
      successCodes: ['1000', '1001'],
    })
  },
}

export function patientErrorMessage(error) {
  if (!error) return 'Không thể hoàn tất yêu cầu.'
  const byCode = {
    '3006': 'Số điện thoại này đã có trong hệ thống.',
    '3101': 'Phiên đăng nhập đã hết hạn. Vui lòng đăng nhập lại.',
    '3103': 'Bạn không có quyền tra cứu bệnh nhân.',
    '1002': 'Vui lòng nhập đầy đủ thông tin bắt buộc.',
    '1004': 'Giá trị thông tin không hợp lệ.',
    '4000': 'Tham số tìm kiếm không hợp lệ.',
  }
  if (error.code && byCode[String(error.code)]) return byCode[String(error.code)]
  if (error.status === 403) return 'Bạn không có quyền tra cứu bệnh nhân.'
  if (error instanceof ApiError && error.message) return error.message
  return 'Không kết nối được máy chủ. Vui lòng thử lại.'
}
