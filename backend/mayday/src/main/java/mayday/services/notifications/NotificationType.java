package mayday.services.notifications;

import java.util.Map;

public final class NotificationType {

    public static final String HE_THONG = "HE_THONG";
    public static final String HO_SO_BENH_AN = "HO_SO_BENH_AN";
    public static final String PHIEN_KHAM = "PHIEN_KHAM";
    public static final String NHAC_TAI_KHAM = "NHAC_TAI_KHAM";
    public static final String TON_THUONG_DA = "TON_THUONG_DA";
    public static final String NHAC_NHAT_KY = "NHAC_NHAT_KY";
    public static final String CANH_BAO_KHAN_CAP = "CANH_BAO_KHAN_CAP";
    public static final String DON_THUOC = "DON_THUOC";
    public static final String XET_NGHIEM = "XET_NGHIEM";
    public static final String KET_QUA_CAN_LAM_SANG = "KET_QUA_CAN_LAM_SANG";
    public static final String BAO_MAT = "BAO_MAT";
    public static final String MAU_PHIEU_KHAM = "MAU_PHIEU_KHAM";
    public static final String CO_SO_VAT_CHAT = "CO_SO_VAT_CHAT";

    private static final Map<String, String[]> CATEGORIES = Map.ofEntries(
            Map.entry(HE_THONG, new String[]{"Thông báo hệ thống", "Thông báo chung từ hệ thống"}),
            Map.entry(HO_SO_BENH_AN, new String[]{"Hồ sơ bệnh án & phiếu khám", "Cập nhật hồ sơ bệnh án, tiếp nhận, phân loại và phiếu tự khai"}),
            Map.entry(PHIEN_KHAM, new String[]{"Phiên khám", "Thông tin phiên khám mới và cập nhật kết quả khám"}),
            Map.entry(NHAC_TAI_KHAM, new String[]{"Nhắc lịch tái khám", "Đặt lịch, nhắc trước, đến ngày hoặc quá hạn tái khám"}),
            Map.entry(TON_THUONG_DA, new String[]{"Tổn thương da & kho ảnh", "Cập nhật đợt, vị trí, ảnh tổn thương và ảnh phiếu khám"}),
            Map.entry(NHAC_NHAT_KY, new String[]{"Nhắc ghi nhật ký", "Theo dõi chu kỳ, điểm UAS7/AAS hằng ngày"}),
            Map.entry(CANH_BAO_KHAN_CAP, new String[]{"Cảnh báo khẩn cấp", "Sàng lọc báo động đỏ nguy cơ phản vệ và gọi cấp cứu"}),
            Map.entry(DON_THUOC, new String[]{"Đơn thuốc", "Đơn thuốc mới, cập nhật và chỉ dẫn ngừng thuốc"}),
            Map.entry(XET_NGHIEM, new String[]{"Yêu cầu xét nghiệm", "Chỉ định, trạng thái xử lý và nhắc quá hạn xét nghiệm"}),
            Map.entry(KET_QUA_CAN_LAM_SANG, new String[]{"Có kết quả cận lâm sàng", "Có kết quả xét nghiệm mới hoặc chỉ số cần lưu ý"}),
            Map.entry(BAO_MAT, new String[]{"Tài khoản & bảo mật", "Đăng nhập mới, OTP, đổi mật khẩu, phiên, vai trò, phân công và BHYT"}),
            Map.entry(MAU_PHIEU_KHAM, new String[]{"Mẫu phiếu khám", "Phát hành phiên bản mới hoặc ngừng sử dụng mẫu phiếu khám"}),
            Map.entry(CO_SO_VAT_CHAT, new String[]{"Cơ sở vật chất", "Thay đổi chi nhánh, khoa phòng hoặc phòng khám"})
    );

    private NotificationType() {
    }

    public static Map<String, String[]> allCategories() {
        return CATEGORIES;
    }
}
