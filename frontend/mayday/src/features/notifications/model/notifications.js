export function parseNotificationsRoute(pathname) {
  const clean = (pathname || '').replace(/\/+$/, '') || '/'
  if (clean === '/notifications') return { view: 'notifications' }
  return null
}

export function normalizeNotificationItem(raw) {
  if (!raw || typeof raw !== 'object') return null

  const id = raw.ma_thong_bao ?? raw.id
  const readAt = raw.thoi_diem_doc ?? raw.read_at ?? null

  let dataObj = {}
  const rawData = raw.du_lieu ?? raw.data
  if (rawData && typeof rawData === 'object' && !Array.isArray(rawData)) {
    dataObj = rawData
  } else if (typeof rawData === 'string' && rawData.trim()) {
    try {
      const parsed = JSON.parse(rawData)
      if (parsed && typeof parsed === 'object' && !Array.isArray(parsed)) {
        dataObj = parsed
      }
    } catch {
      dataObj = {}
    }
  }

  const title = raw.tieu_de ?? raw.title ?? ''
  const body = raw.noi_dung ?? raw.body ?? ''
  const type = raw.ma_loai_thong_bao ?? raw.type ?? 'HE_THONG'
  const createdAt = raw.thoi_diem_tao ?? raw.created_at ?? null
  const isRead =
    readAt !== null && readAt !== undefined && String(readAt).trim() !== ''
      ? true
      : Boolean(raw.is_read === true || raw.is_read === 1 || raw.is_read === '1')

  return {
    ...raw,
    ma_thong_bao: id,
    tieu_de: title,
    noi_dung: body,
    ma_loai_thong_bao: type,
    thoi_diem_tao: createdAt,
    thoi_diem_doc: readAt,
    du_lieu: dataObj,
    id,
    title,
    body,
    type,
    created_at: createdAt,
    read_at: readAt,
    is_read: isRead,
    data: dataObj,
    reference_id: raw.reference_id ?? dataObj.reference_id ?? dataObj.ma_ho_so ?? dataObj.ma_phien_kham ?? null,
  }
}

export function isNotificationRead(item) {
  if (item?.thoi_diem_doc || item?.read_at) return true
  const raw = item?.is_read
  return raw === '1' || raw === 1 || raw === true || raw === 'true'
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
  const data = item?.du_lieu ?? item?.data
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

