export function parseNotificationsRoute(pathname) {
  const clean = (pathname || '').replace(/\/+$/, '') || '/'
  if (clean === '/notifications') return { view: 'notifications' }
  return null
}

export function isNotificationRead(item) {
  const raw = item?.is_read
  return raw === '1' || raw === 1 || raw === true || raw === 'true'
}

export function getNotificationTypeMeta(type) {
  const key = String(type ?? '').trim().toLowerCase()
  if (key === 'lab_result' || key === 'prescription') {
    return { label: 'Cận lâm sàng & đơn thuốc', icon: 'lab' }
  }
  if (key === 'appointment' || key === 'follow_up') {
    return { label: 'Lịch tái khám', icon: 'calendar' }
  }
  return { label: 'Hệ thống', icon: 'bell' }
}

export function detectBrowserDeviceType() {
  if (typeof navigator === 'undefined') return 'web'
  const ua = navigator.userAgent || ''
  if (/android/i.test(ua)) return 'android'
  if (/iphone|ipad|ipod/i.test(ua)) return 'ios'
  return 'web'
}

export function buildDeviceFcmToken(existingToken = '') {
  const cleaned = String(existingToken ?? '').trim()
  if (cleaned) return cleaned
  const randomPart =
    typeof crypto !== 'undefined' && typeof crypto.randomUUID === 'function'
      ? crypto.randomUUID()
      : `${Date.now()}-${Math.random().toString(36).slice(2, 10)}`
  return `web-fcm-${randomPart}`
}
