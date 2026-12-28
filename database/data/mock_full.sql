\set ON_ERROR_STOP on

-- Chạy bằng psql từ database đã áp dụng migration. Bộ nhỏ cung cấp mẫu phiếu chuẩn.
\ir mock_test.sql

BEGIN;
SELECT pg_advisory_xact_lock(hashtext('mayday-local-mock-data'));
SELECT EXISTS (
    SELECT 1 FROM public.taikhoan a JOIN public.nguoi n USING (ma_nguoi)
    WHERE a.ten_dang_nhap = '0908190001' AND n.ho_ten = '[MOCKFULL] Quản trị 01'
) AS mock_full_loaded \gset

\if :mock_full_loaded
    \echo Bo MOCKFULL da duoc nap. Bo qua de giu du lieu dang test.
\else
    \ir full/01_people_and_facilities.sql
    \ir full/02_records_and_forms.sql
    \ir full/03_follow_up_and_services.sql
\endif
COMMIT;
