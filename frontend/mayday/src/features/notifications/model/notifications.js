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
      dataObj.ma_dot_ton_thuong ??
      dataObj.ma_chu_ky ??
      dataObj.ma_mau ??
      dataObj.ma_chi_nhanh ??
      dataObj.ma_khoa_phong ??
      dataObj.ma_phong_kham ??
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
  if (key === 'KET_QUA_CAN_LAM_SANG' || key === 'XET_NGHIEM') {
    return {
      label: key === 'XET_NGHIEM' ? 'Yêu cầu xét nghiệm' : 'Kết quả cận lâm sàng',
      icon: 'lab',
    }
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
  if (key === 'HO_SO_BENH_AN') {
    return { label: 'Hồ sơ bệnh án & phiếu khám', icon: 'calendar' }
  }
  if (key === 'PHIEN_KHAM') {
    return { label: 'Phiên khám', icon: 'calendar' }
  }
  if (key === 'TON_THUONG_DA') {
    return { label: 'Tổn thương da & kho ảnh', icon: 'lab' }
  }
  if (key === 'CANH_BAO_KHAN_CAP') {
    return { label: 'Cảnh báo khẩn cấp', icon: 'bell' }
  }
  if (key === 'BAO_MAT') {
    return { label: 'Tài khoản & bảo mật', icon: 'bell' }
  }
  if (key === 'MAU_PHIEU_KHAM') {
    return { label: 'Mẫu phiếu khám', icon: 'calendar' }
  }
  if (key === 'CO_SO_VAT_CHAT') {
    return { label: 'Cơ sở vật chất', icon: 'bell' }
  }
  return { label: 'Thông báo hệ thống', icon: 'bell' }
}

function hasRefValue(value) {
  return value !== null && value !== undefined && String(value).trim() !== ''
}

function firstNonEmpty(...values) {
  for (const val of values) {
    if (hasRefValue(val)) return String(val).trim()
  }
  return ''
}

export function getNotificationReferenceLabel(item) {
  const data = item?.du_lieu ?? item?.data
  if (!data || typeof data !== 'object') return ''

  const recordType = firstNonEmpty(data.loai_benh_an_ten, data.loai_benh_an)
  const patientName = firstNonEmpty(data.ten_benh_nhan)
  const episodeName = firstNonEmpty(data.ten_dot_ton_thuong)
  const medicineSummary = firstNonEmpty(data.ten_thuoc, data.danh_sach_thuoc)
  const labSummary = firstNonEmpty(data.ten_xet_nghiem, data.danh_sach_xet_nghiem)
  const cyclePeriod = firstNonEmpty(data.chu_ky_thoi_gian)
  const templateName = firstNonEmpty(data.ten_mau)
  const branchName = firstNonEmpty(data.ten_chi_nhanh)
  const deptName = firstNonEmpty(data.ten_khoa_phong)
  const roomName = firstNonEmpty(data.ten_phong_kham)
  const visitDate = firstNonEmpty(data.ngay_kham, data.ngay_hen_tai_kham)
  const accountName = firstNonEmpty(data.ten_nguoi_dung)

  if (hasRefValue(data.ma_don_thuoc)) {
    if (medicineSummary) return `Đơn thuốc: ${medicineSummary}`
    if (patientName) return `Đơn thuốc của bệnh nhân: ${patientName}`
    return `Mã đơn thuốc liên quan: #${data.ma_don_thuoc}`
  }
  if (hasRefValue(data.ma_phieu_xet_nghiem)) {
    if (labSummary) return `Phiếu xét nghiệm: ${labSummary}`
    if (patientName) return `Phiếu xét nghiệm của bệnh nhân: ${patientName}`
    return `Mã phiếu xét nghiệm liên quan: #${data.ma_phieu_xet_nghiem}`
  }
  if (hasRefValue(data.ma_dot_ton_thuong)) {
    if (episodeName) return `Đợt tổn thương: ${episodeName}`
    if (patientName) return `Đợt tổn thương của bệnh nhân: ${patientName}`
    return `Mã đợt tổn thương liên quan: #${data.ma_dot_ton_thuong}`
  }
  if (hasRefValue(data.ma_chu_ky)) {
    if (cyclePeriod) return `Chu kỳ UAS7: ${cyclePeriod}`
    if (patientName) return `Chu kỳ UAS7 của bệnh nhân: ${patientName}`
    return `Mã chu kỳ UAS7 liên quan: #${data.ma_chu_ky}`
  }
  if (hasRefValue(data.ma_phien_kham)) {
    if (visitDate && roomName) return `Phiên khám ngày ${visitDate} tại ${roomName}`
    if (visitDate) return `Phiên khám ngày ${visitDate}`
    if (patientName) return `Phiên khám của bệnh nhân: ${patientName}`
    return `Mã phiên khám liên quan: #${data.ma_phien_kham}`
  }
  if (hasRefValue(data.ma_ho_so)) {
    if (patientName && recordType) return `Hồ sơ ${recordType} — ${patientName}`
    if (patientName) return `Hồ sơ bệnh nhân: ${patientName}`
    if (recordType) return `Hồ sơ ${recordType}`
    return `Mã hồ sơ liên quan: #${data.ma_ho_so}`
  }
  if (hasRefValue(data.ma_mau)) {
    if (templateName) return `Mẫu phiếu: ${templateName}`
    return `Mã mẫu phiếu liên quan: #${data.ma_mau}`
  }
  if (hasRefValue(data.ma_phong_kham)) {
    if (roomName) return `Phòng khám: ${roomName}`
    return `Mã phòng khám liên quan: #${data.ma_phong_kham}`
  }
  if (hasRefValue(data.ma_khoa_phong)) {
    if (deptName) return `Khoa phòng: ${deptName}`
    return `Mã khoa phòng liên quan: #${data.ma_khoa_phong}`
  }
  if (hasRefValue(data.ma_chi_nhanh)) {
    if (branchName) return `Chi nhánh: ${branchName}`
    return `Mã chi nhánh liên quan: #${data.ma_chi_nhanh}`
  }
  if (accountName) return `Tài khoản: ${accountName}`
  return ''
}

export function getNotificationTargetUrl(item) {
  const data = item?.du_lieu ?? item?.data
  const url = data && typeof data === 'object' ? String(data.url ?? '').trim() : ''
  if (!url.startsWith('/') || url === '/notifications') return ''
  return url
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
