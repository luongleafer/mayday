-- Migration: void (hủy) clinical images backed by tepdinhkem.
-- The patient owner may void their own image with a mandatory reason;
-- the row and GCS object are kept. Apply manually to deployed PostgreSQL;
-- production continues to use ddl-auto=validate.

BEGIN;

SET LOCAL search_path = public;
SET LOCAL lock_timeout = '5s';

ALTER TABLE public.tepdinhkem
    ADD COLUMN IF NOT EXISTS trang_thai_anh VARCHAR(20) NOT NULL DEFAULT 'ACTIVE',
    ADD COLUMN IF NOT EXISTS ly_do_huy_anh TEXT,
    ADD COLUMN IF NOT EXISTS ma_nguoi_huy_anh BIGINT,
    ADD COLUMN IF NOT EXISTS thoi_diem_huy_anh TIMESTAMPTZ;

UPDATE public.tepdinhkem
SET trang_thai_anh = 'ACTIVE'
WHERE trang_thai_anh IS NULL OR btrim(trang_thai_anh) = '';

DO $$
BEGIN
    IF NOT EXISTS (
        SELECT 1 FROM pg_constraint WHERE conname = 'ck_tep_trang_thai_anh'
    ) THEN
        ALTER TABLE public.tepdinhkem
            ADD CONSTRAINT ck_tep_trang_thai_anh
            CHECK (trang_thai_anh IN ('ACTIVE', 'VOIDED'));
    END IF;

    IF NOT EXISTS (
        SELECT 1 FROM pg_constraint WHERE conname = 'ck_tep_huy_anh'
    ) THEN
        ALTER TABLE public.tepdinhkem
            ADD CONSTRAINT ck_tep_huy_anh
            CHECK (
                (trang_thai_anh = 'ACTIVE'
                    AND ly_do_huy_anh IS NULL
                    AND ma_nguoi_huy_anh IS NULL
                    AND thoi_diem_huy_anh IS NULL)
                OR
                (trang_thai_anh = 'VOIDED'
                    AND btrim(ly_do_huy_anh) <> ''
                    AND ma_nguoi_huy_anh IS NOT NULL
                    AND thoi_diem_huy_anh IS NOT NULL)
            );
    END IF;
END $$;

COMMENT ON COLUMN public.tepdinhkem.trang_thai_anh IS 'ACTIVE or VOIDED for clinical images.';
COMMENT ON COLUMN public.tepdinhkem.ly_do_huy_anh IS 'Mandatory reason when trang_thai_anh = VOIDED.';
COMMENT ON COLUMN public.tepdinhkem.ma_nguoi_huy_anh IS 'Person ID (ma_nguoi) of the patient owner who voided the image.';
COMMENT ON COLUMN public.tepdinhkem.thoi_diem_huy_anh IS 'Time the image was voided.';

COMMIT;
