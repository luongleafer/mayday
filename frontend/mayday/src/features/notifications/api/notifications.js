import { apiRequest } from '../../../shared/api/http.js'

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

export const notificationsApi = {
  // token01: POST /api/v1/notifications/
  registerDeviceToken({ fcmToken, deviceType = 'web' } = {}, options = {}) {
    return apiRequest('/v1/notifications/', {
      ...options,
      method: 'POST',
      successCodes: ['1000', '1001'],
      body: {
        fcm_token: String(fcmToken ?? '').trim(),
        device_type: String(deviceType ?? 'web').trim() || 'web',
      },
    })
  },

  // notif01: GET /api/v1/notifications/?page=&limit=
  list({ page = 1, limit = 20 } = {}, options = {}) {
    const query = buildQuery({ page, limit })
    return apiRequest(`/v1/notifications/${query}`, {
      ...options,
      method: 'GET',
      successCodes: ['1000'],
    })
  },

  // notif02: PUT /api/v1/notifications/:id/read
  markAsRead(id, options = {}) {
    return apiRequest(`/v1/notifications/${encodeURIComponent(id)}/read`, {
      ...options,
      method: 'PUT',
      successCodes: ['1000'],
    })
  },

  // notif04: DELETE /api/v1/notifications/:id
  remove(id, options = {}) {
    return apiRequest(`/v1/notifications/${encodeURIComponent(id)}`, {
      ...options,
      method: 'DELETE',
      successCodes: ['1000'],
    })
  },
}

export function notificationErrorMessage(err, fallback = 'Không thể thực hiện thao tác thông báo.') {
  const code = String(err?.code ?? '')
  const msg = String(err?.message ?? '')

  if (code === '9101' || /fcm token is required/i.test(msg)) {
    return 'Thiếu mã thiết bị (FCM token) để đăng ký thông báo đẩy.'
  }
  if (code === '9102' || /notification not found/i.test(msg)) {
    return 'Không tìm thấy thông báo này hoặc bạn không có quyền thao tác.'
  }
  if (code === '3101' || code === '3106' || err?.status === 403) {
    return 'Bạn không có quyền truy cập thông báo này.'
  }
  return msg || fallback
}
