-- Align the main branch create-session contract with CAP/MAN visits that select a form.
-- Apply after migration_2026_12_28_visit_doctor_role_alias.sql.
BEGIN;
ALTER TABLE public.hosobenhan ADD COLUMN IF NOT EXISTS ma_nguoi_tao bigint REFERENCES public.nguoi(ma_nguoi);
ALTER TABLE public.phienkham DROP CONSTRAINT ck_phien_mau;
ALTER TABLE public.phienkham ADD CONSTRAINT ck_phien_mau
    CHECK (loai_benh_an <> 'TUY_CHINH' OR ma_mau IS NOT NULL);

CREATE OR REPLACE FUNCTION public.fn_validate_visit_template() RETURNS trigger
LANGUAGE plpgsql AS $$
DECLARE m public.maubieu%ROWTYPE; actor bigint;
BEGIN
    IF TG_OP='UPDATE' AND ROW(NEW.ma_mau,NEW.ma_bac_si) IS NOT DISTINCT FROM ROW(OLD.ma_mau,OLD.ma_bac_si) THEN
        RETURN NEW;
    END IF;
    IF NEW.ma_mau IS NULL OR NEW.loai_benh_an='TUY_CHINH' THEN RETURN NEW; END IF;
    actor := public.fn_bac_si_hien_tai();
    IF actor IS NULL OR actor IS DISTINCT FROM NEW.ma_bac_si THEN
        RAISE EXCEPTION 'Visit template requires the authenticated visit doctor' USING ERRCODE='42501';
    END IF;
    SELECT * INTO m FROM public.maubieu WHERE ma_mau=NEW.ma_mau FOR SHARE;
    IF NOT FOUND OR m.loai_mau<>'BENH_AN' OR m.trang_thai<>'DANG_DUNG'
        OR (m.pham_vi_chia_se='RIENG_TU' AND m.ma_nguoi_tao IS DISTINCT FROM actor) THEN
        RAISE EXCEPTION 'Visit template is not available to this doctor' USING ERRCODE='42501';
    END IF;
    RETURN NEW;
END $$;
CREATE TRIGGER trg_validate_visit_template BEFORE INSERT OR UPDATE ON public.phienkham
    FOR EACH ROW EXECUTE FUNCTION public.fn_validate_visit_template();
COMMIT;
