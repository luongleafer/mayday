-- Cho phép mẫu dùng chung hệ thống (PHAN_LOAI, TU_KHAI_TRUOC_KHAM, ...) có pham_vi_chia_se (mặc định CONG_KHAI)
-- và cho phép quản trị viên chuyển sang RIENG_TU khi cần.
BEGIN;
SET LOCAL search_path = public;
SET LOCAL lock_timeout = '5s';

ALTER TABLE public.maubieu
    DROP CONSTRAINT IF EXISTS ck_mau_ba_chu;

UPDATE public.maubieu
SET pham_vi_chia_se = 'CONG_KHAI'
WHERE loai_mau <> 'BENH_AN'
  AND pham_vi_chia_se IS NULL;

ALTER TABLE public.maubieu
    ADD CONSTRAINT ck_mau_ba_chu CHECK (
        pham_vi_chia_se IS NOT NULL
        AND pham_vi_chia_se IN ('RIENG_TU', 'CONG_KHAI')
        AND (loai_mau <> 'BENH_AN' OR ma_nguoi_tao IS NOT NULL)
    );

CREATE OR REPLACE FUNCTION public.fn_trg_chu_mau_benh_an()
 RETURNS trigger
 LANGUAGE plpgsql
AS $function$
DECLARE
    bs bigint;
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
        IF OLD.loai_mau='BENH_AN' AND OLD.ma_nguoi_tao IS DISTINCT FROM public.fn_bac_si_hien_tai() THEN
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
        bs := public.fn_bac_si_hien_tai();
        IF bs IS NULL OR bs IS DISTINCT FROM NEW.ma_nguoi_tao THEN
            RAISE EXCEPTION 'Cần bác sĩ là tác giả mẫu' USING ERRCODE='42501';
        END IF;
        NEW.pham_vi_chia_se := coalesce(NEW.pham_vi_chia_se,'RIENG_TU');
    ELSE
        NEW.pham_vi_chia_se := coalesce(NEW.pham_vi_chia_se,'CONG_KHAI');
    END IF;
    RETURN NEW;
END $function$;

COMMIT;
