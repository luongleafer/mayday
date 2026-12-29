export function parseNotificationsRoute(pathname) {
  const clean = (pathname || '').replace(/\/+$/, '') || '/'
  if (clean === '/notifications') return { view: 'notifications' }
  return null
}

export function isNotificationRead(item) {
  return Boolean(item?.thoi_diem_doc)
}

export function getNotificationTypeMeta(type) {
  const key = String(type ?? '').trim().toUpperCase()
  if (key === 'KET_QUA_CAN_LAM_SANG') {
    return { label: 'Kết quả cận lâm sàng', icon: 'lab' }
  }
  if (key === 'DON_THUOC') {
    return { label: 'Đơn thuốc', icon: 'lab' }
  }
  if (key === 'NHAC_TAI_KHAM') {
    return { label: 'Nhắc lịch tái khám', icon: 'calendar' }
  }
  if (key === 'NHAC_NHAT_KY') {
    return { label: 'Nhắc ghi nhật ký', icon: 'calendar' }
  }
  return { label: 'Thông báo hệ thống', icon: 'bell' }
}

export function getNotificationReferenceLabel(item) {
  const data = item?.du_lieu
  if (!data || typeof data !== 'object') return ''
  if (data.ma_ho_so != null) return `Mã hồ sơ liên quan: #${data.ma_ho_so}`
  if (data.ma_phien_kham != null) return `Mã phiên khám liên quan: #${data.ma_phien_kham}`
  if (data.ma_don_thuoc != null) return `Mã đơn thuốc liên quan: #${data.ma_don_thuoc}`
  if (data.ma_phieu_xet_nghiem != null) return `Mã phiếu xét nghiệm liên quan: #${data.ma_phieu_xet_nghiem}`
  return ''
}

export function getFcmStorageKey(session) {
  const user = session?.user
  const identity = user?.ma_tai_khoan ?? user?.ma_nguoi ?? user?.id ?? user?.so_dien_thoai ?? user?.username ?? user?.ten_dang_nhap
  return identity ? `mayday_web_fcm_token:${identity}` : 'mayday_web_fcm_token'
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
