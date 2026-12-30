-- DROP FUNCTION public.fn_trg_chu_mau_benh_an();

CREATE OR REPLACE FUNCTION public.fn_trg_chu_mau_benh_an()
 RETURNS trigger
 LANGUAGE plpgsql
AS $function$
DECLARE
    bs bigint;
BEGIN
    IF TG_OP='UPDATE' AND (OLD.loai_mau='BENH_AN' OR NEW.loai_mau='BENH_AN')
       AND ROW(OLD.loai_mau,OLD.ma_nguoi_tao,OLD.ma_code,OLD.phien_ban,OLD.ma_mau)
       IS DISTINCT FROM ROW(NEW.loai_mau,NEW.ma_nguoi_tao,NEW.ma_code,NEW.phien_ban,NEW.ma_mau) THEN
        RAISE EXCEPTION 'Không đổi loại, chủ, mã hoặc phiên bản mẫu bệnh án';
    END IF;
    IF TG_OP='DELETE' THEN
        IF OLD.loai_mau='BENH_AN' AND OLD.ma_nguoi_tao IS DISTINCT FROM public.fn_bac_si_hien_tai() THEN
            RAISE EXCEPTION 'Chỉ tác giả được xóa mẫu' USING ERRCODE='42501';
        END IF;
        RETURN OLD;
    END IF;
    -- fn_phat_hanh_mau của 14_12 thay phiên bản theo ma_code toàn cục.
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
    END IF;
    RETURN NEW;
END $function$
;


-- DROP FUNCTION public.fn_trg_maubieu();

CREATE OR REPLACE FUNCTION public.fn_trg_maubieu()
 RETURNS trigger
 LANGUAGE plpgsql
AS $function$
BEGIN
    IF TG_OP = 'DELETE' THEN
        IF OLD.trang_thai <> 'NHAP' THEN
            RAISE EXCEPTION 'Mẫu % đã phát hành, không xóa được; hãy chuyển sang NGUNG_DUNG', OLD.ma_mau;
        END IF;
        RETURN OLD;
    END IF;

    IF OLD.trang_thai = 'NHAP' THEN
        IF NEW.trang_thai = 'DANG_DUNG' THEN
            IF NOT EXISTS (SELECT 1 FROM public.cauhoi WHERE ma_mau = NEW.ma_mau) THEN
                RAISE EXCEPTION 'Mẫu % chưa có câu hỏi, không phát hành được', NEW.ma_mau;
            END IF;
            NEW.thoi_diem_phat_hanh := clock_timestamp();
        END IF;
        RETURN NEW;
    END IF;

    IF ROW(NEW.ma_code, NEW.phien_ban, NEW.loai_mau, NEW.ten_mau, NEW.mo_ta,
           NEW.ma_nguoi_tao, NEW.thoi_diem_phat_hanh)
       IS DISTINCT FROM
       ROW(OLD.ma_code, OLD.phien_ban, OLD.loai_mau, OLD.ten_mau, OLD.mo_ta,
           OLD.ma_nguoi_tao, OLD.thoi_diem_phat_hanh) THEN
        RAISE EXCEPTION 'Mẫu % đã phát hành, chỉ được đổi trạng thái', OLD.ma_mau;
    END IF;
    RETURN NEW;
END;
$function$
;
