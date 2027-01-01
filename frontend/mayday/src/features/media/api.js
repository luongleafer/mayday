import { apiRequest } from '../../shared/api/http.js'

const root = import.meta.env?.VITE_API_BASE_URL?.replace(/\/+$/, '').endsWith('/v1') ? '' : '/v1'
const images = root + '/image-attachments'
const answers = root + '/answer-images'
const created = ['1000', '1001']

export const mediaApi = {
  library: (id, options) => apiRequest(images + '/user/' + encodeURIComponent(id), options),
  upload: (body, options) => apiRequest(images + '/upload', { ...options, method: 'POST', body, successCodes: created }),
  remove: (id, options) => apiRequest(images + '/' + encodeURIComponent(id), { ...options, method: 'DELETE' }),
  linked: (id, options) => apiRequest(answers + '/' + encodeURIComponent(id), options),
  link: (body, options) => apiRequest(answers, { ...options, method: 'POST', body, successCodes: created }),
  linkBatch: (body, options) => apiRequest(answers + '/batch', { ...options, method: 'POST', body, successCodes: created }),
  unlink: (id, options) => apiRequest(answers + '/' + encodeURIComponent(id), { ...options, method: 'DELETE' }),
  void: (id, reason, options) => apiRequest(images + '/' + encodeURIComponent(id) + '/void', { ...options, method: 'POST', body: { reason }, successCodes: created }),
}

export function mediaError(error) {
  const messages = {
    '1002': 'Vui lòng điền đủ thông tin bắt buộc.',
    '1003': 'Định dạng tệp hoặc dữ liệu không hợp lệ.',
    '1004': 'Dữ liệu không hợp lệ hoặc bệnh án đã đóng.',
    '1006': 'Tệp vượt quá dung lượng cho phép.',
    '1007': 'Không thể tải ảnh lên kho lưu trữ.',
    '1008': 'Câu trả lời đã đạt giới hạn số ảnh.',
    '1009': 'Bạn không có quyền thực hiện thao tác này.',
    '1010': 'Ảnh này đã được gắn vào câu trả lời.',
    '9992': 'Không tìm thấy bản ghi được yêu cầu.',
  }
  return messages[error.code] || (error.status === 403 ? messages['1009'] : error.message || 'Vui lòng thử lại.')
}
