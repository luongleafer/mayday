import { apiRequest } from '../../shared/api/http.js'

const base = '/v1'
const id = encodeURIComponent
const created = { method: 'POST', successCodes: ['1000', '1001'] }
export function parseLesionRoute(pathname) {
  const match = /^\/lesions(?:\/([^/]+))?(?:\/([^/]+))?\/?$/.exec(pathname)
  if (!match) return null
  try { return { episodeId: match[1] && decodeURIComponent(match[1]), locationId: match[2] && decodeURIComponent(match[2]) } } catch { return null }
}
export const lesionsApi = {
  list: (record, options) => apiRequest(base + '/lesion-episodes/my' + (record ? '?medical_record_id=' + id(record) : ''), options),
  detail: (episode, options) => apiRequest(base + '/lesion-episodes/' + id(episode), options),
  createEpisode: (body, options) => apiRequest(base + '/lesion-episodes', { ...options, ...created, body }),
  updateEpisode: (episode, body, options) => apiRequest(base + '/lesion-episodes/' + id(episode), { ...options, method: 'PATCH', body }),
  deleteEpisode: (episode, options) => apiRequest(base + '/lesion-episodes/' + id(episode), { ...options, method: 'DELETE' }),
  locations: (episode, options) => apiRequest(base + '/lesion-locations/episode/' + id(episode), options),
  createLocation: (body, options) => apiRequest(base + '/lesion-locations', { ...options, ...created, body }),
  updateLocation: (location, body, options) => apiRequest(base + '/lesion-locations/' + id(location), { ...options, method: 'PATCH', body }),
  deleteLocation: (location, options) => apiRequest(base + '/lesion-locations/' + id(location), { ...options, method: 'DELETE' }),
  photos: (location, options) => apiRequest(base + '/lesion-photos/location/' + id(location), options),
  createPhoto: (body, options) => apiRequest(base + '/lesion-photos', { ...options, ...created, body }),
  updatePhoto: (photo, body, options) => apiRequest(base + '/lesion-photos/' + id(photo) + '/milestone', { ...options, method: 'PATCH', body }),
  deletePhoto: (photo, options) => apiRequest(base + '/lesion-photos/' + id(photo), { ...options, method: 'DELETE' }),
}

export const milestones = { start: 'Khởi phát', peak: 'Cao điểm', normal: 'Trở lại bình thường' }
export function lesionError(error) {
  return ({
    '1002': 'Vui lòng điền đủ thông tin bắt buộc.',
    '1003': 'Định dạng dữ liệu chưa hợp lệ.',
    '1004': 'Giá trị chưa hợp lệ. Điểm triệu chứng phải từ 0 đến 10.',
    '1009': 'Bạn không có quyền truy cập dữ liệu này.',
    '1010': 'Bệnh án đã đóng hoặc thao tác đã được thực hiện.',
    '9992': 'Dữ liệu này không còn tồn tại.',
    '9994': 'Chưa có dữ liệu hoặc chưa có bệnh án đang hoạt động.',
    '4002': 'Bệnh án không tồn tại hoặc đã đóng.',
  })[error?.code] || (error?.status === 403 ? 'Bạn không có quyền thực hiện thao tác này.' : 'Không thể hoàn tất yêu cầu. Vui lòng thử lại.')
}
export function tags(value) {
  if (Array.isArray(value)) return value
  try { const result = JSON.parse(value || '[]'); return Array.isArray(result) ? result : [] } catch { return [] }
}
export function safeImage(value) {
  if (!value) return undefined
  try { const url = new URL(value, window.location.origin); return ['http:', 'https:'].includes(url.protocol) ? url.href : undefined } catch { return undefined }
}
