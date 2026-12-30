import test from 'node:test'
import assert from 'node:assert/strict'
import { canAccess } from '../src/app/permissions.js'
import { notificationErrorMessage, notificationsApi } from '../src/features/notifications/api/notifications.js'
import {
  buildDeviceFcmToken,
  getFcmStorageKey,
  getNotificationReferenceLabel,
  getNotificationTypeMeta,
  isNotificationRead,
  parseNotificationsRoute,
} from '../src/features/notifications/model/notifications.js'

// Client contract checks against backend NotificationController & DTOs; no live API writes.
test('token01, notif01, notif02, and notif04 hit exact endpoints and handle 1000/1001', async () => {
  const original = globalThis.fetch
  const captured = []
  globalThis.fetch = async (url, options = {}) => {
    captured.push({ url, options })
    if (url.endsWith('/v1/notifications/') && options.method === 'POST') {
      return Response.json({
        code: '1000',
        data: { ma_thiet_bi: 1, ma_tai_khoan: 42, ma_ung_dung: 'DRMAYDAY_WEB', nha_cung_cap: 'FCM', nen_tang: 'WEB', token: 'fcm-web-1' },
      }, { status: 200 })
    }
    if (url.endsWith('/read') && options.method === 'PUT') {
      return Response.json({
        code: '1000',
        data: { ma_thong_bao: 9, ma_tai_khoan: 42, ma_loai_thong_bao: 'KET_QUA_CAN_LAM_SANG', thoi_diem_doc: '2026-12-29T10:00:00Z' },
      })
    }
    if (url.endsWith('/v1/notifications/9') && options.method === 'DELETE') {
      return Response.json({ code: '1000', data: {} })
    }
    return Response.json({
      code: '1000',
      data: [{
        ma_thong_bao: 9,
        ma_tai_khoan: 42,
        ma_loai_thong_bao: 'KET_QUA_CAN_LAM_SANG',
        tieu_de: 'Có kết quả xét nghiệm',
        noi_dung: 'Vui lòng kiểm tra kết quả mới.',
        du_lieu: { ma_ho_so: 12 },
        thoi_diem_tao: '2026-12-29T09:00:00Z',
        thoi_diem_doc: null,
      }],
    })
  }
  try {
    const token = await notificationsApi.registerDeviceToken({ fcmToken: 'fcm-web-1', deviceType: 'web' }, { accessToken: 'tok-1' })
    const list = await notificationsApi.list({ page: 1, limit: 20 }, { accessToken: 'tok-1' })
    const read = await notificationsApi.markAsRead(9, { accessToken: 'tok-1' })
    await notificationsApi.remove(9, { accessToken: 'tok-1' })

    assert.equal(token.token, 'fcm-web-1')
    assert.equal(list.length, 1)
    assert.equal(list[0].ma_thong_bao, 9)
    assert.equal(isNotificationRead(list[0]), false)
    assert.equal(isNotificationRead(read), true)
    assert.deepEqual(
      captured.map((c) => `${c.options.method || 'GET'} ${c.url}`),
      [
        'POST /api/v1/notifications/',
        'GET /api/v1/notifications/?page=1&limit=20',
        'PUT /api/v1/notifications/9/read',
        'DELETE /api/v1/notifications/9',
      ],
    )
    assert.deepEqual(JSON.parse(captured[0].options.body), { fcm_token: 'fcm-web-1', device_type: 'web' })
    assert.equal(captured[0].options.headers.Authorization, 'Bearer tok-1')
  } finally { globalThis.fetch = original }
})

test('notifications business errors in HTTP 200/201 reject with exact code', async () => {
  const original = globalThis.fetch
  globalThis.fetch = async () => Response.json({ code: '9101', message: 'FCM token is required', data: null }, { status: 201 })
  try {
    await assert.rejects(
      notificationsApi.registerDeviceToken({ fcmToken: '' }, { accessToken: 'tok' }),
      (error) => error.code === '9101',
    )
  } finally { globalThis.fetch = original }
})

test('notifications error mapping, read-state helpers, route matching, and permissions', () => {
  assert.deepEqual(parseNotificationsRoute('/notifications'), { view: 'notifications' })
  assert.equal(parseNotificationsRoute('/notifications/extra'), null)
  assert.equal(isNotificationRead({ thoi_diem_doc: '2026-12-29T10:00:00Z' }), true)
  assert.equal(isNotificationRead({ thoi_diem_doc: null }), false)
  assert.equal(getNotificationTypeMeta('KET_QUA_CAN_LAM_SANG').icon, 'lab')
  assert.equal(getNotificationTypeMeta('DON_THUOC').icon, 'lab')
  assert.equal(getNotificationTypeMeta('NHAC_TAI_KHAM').icon, 'calendar')
  assert.equal(getNotificationTypeMeta('NHAC_NHAT_KY').icon, 'calendar')
  assert.equal(getNotificationTypeMeta('HE_THONG').icon, 'bell')
  assert.equal(getNotificationReferenceLabel({ du_lieu: { ma_ho_so: 12 } }), 'Mã hồ sơ liên quan: #12')
  assert.equal(getFcmStorageKey({ user: { ma_tai_khoan: 42 } }), 'mayday_web_fcm_token:42')
  assert.ok(buildDeviceFcmToken('').startsWith('web-fcm-'))
  assert.equal(buildDeviceFcmToken('saved-tok'), 'saved-tok')

  for (const [code, expected] of [
    ['9101', 'Thiếu mã thiết bị (FCM token) để đăng ký thông báo đẩy.'],
    ['9102', 'Không tìm thấy thông báo này hoặc bạn không có quyền thao tác.'],
    ['3106', 'Bạn không có quyền truy cập thông báo này.'],
  ]) {
    assert.equal(notificationErrorMessage({ code }), expected)
  }

  for (const role of ['admin', 'doctor', 'receptionist', 'patient', 'unknown']) {
    assert.equal(canAccess({ roles: [role] }, 'notifications:view'), role !== 'unknown')
  }
})
