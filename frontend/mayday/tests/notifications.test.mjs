import test from 'node:test'
import assert from 'node:assert/strict'
import { canAccess } from '../src/app/permissions.js'
import { notificationErrorMessage, notificationsApi } from '../src/features/notifications/api/notifications.js'
import {
  buildDeviceFcmToken,
  getNotificationTypeMeta,
  isNotificationRead,
  parseNotificationsRoute,
} from '../src/features/notifications/model/notifications.js'

// Client contract checks against Slide 10 (Push Notifications) endpoints & DTOs; no live API writes.
test('token01, notif01, notif02, and notif04 hit exact endpoints and handle 1000/1001', async () => {
  const original = globalThis.fetch
  const captured = []
  globalThis.fetch = async (url, options = {}) => {
    captured.push({ url, options })
    if (url.endsWith('/v1/notifications/') && options.method === 'POST') {
      return Response.json({ code: '1001', data: { id: '1', fcm_token: 'fcm-web-1', device_type: 'web' } }, { status: 201 })
    }
    if (url.endsWith('/read') && options.method === 'PUT') {
      return Response.json({ code: '1000', data: { id: '9', is_read: '1' } })
    }
    if (url.endsWith('/v1/notifications/9') && options.method === 'DELETE') {
      return Response.json({ code: '1000', data: {} })
    }
    return Response.json({ code: '1000', data: [{ id: '9', title: 'Có kết quả xét nghiệm', is_read: '0', type: 'lab_result' }] })
  }
  try {
    const token = await notificationsApi.registerDeviceToken({ fcmToken: 'fcm-web-1', deviceType: 'web' }, { accessToken: 'tok-1' })
    const list = await notificationsApi.list({ page: 1, limit: 20 }, { accessToken: 'tok-1' })
    const read = await notificationsApi.markAsRead('9', { accessToken: 'tok-1' })
    await notificationsApi.remove('9', { accessToken: 'tok-1' })

    assert.equal(token.fcm_token, 'fcm-web-1')
    assert.equal(list.length, 1)
    assert.equal(read.is_read, '1')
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
  assert.equal(isNotificationRead({ is_read: '1' }), true)
  assert.equal(isNotificationRead({ is_read: '0' }), false)
  assert.equal(getNotificationTypeMeta('lab_result').icon, 'lab')
  assert.equal(getNotificationTypeMeta('appointment').icon, 'calendar')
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
