-- Migration: mở rộng danh mục loại thông báo, chỉ mục chống trùng lặp thông báo định kỳ
-- và bảng theo dõi thiết bị đăng nhập mới (bảo mật 4.7.8).
BEGIN;

SET LOCAL search_path = public;
SET LOCAL lock_timeout = '5s';

INSERT INTO public.danhmucloaithongbao (ma_loai_thong_bao, ten_loai, mo_ta)
VALUES
    ('HE_THONG', 'Thông báo hệ thống', 'Thông báo chung từ hệ thống'),
    ('HO_SO_BENH_AN', 'Hồ sơ bệnh án & phiếu khám', 'Cập nhật hồ sơ bệnh án, tiếp nhận, phân loại và phiếu tự khai'),
    ('PHIEN_KHAM', 'Phiên khám', 'Thông tin phiên khám mới và cập nhật kết quả khám'),
    ('NHAC_TAI_KHAM', 'Nhắc lịch tái khám', 'Đặt lịch, nhắc trước, đến ngày hoặc quá hạn tái khám'),
    ('TON_THUONG_DA', 'Tổn thương da & kho ảnh', 'Cập nhật đợt, vị trí, ảnh tổn thương và ảnh phiếu khám'),
    ('NHAC_NHAT_KY', 'Nhắc ghi nhật ký', 'Theo dõi chu kỳ, điểm UAS7/AAS hằng ngày'),
    ('CANH_BAO_KHAN_CAP', 'Cảnh báo khẩn cấp', 'Sàng lọc báo động đỏ nguy cơ phản vệ và gọi cấp cứu'),
    ('DON_THUOC', 'Đơn thuốc', 'Đơn thuốc mới, cập nhật và chỉ dẫn ngừng thuốc'),
    ('XET_NGHIEM', 'Yêu cầu xét nghiệm', 'Chỉ định, trạng thái xử lý và nhắc quá hạn xét nghiệm'),
    ('KET_QUA_CAN_LAM_SANG', 'Có kết quả cận lâm sàng', 'Có kết quả xét nghiệm mới hoặc chỉ số cần lưu ý'),
    ('BAO_MAT', 'Tài khoản & bảo mật', 'Đăng nhập mới, OTP, đổi mật khẩu, phiên, vai trò, phân công và BHYT'),
    ('MAU_PHIEU_KHAM', 'Mẫu phiếu khám', 'Phát hành phiên bản mới hoặc ngừng sử dụng mẫu phiếu khám'),
    ('CO_SO_VAT_CHAT', 'Cơ sở vật chất', 'Thay đổi chi nhánh, khoa phòng hoặc phòng khám')
ON CONFLICT (ma_loai_thong_bao) DO UPDATE
SET ten_loai = EXCLUDED.ten_loai,
    mo_ta = EXCLUDED.mo_ta;

CREATE INDEX IF NOT EXISTS idx_thong_bao_dedup
    ON public.thongbao (ma_tai_khoan, (du_lieu ->> 'dedup_key'))
    WHERE du_lieu ? 'dedup_key';

CREATE TABLE IF NOT EXISTS public.lichsudangnhapthietbi (
    ma_lich_su         BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    ma_tai_khoan       BIGINT NOT NULL REFERENCES public.taikhoan (ma_tai_khoan) ON DELETE CASCADE,
    dau_van_tay        VARCHAR(128) NOT NULL,
    trinh_duyet        VARCHAR(300),
    dia_chi_ip         VARCHAR(100),
    thoi_diem_tao      TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    thoi_diem_cuoi     TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uq_lich_su_dang_nhap_thiet_bi UNIQUE (ma_tai_khoan, dau_van_tay)
);

CREATE INDEX IF NOT EXISTS idx_lich_su_dang_nhap_tai_khoan
    ON public.lichsudangnhapthietbi (ma_tai_khoan);

COMMIT;
