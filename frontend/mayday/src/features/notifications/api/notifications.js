import { apiRequest } from '../../../shared/api/http.js'
import { normalizeNotificationItem } from '../model/notifications.js'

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
      successCodes: ['1000'],
      body: {
        fcm_token: String(fcmToken ?? '').trim(),
        device_type: String(deviceType ?? 'web').trim() || 'web',
      },
    })
  },

  // Gỡ / vô hiệu hóa token thiết bị khi tắt thông báo đẩy
  unregisterDeviceToken({ fcmToken } = {}, options = {}) {
    return apiRequest('/v1/notifications/devices', {
      ...options,
      method: 'DELETE',
      successCodes: ['1000'],
      body: {
        fcm_token: String(fcmToken ?? '').trim(),
      },
    })
  },

  // notif01: GET /api/v1/notifications/?page=&limit=
  async list({ page = 1, limit = 20 } = {}, options = {}) {
    const query = buildQuery({ page, limit })
    const envelope = await apiRequest(`/v1/notifications/${query}`, {
      ...options,
      method: 'GET',
      successCodes: ['1000'],
      returnEnvelope: true,
    })

    const rawList = Array.isArray(envelope?.data) ? envelope.data : []
    const items = rawList.map(normalizeNotificationItem).filter(Boolean)
    const totalRecords = Number(envelope?.total_records ?? items.length)
    const unreadCount = Number(
        envelope?.unread_count ?? items.filter((it) => !it.is_read).length,
    )

    return {
      items,
      totalRecords: Number.isFinite(totalRecords) ? totalRecords : items.length,
      unreadCount: Number.isFinite(unreadCount) ? unreadCount : 0,
    }
  },

  // notif02: PUT /api/v1/notifications/:id/read
  async markAsRead(id, options = {}) {
    const raw = await apiRequest(`/v1/notifications/${encodeURIComponent(id)}/read`, {
      ...options,
      method: 'PUT',
      successCodes: ['1000'],
    })
    return normalizeNotificationItem(raw)
  },

  // notif04: DELETE /api/v1/notifications/:id
  remove(id, options = {}) {
    return apiRequest(`/v1/notifications/${encodeURIComponent(id)}`, {
      ...options,
      method: 'DELETE',
      successCodes: ['1000'],
    })
  },

  // 4.9.4: POST /api/v1/notifications/broadcast
  broadcast({ title, body, roles = [], appCode, sendPush = true } = {}, options = {}) {
    return apiRequest('/v1/notifications/broadcast', {
      ...options,
      method: 'POST',
      successCodes: ['1000'],
      body: {
        title: String(title ?? '').trim(),
        body: String(body ?? '').trim(),
        roles: Array.isArray(roles) ? roles : [],
        ...(appCode ? { app_code: String(appCode).trim() } : {}),
        send_push: Boolean(sendPush),
      },
    })
  },
}

export function notificationErrorMessage(err, fallback = 'Không thể thực hiện thao tác thông báo.') {
  const code = String(err?.code ?? '')
  const msg = String(err?.message ?? '')

  if (code === '9998' || err?.status === 401) {
    return 'Phiên đăng nhập không hợp lệ hoặc đã hết hạn.'
  }
  if (code === '9992' || code === '9102' || /not found|không tìm thấy thông báo/i.test(msg)) {
    return 'Thông báo không tồn tại hoặc đã bị xóa.'
  }
  if (code === '1009' || code === '3101' || code === '3106' || err?.status === 403) {
    return 'Bạn không có quyền thao tác trên thông báo này.'
  }
  if (code === '9101' || code === '1002' || /fcm token is required/i.test(msg)) {
    return 'Thiếu mã thiết bị (FCM token) để đăng ký thông báo đẩy.'
  }
  if (code === '1003' || code === '1004') {
    return 'Dữ liệu thông báo gửi lên không hợp lệ.'
  }
  if (/messaging\/permission-blocked|notification permission/i.test(msg)) {
    return 'Trình duyệt đang chặn quyền thông báo. Vui lòng bật lại trong cài đặt trình duyệt.'
  }
  if (/messaging\/unsupported-browser|failed-service-worker-registration/i.test(msg)) {
    return 'Trình duyệt hiện tại chưa hỗ trợ hoặc không đăng ký được Service Worker cho Web Push.'
  }
  return msg || fallback
}

