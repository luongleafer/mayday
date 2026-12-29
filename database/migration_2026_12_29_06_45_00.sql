-- Dùng chung vai trò doctor cho phiên khám cố định và tùy chỉnh.
BEGIN;
SET LOCAL lock_timeout = '5s';

DO $$
DECLARE
    old_role_id bigint;
    doctor_role_id bigint;
BEGIN
    SELECT ma_vai_tro INTO old_role_id FROM public.vaitro WHERE ten_vai_tro = 'bac_si' FOR UPDATE;
    IF old_role_id IS NULL THEN
        RETURN;
    END IF;

    SELECT ma_vai_tro INTO doctor_role_id FROM public.vaitro WHERE ten_vai_tro = 'doctor' FOR UPDATE;
    IF doctor_role_id IS NULL THEN
        UPDATE public.vaitro SET ten_vai_tro = 'doctor', ten_hien_thi = 'Bác sĩ'
        WHERE ma_vai_tro = old_role_id;
        RETURN;
    END IF;

    IF EXISTS (
        SELECT ma_quyen_han FROM public.vaitroquyenhan WHERE ma_vai_tro = old_role_id
        EXCEPT
        SELECT ma_quyen_han FROM public.vaitroquyenhan WHERE ma_vai_tro = doctor_role_id
    ) THEN
        RAISE EXCEPTION 'Vai trò bac_si có quyền riêng trong vaitroquyenhan. Cần đối chiếu các quyền này trước khi gộp.';
    END IF;

    UPDATE public.taikhoan SET ma_vai_tro = doctor_role_id WHERE ma_vai_tro = old_role_id;

    -- Tránh tạo vòng lặp nếu doctor đang kế thừa bac_si trực tiếp hoặc qua vai trò khác.
    WITH RECURSIVE doctor_ancestors AS (
        SELECT ma_vai_tro, ma_vai_tro_cha FROM public.vaitro WHERE ma_vai_tro = doctor_role_id
        UNION
        SELECT v.ma_vai_tro, v.ma_vai_tro_cha FROM public.vaitro v
        JOIN doctor_ancestors ancestor ON ancestor.ma_vai_tro_cha = v.ma_vai_tro
    )
    UPDATE public.vaitro role SET ma_vai_tro_cha = CASE
        WHEN role.ma_vai_tro IN (SELECT ma_vai_tro FROM doctor_ancestors) THEN NULL
        ELSE doctor_role_id
    END
    WHERE role.ma_vai_tro_cha = old_role_id AND role.ma_vai_tro <> old_role_id;

    DELETE FROM public.vaitro WHERE ma_vai_tro = old_role_id;
END;
$$;

CREATE OR REPLACE FUNCTION public.fn_bac_si_hien_tai() RETURNS BIGINT
LANGUAGE sql STABLE AS $$
    SELECT n.ma_nhan_vien
    FROM public.nhanvien n
    JOIN public.taikhoan t ON t.ma_nguoi = n.ma_nhan_vien
    JOIN public.vaitro v ON v.ma_vai_tro = t.ma_vai_tro
    WHERE t.trang_thai_hoat_dong
      AND v.ten_vai_tro = 'doctor'
      AND n.ma_nhan_vien = NULLIF(current_setting('mayday.ma_nguoi', true), '')::bigint
$$;

COMMIT;
