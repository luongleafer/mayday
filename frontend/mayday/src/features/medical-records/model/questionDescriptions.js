/**
 * Lookup table mapping hard-fixed backend medical record question IDs
 * to human-readable descriptions shown on medical record answer screens.
 *
 * Fill entries as:
 *   '<question_id>': '<description>',
 */
export const QUESTION_DESCRIPTIONS = {
  // 1. Hành chính
  '1.hanh-chinh_chanDoanTuyenTruoc': 'Chẩn đoán tuyến trước',
  '1.hanh-chinh_ketQuaDieuTriBaoHiem': 'Kết quả điều trị bảo hiểm',
  '1.hanh-chinh_tienSuGiaDinh': 'Tiền sử gia đình (Co/Khong)',
  '1.hanh-chinh_chanDoanBanDauPhongKham': 'Chẩn đoán ban đầu phòng khám',
  '1.hanh-chinh_daDieuTriTruocKham': 'Đã điều trị trước khám (true/false)',
  '1.hanh-chinh_tienSuGiaDinhGhiRo': 'Tiền sử gia đình ghi rõ',
  '1.hanh-chinh_ngayBatDauDieuTriNgoaiTru': 'Ngày bắt đầu điều trị ngoại trú',
  '1.hanh-chinh_ngayKetThucDieuTriNgoaiTru': 'Ngày kết thúc điều trị ngoại trú',
  '1.hanh-chinh_thoiGianKhoiPhatTuan': 'Thời gian khởi phát (tuần)',
  '1.hanh-chinh_thoiDiemKhamLanDau': 'Thời điểm khám lần đầu',

  // 2.0. Bệnh án cấp
  '2.0.benh-an-cap_tienSuBenhTieuHoaManTinhGhiRo': 'Tiền sử bệnh tiêu hóa mạn tính ghi rõ',
  '2.0.benh-an-cap_cdMayDayCapNang': 'CĐ mày đay cấp nặng',
  '2.0.benh-an-cap_tuoiLanDauBiBenh': 'Tuổi lần đầu bị bệnh',
  '2.0.benh-an-cap_nhapVien': 'Nhập viện',
  '2.0.benh-an-cap_tienSuBenhNenTieuHoa': 'Tiền sử bệnh nền tiêu hóa',
  '2.0.benh-an-cap_tienSuBenhNenDa': 'Tiền sử bệnh nền da',
  '2.0.benh-an-cap_tienSuBenhNenHoHap': 'Tiền sử bệnh nền hô hấp',
  '2.0.benh-an-cap_soLanMayDayCapTruoc': 'Số lần mày đay cấp trước',
  '2.0.benh-an-cap_tienSuBenhTimMachGhiRo': 'Tiền sử bệnh tim mạch ghi rõ',
  '2.0.benh-an-cap_cdPhanVe': 'CĐ phản vệ',
  '2.0.benh-an-cap_cdSocPhanVe': 'CĐ sốc phản vệ',
  '2.0.benh-an-cap_loaiTienSu': 'Loại tiền sử',
  '2.0.benh-an-cap_cdMayDayCapThongThuong': 'CĐ mày đay cấp thông thường',
  '2.0.benh-an-cap_daDieuTriBenhDotNay': 'Đã điều trị bệnh đợt này',
  '2.0.benh-an-cap_tenYeuToNghiNgo': 'Tên yếu tố nghi ngờ',
  '2.0.benh-an-cap_nhomYeuToNghiNgo': 'Nhóm yếu tố nghi ngờ',
  '2.0.benh-an-cap_tienSuPhanVeGhiRo': 'Tiền sử phản vệ ghi rõ',
  '2.0.benh-an-cap_thoiGianKeoDaiTb': 'Thời gian kéo dài TB',
  '2.0.benh-an-cap_tienSuDiUngGhiRo': 'Tiền sử dị ứng ghi rõ',
  '2.0.benh-an-cap_coNghiNgoDotNay': 'Có nghi ngờ đợt này',
  '2.0.benh-an-cap_daTungPhanUngTruocDay': 'Đã từng phản ứng trước đây',
  '2.0.benh-an-cap_benhPhu': 'Bệnh phụ',
  '2.0.benh-an-cap_dotGanNhatCach': 'Đợt gần nhất cách',
  '2.0.benh-an-cap_tienSuBenhNenTuanHoan': 'Tiền sử bệnh nền tuần hoàn',
  '2.0.benh-an-cap_thoiGianTiepXucDenKhoiPhat': 'Thời gian tiếp xúc đến khởi phát',

  // 2.0. Bệnh án mạn
  '2.0.benh-an-man_mayDayCamUngKhac': 'Mày đay cảm ứng khác (true/false)',
  '2.0.benh-an-man_mayDayCamUngKhacGhiRo': 'Mày đay cảm ứng khác ghi rõ',
  '2.0.benh-an-man_mayDayCholinergic': 'Mày đay cholinergic',
  '2.0.benh-an-man_mayDayDoNuoc': 'Mày đay do nước',
  '2.0.benh-an-man_chungDaVeNoi': 'Chứng da vẽ nổi',
  '2.0.benh-an-man_bieuHienQuaTrinhBenh': 'Biểu hiện quá trình bệnh',
  '2.0.benh-an-man_phanNhomCsu': 'Phân nhóm CSU',
  '2.0.benh-an-man_chanDoanChinh': 'Chẩn đoán chính',
  '2.0.benh-an-man_mayDayAdrenergic': 'Mày đay adrenergic',
  '2.0.benh-an-man_mayDayDoAnhSang': 'Mày đay do ánh sáng',
  '2.0.benh-an-man_mayDayDoLanh': 'Mày đay do lạnh',
  '2.0.benh-an-man_khoangCachXuatHien': 'Khoảng cách xuất hiện',
  '2.0.benh-an-man_uuTheKichThich': 'Ưu thế kích thích',
  '2.0.benh-an-man_phuMoi': 'Phù môi',
  '2.0.benh-an-man_phuLuoi': 'Phù lưỡi',
  '2.0.benh-an-man_phuMach1TuanGanDay': 'Phù mạch 1 tuần gần đây',
  '2.0.benh-an-man_phuMiMat': 'Phù mi mắt',
  '2.0.benh-an-man_uuTheNgauNhien': 'Ưu thế ngẫu nhiên',
  '2.0.benh-an-man_chanDoanTaiKham': 'Chẩn đoán tái khám',
  '2.0.benh-an-man_trongDotCoPhuMach': 'Trong đợt có phù mạch',
  '2.0.benh-an-man_viTriSanPhu': 'Vị trí sẩn phù',
  '2.0.benh-an-man_diemAas7': 'Điểm AAS7',
  '2.0.benh-an-man_phuVungMatKhac': 'Phù vùng mặt khác',
  '2.0.benh-an-man_phuViTriKhac': 'Phù vị trí khác',
  '2.0.benh-an-man_thuTuXuatHienSoVoiSanPhu': 'Thứ tự xuất hiện so với sẩn phù',
  '2.0.benh-an-man_benPhuMach': 'Bên phù mạch',
  '2.0.benh-an-man_yeuToLamNangSaPhu': 'Yếu tố làm nặng sẩn phù',
  '2.0.benh-an-man_soLanPhuMachNangPhaiNhapVien': 'Số lần phù mạch nặng phải nhập viện',
  '2.0.benh-an-man_thoiGianTonTaiPhuMachCoDungThuoc': 'Thời gian tồn tại phù mạch có dùng thuốc',
  '2.0.benh-an-man_phuBanChan': 'Phù bàn chân',
  '2.0.benh-an-man_hoanCanhXuatHienSanPhu': 'Hoàn cảnh xuất hiện sẩn phù',
  '2.0.benh-an-man_thoiGianNgauNhienTuan': 'Thời gian ngẫu nhiên (tuần)',
  '2.0.benh-an-man_phuThanhQuan': 'Phù thanh quản',
  '2.0.benh-an-man_phuViTriKhacGhiRo': 'Phù vị trí khác ghi rõ',
  '2.0.benh-an-man_phuSinhDuc': 'Phù sinh dục',
  '2.0.benh-an-man_hoanCanhXuatHienPhuMach': 'Hoàn cảnh xuất hiện phù mạch',
  '2.0.benh-an-man_thoiGianKichThichTuan': 'Thời gian kích thích (tuần)',
  '2.0.benh-an-man_uuTheTuongDuong': 'Ưu thế tương đương',
  '2.0.benh-an-man_hienTaiCoPhuMach': 'Hiện tại có phù mạch',
  '2.0.benh-an-man_thoiGianTonTaiPhuMachKhongDungThuoc': 'Thời gian tồn tại phù mạch không dùng thuốc',
  '2.0.benh-an-man_phuBanTay': 'Phù bàn tay',
  '2.0.benh-an-man_uuTheKhongRo': 'Ưu thế không rõ',
  '2.0.benh-an-man_hienTaiCoSanPhu': 'Hiện tại có sẩn phù',
  '2.0.benh-an-man_soLanPhuMachDotNay': 'Số lần phù mạch đợt này',

  // 2.1. Dấu hiệu sinh tồn
  '2.1.dau-hieu-sinh-ton': 'Dấu hiệu sinh tồn',

  // 2.2. Triệu chứng lâm sàng
  '2.2.trieu-chung-lam-sang_trieuChungHoHap': 'Triệu chứng hô hấp',
  '2.2.trieu-chung-lam-sang_coAnhSanPhu': 'Có ảnh sẩn phù',
  '2.2.trieu-chung-lam-sang_soVoiThuongNgayHoHap': 'So với thường ngày - Hô hấp',
  '2.2.trieu-chung-lam-sang_soLanNon': 'Số lần nôn',
  '2.2.trieu-chung-lam-sang_trieuChungDa': 'Triệu chứng da',
  '2.2.trieu-chung-lam-sang_trieuChungTuanHoan': 'Triệu chứng tuần hoàn',
  '2.2.trieu-chung-lam-sang_soVoiThuongNgayTuanHoan': 'So với thường ngày - Tuần hoàn',
  '2.2.trieu-chung-lam-sang_soVoiThuongNgayTieuHoa': 'So với thường ngày - Tiêu hóa',
  '2.2.trieu-chung-lam-sang_coSanPhu': 'Có sẩn phù',

  // 2.2.1. Tổn thương cấp tính
  '2.2.1.ton-thuong-cap-tinh': 'Tổn thương cấp tính',

  // 2.2.2. Tổn thương sẩn phù
  '2.2.2.ton-thuong-san-phu': 'Tổn thương sẩn phù',

  // 3.1. Bệnh sử
  '3.1.benh-su_daTungNhapVien': 'Đã từng nhập viện',
  '3.1.benh-su_tungCoDotTuongTu': 'Từng có đợt tương tự',
  '3.1.benh-su_soLanNhapVien': 'Số lần nhập viện',
  '3.1.benh-su_tuoiKhoiPhat': 'Tuổi khởi phát',
  '3.1.benh-su_bieuHienDotTruoc': 'Biểu hiện đợt trước',
  '3.1.benh-su_soDotTruoc': 'Số đợt trước',
  '3.1.benh-su_thoiGianTuDotGanNhat': 'Thời gian từ đợt gần nhất',
  '3.1.benh-su_dienBienCacDotTruoc': 'Diễn biến các đợt trước',
  '3.1.benh-su_kieuDienBien': 'Kiểu diễn biến',

  // 3.2. Nhiễm trùng
  '3.2.nhiem-trung_hoHapHo': 'Nhiễm trùng hô hấp - Ho',
  '3.2.nhiem-trung_hoHapHatHoi': 'Nhiễm trùng hô hấp - Hắt hơi',
  '3.2.nhiem-trung_hoHapSoMui': 'Nhiễm trùng hô hấp - Sổ mũi',
  '3.2.nhiem-trung_hoHapDauHong': 'Nhiễm trùng hô hấp - Đau họng',
  '3.2.nhiem-trung_hoHapThoiGian': 'Nhiễm trùng hô hấp - Thời gian',
  '3.2.nhiem-trung_hoHapKhoangCach': 'Nhiễm trùng hô hấp - Khoảng cách',
  '3.2.nhiem-trung_daMun': 'Nhiễm trùng da - Mụn',
  '3.2.nhiem-trung_daNhot': 'Nhiễm trùng da - Nhọt',
  '3.2.nhiem-trung_daThoiGian': 'Nhiễm trùng da - Thời gian',
  '3.2.nhiem-trung_daKhoangCach': 'Nhiễm trùng da - Khoảng cách',
  '3.2.nhiem-trung_tietNieuTieuBuot': 'Nhiễm trùng tiết niệu - Tiểu buốt',
  '3.2.nhiem-trung_tietNieuTieuRat': 'Nhiễm trùng tiết niệu - Tiểu rắt',
  '3.2.nhiem-trung_tietNieuThoiGian': 'Nhiễm trùng tiết niệu - Thời gian',
  '3.2.nhiem-trung_tietNieuKhoangCach': 'Nhiễm trùng tiết niệu - Khoảng cách',
  '3.2.nhiem-trung_khacGhiRo': 'Nhiễm trùng khác - Ghi rõ',
  '3.2.nhiem-trung_khacThoiGian': 'Nhiễm trùng khác - Thời gian',
  '3.2.nhiem-trung_khacKhoangCach': 'Nhiễm trùng khác - Khoảng cách',
}

