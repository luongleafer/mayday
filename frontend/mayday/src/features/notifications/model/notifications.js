export function parseNotificationsRoute(pathname) {
  const clean = (pathname || '').replace(/\/+$/, '') || '/'
  if (clean === '/notifications') return { view: 'notifications' }
  return null
}

export function normalizeNotificationItem(raw) {
  if (!raw || typeof raw !== 'object') return null

  const id = raw.ma_thong_bao ?? raw.id
  const readAt = raw.thoi_diem_doc ?? raw.read_at ?? null
  const title = raw.tieu_de ?? raw.title ?? ''
  const body = raw.noi_dung ?? raw.body ?? ''
  const type = raw.ma_loai_thong_bao ?? raw.type ?? 'HE_THONG'
  const createdAt = raw.thoi_diem_tao ?? raw.created_at ?? null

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

  const hasReadAt = readAt !== null && readAt !== undefined && String(readAt).trim() !== ''
  const isRead = hasReadAt
    ? true
    : raw.is_read === true || raw.is_read === 1 || raw.is_read === '1' || raw.is_read === 'true'

  return {
    ...raw,
    id,
    ma_thong_bao: raw.ma_thong_bao ?? id,
    tieu_de: title,
    noi_dung: body,
    ma_loai_thong_bao: type,
    thoi_diem_tao: createdAt,
    thoi_diem_doc: readAt,
    du_lieu: dataObj,
    title,
    body,
    type,
    created_at: createdAt,
    read_at: readAt,
    is_read: isRead,
    data: dataObj,
    reference_id:
      raw.reference_id ??
      dataObj.reference_id ??
      dataObj.ma_ho_so ??
      dataObj.ma_phien_kham ??
      dataObj.ma_don_thuoc ??
      dataObj.ma_phieu_xet_nghiem ??
      null,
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

function hasRefValue(value) {
  return value !== null && value !== undefined && String(value).trim() !== ''
}

export function getNotificationReferenceLabel(item) {
  const data = item?.du_lieu ?? item?.data
  if (!data || typeof data !== 'object') return ''
  if (hasRefValue(data.ma_ho_so)) return `Mã hồ sơ liên quan: #${data.ma_ho_so}`
  if (hasRefValue(data.ma_phien_kham)) return `Mã phiên khám liên quan: #${data.ma_phien_kham}`
  if (hasRefValue(data.ma_don_thuoc)) return `Mã đơn thuốc liên quan: #${data.ma_don_thuoc}`
  if (hasRefValue(data.ma_phieu_xet_nghiem)) return `Mã phiếu xét nghiệm liên quan: #${data.ma_phieu_xet_nghiem}`
  return ''
}

export function getFcmStorageKey(session) {
  const user = session?.user
  const identity =
    user?.ma_tai_khoan ??
    user?.ma_nguoi ??
    user?.user_id ??
    session?.userId ??
    user?.id ??
    user?.phone ??
    user?.so_dien_thoai ??
    user?.username ??
    user?.ten_dang_nhap
  return identity ? `mayday_web_fcm_token:${identity}` : 'mayday_web_fcm_token'
}

export function detectBrowserDeviceType() {
  return 'web'
}
