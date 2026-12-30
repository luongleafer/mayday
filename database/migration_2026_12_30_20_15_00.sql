-- Cho phép cả Admin (quan tri vien) và Bác sĩ tạo/quản lý mẫu phiếu khám (BENH_AN).
-- Mẫu do Admin tạo mặc định ở chế độ CONG_KHAI; mẫu do Bác sĩ tạo mặc định ở chế độ RIENG_TU.
BEGIN;
SET LOCAL search_path = public;
SET LOCAL lock_timeout = '5s';

CREATE OR REPLACE FUNCTION public.fn_tac_gia_mau_hien_tai() RETURNS BIGINT
LANGUAGE sql STABLE AS $$
    SELECT t.ma_nguoi
    FROM public.taikhoan t
    JOIN public.vaitro v ON v.ma_vai_tro = t.ma_vai_tro
    WHERE t.trang_thai_hoat_dong
      AND v.ten_vai_tro IN ('doctor', 'admin')
      AND t.ma_nguoi = NULLIF(current_setting('mayday.ma_nguoi', true), '')::bigint
$$;

CREATE OR REPLACE FUNCTION public.fn_trg_chu_mau_benh_an()
 RETURNS trigger
 LANGUAGE plpgsql
AS $function$
DECLARE
    author_id bigint;
    is_admin boolean;
BEGIN
    IF TG_OP='UPDATE' AND (OLD.loai_mau='BENH_AN' OR NEW.loai_mau='BENH_AN') THEN
        IF ROW(OLD.loai_mau,OLD.ma_nguoi_tao,OLD.phien_ban,OLD.ma_mau)
           IS DISTINCT FROM ROW(NEW.loai_mau,NEW.ma_nguoi_tao,NEW.phien_ban,NEW.ma_mau) THEN
            RAISE EXCEPTION 'Không đổi loại, chủ hoặc phiên bản mẫu bệnh án';
        END IF;
        IF NEW.ma_code IS DISTINCT FROM OLD.ma_code AND (
            OLD.trang_thai <> 'NHAP'
            OR OLD.phien_ban <> 1
            OR EXISTS (
                SELECT 1 FROM public.maubieu m
                WHERE m.ma_code = OLD.ma_code AND m.ma_mau <> OLD.ma_mau
            )
        ) THEN
            RAISE EXCEPTION 'Chỉ được sửa mã định danh ở bản nháp phiên bản 1 chưa có phiên bản khác';
        END IF;
    END IF;
    IF TG_OP='DELETE' THEN
        IF OLD.loai_mau='BENH_AN' AND OLD.ma_nguoi_tao IS DISTINCT FROM public.fn_tac_gia_mau_hien_tai() THEN
            RAISE EXCEPTION 'Chỉ tác giả được xóa mẫu' USING ERRCODE='42501';
        END IF;
        RETURN OLD;
    END IF;
    IF TG_OP='INSERT' OR NEW.ma_code IS DISTINCT FROM OLD.ma_code OR NEW.loai_mau IS DISTINCT FROM OLD.loai_mau THEN
        PERFORM pg_advisory_xact_lock(hashtextextended(NEW.ma_code, 1512));
        IF EXISTS (SELECT FROM public.maubieu m WHERE m.ma_code=NEW.ma_code
            AND (m.loai_mau='BENH_AN' OR NEW.loai_mau='BENH_AN')
            AND (m.loai_mau<>NEW.loai_mau OR m.ma_nguoi_tao IS DISTINCT FROM NEW.ma_nguoi_tao)) THEN
            RAISE EXCEPTION 'Mã mẫu đã thuộc loại hoặc tác giả khác';
        END IF;
    END IF;
    IF NEW.loai_mau='BENH_AN' THEN
        author_id := public.fn_tac_gia_mau_hien_tai();
        IF author_id IS NULL OR author_id IS DISTINCT FROM NEW.ma_nguoi_tao THEN
            RAISE EXCEPTION 'Cần bác sĩ hoặc quản trị viên là tác giả mẫu' USING ERRCODE='42501';
        END IF;
        IF NEW.pham_vi_chia_se IS NULL THEN
            SELECT EXISTS (
                SELECT 1 FROM public.taikhoan t
                JOIN public.vaitro v ON v.ma_vai_tro = t.ma_vai_tro
                WHERE t.ma_nguoi = author_id AND v.ten_vai_tro = 'admin'
            ) INTO is_admin;
            NEW.pham_vi_chia_se := CASE WHEN is_admin THEN 'CONG_KHAI' ELSE 'RIENG_TU' END;
        END IF;
    ELSE
        NEW.pham_vi_chia_se := coalesce(NEW.pham_vi_chia_se,'CONG_KHAI');
    END IF;
    RETURN NEW;
END $function$;

CREATE OR REPLACE FUNCTION public.fn_kiem_tra_mau_con_nhap(p_ma_mau BIGINT)
RETURNS VOID LANGUAGE plpgsql AS $$
DECLARE m public.maubieu%ROWTYPE;
BEGIN
    SELECT * INTO m FROM public.maubieu WHERE ma_mau=p_ma_mau FOR SHARE;
    IF m.trang_thai <> 'NHAP' THEN
        RAISE EXCEPTION 'Mẫu % đã phát hành, không sửa nội dung được; hãy tạo phiên bản mới', p_ma_mau;
    END IF;
    IF m.loai_mau='BENH_AN' AND m.ma_nguoi_tao IS DISTINCT FROM public.fn_tac_gia_mau_hien_tai() THEN
        RAISE EXCEPTION 'Chỉ tác giả được sửa nội dung' USING ERRCODE='42501';
    END IF;
END $$;

COMMIT;
