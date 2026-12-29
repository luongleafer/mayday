import { ApiError, apiRequest } from '../../shared/api/http.js'

const base = '/v1/uas7-scores'
const recordQuery = recordId => recordId ? '?medical_record_id=' + encodeURIComponent(recordId) : ''
export const uas7Api = {
  eligibility: (_id, options) => apiRequest(`${base}/eligibility`, options),
  history: (patientId, options, recordId) => apiRequest(`${base}/patient/${encodeURIComponent(patientId)}${recordQuery(recordId)}`, options),
  patientCycles: (patientId, options, recordId) => apiRequest(`${base}/patient/${encodeURIComponent(patientId)}/cycles${recordQuery(recordId)}`, options),
  create: (values, options) => apiRequest(base, { ...options, method: 'POST', body: values, successCodes: ['1000', '1001'] }),
  cycles: (_id, options) => apiRequest(`${base}/cycles`, options),
  cycleScores: (cycleId, options) => apiRequest(`${base}/cycles/${encodeURIComponent(cycleId)}`, options),
  createCycle: (values, options) => apiRequest(`${base}/cycles`, { ...options, method: 'POST', body: values, successCodes: ['1000', '1001'] }),
}

export function uas7Error(error, operation) {
  const messages = operation === 'daily-score' ? {
    '1002': 'Vui lòng nhập đủ ngày chấm điểm, bệnh án và hai điểm triệu chứng.',
    '1010': 'Bạn đã gửi điểm cho ngày này. Mỗi ngày chỉ được gửi một lần.',
  } : {
    '1003': 'Ngày bắt đầu đợt chấm điểm không hợp lệ.',
    '1010': 'Đợt chấm điểm này bị trùng thời gian với một đợt đã có.',
    '2006': 'Ngày chấm điểm không hợp lệ.',
    '5002': 'Bạn đã gửi điểm cho ngày này. Mỗi ngày chỉ được gửi một lần.',
    '5003': 'Điểm ngứa ISS7 phải từ 0 đến 3.',
    '5004': 'Điểm sẩn phù HSS7 phải từ 0 đến 3.',
    '4001': 'Mã bệnh án không hợp lệ.',
    '3007': 'Không tìm thấy bệnh nhân.',
    '3101': 'Phiên đăng nhập đã hết hạn.',
  }
  return messages[error?.code] || (error?.status === 403 ? 'Bạn không có quyền thực hiện thao tác này.' : error instanceof ApiError ? error.message : 'Không kết nối được máy chủ. Vui lòng thử lại.')
}
