-- Approved alias alignment. Apply after migration_2026_12_25_20_45_00.sql.
BEGIN;
CREATE OR REPLACE FUNCTION public.fn_bac_si_hien_tai() RETURNS BIGINT
LANGUAGE sql STABLE AS $$
    SELECT n.ma_nhan_vien FROM public.nhanvien n
    JOIN public.taikhoan t ON t.ma_nguoi=n.ma_nhan_vien
    JOIN public.vaitro v ON v.ma_vai_tro=t.ma_vai_tro
    WHERE t.trang_thai_hoat_dong AND lower(v.ten_vai_tro) IN ('bac_si','doctor')
      AND n.ma_nhan_vien=NULLIF(current_setting('mayday.ma_nguoi',true),'')::bigint
$$;
COMMIT;