/**
 * Lookup table mapping question section prefixes to Vietnamese section titles
 * used when grouping answers by their version-number-like prefix.
 */
export const QUESTION_SECTION_TITLES = {
  '1.hanh-chinh': 'Hành chính',
  '2.0.benh-an-cap': 'Bệnh án cấp',
  '2.0.benh-an-man': 'Bệnh án mạn',
  '2.1.dau-hieu-sinh-ton': 'Dấu hiệu sinh tồn',
  '2.2.trieu-chung-lam-sang': 'Triệu chứng lâm sàng',
  '2.2.1.ton-thuong-cap-tinh': 'Tổn thương cấp tính',
  '2.2.2.ton-thuong-san-phu': 'Tổn thương sẩn phù',
  '3.1.benh-su': 'Bệnh sử',
  '3.2.nhiem-trung': 'Nhiễm trùng',
}

/**
 * Look up a question description by question ID.
 * Returns the trimmed description string if found, otherwise null.
 */
export function getQuestionDescription(questionId, lookupTable = QUESTION_DESCRIPTIONS) {
  const key = String(questionId ?? '').trim()
  if (!key || !lookupTable || typeof lookupTable !== 'object') return null
  if (!Object.prototype.hasOwnProperty.call(lookupTable, key)) return null
  const value = lookupTable[key]
  if (typeof value !== 'string') return null
  const trimmed = value.trim()
  return trimmed || null
}
