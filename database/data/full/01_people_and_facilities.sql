INSERT INTO public.vaitro (ten_vai_tro, ten_hien_thi)
VALUES ('patient', 'Bệnh nhân'), ('doctor', 'Bác sĩ'), ('bac_si', 'Bác sĩ có quyền phiếu tùy chỉnh'),
       ('receptionist', 'Lễ tân'), ('admin', 'Quản trị viên')
ON CONFLICT (ten_vai_tro) DO NOTHING;

INSERT INTO public.quyenhan (ten_quyen_han, nhom_quyen, mo_ta)
VALUES ('MOCK_XEM_HO_SO', 'MOCK', 'Xem hồ sơ mẫu'), ('MOCK_TIEP_NHAN', 'MOCK', 'Tiếp nhận ca mẫu'),
       ('MOCK_QUAN_LY_PHONG', 'MOCK', 'Quản lý phòng mẫu')
ON CONFLICT (ten_quyen_han) DO NOTHING;

INSERT INTO public.vaitroquyenhan (ma_vai_tro, ma_quyen_han)
SELECT v.ma_vai_tro, q.ma_quyen_han
FROM public.vaitro v CROSS JOIN public.quyenhan q
WHERE (v.ten_vai_tro = 'admin' AND q.nhom_quyen = 'MOCK')
   OR (v.ten_vai_tro IN ('doctor', 'bac_si') AND q.ten_quyen_han IN ('MOCK_XEM_HO_SO', 'MOCK_TIEP_NHAN'))
   OR (v.ten_vai_tro = 'receptionist' AND q.ten_quyen_han = 'MOCK_XEM_HO_SO')
ON CONFLICT (ma_vai_tro, ma_quyen_han) DO NOTHING;

CREATE TEMP TABLE seed_branch ON COMMIT DROP AS
WITH source AS (
    SELECT n, concat('[MOCKFULL] Chi nhánh ', lpad(n::text, 2, '0')) AS name
    FROM generate_series(1, 8) AS g(n)
), inserted AS (
    INSERT INTO public.chinhanh (ten_chi_nhanh, dia_chi, trang_thai, thoi_diem_tao, thoi_diem_cap_nhat)
    SELECT name, concat('Địa chỉ giả lập ', n), n <> 8, now(), now() FROM source
    RETURNING ma_chi_nhanh, ten_chi_nhanh
)
SELECT s.n, i.ma_chi_nhanh FROM source s JOIN inserted i ON i.ten_chi_nhanh = s.name;

CREATE TEMP TABLE seed_department ON COMMIT DROP AS
WITH source AS (
    SELECT b.n AS branch_no, d.n AS department_no, b.ma_chi_nhanh,
           format('[MOCKFULL] Khoa %s-%s', b.n, d.n) AS name
    FROM seed_branch b CROSS JOIN generate_series(1, 4) AS d(n)
), inserted AS (
    INSERT INTO public.khoaphong (ten_khoa_phong, loai_khoa, mo_ta, ma_chi_nhanh, thoi_diem_tao, thoi_diem_cap_nhat)
    SELECT name, (ARRAY['Lâm sàng', 'Cận lâm sàng', 'Hành chính', 'Khám ngoại trú'])[department_no],
           'Khoa giả lập kiểm thử', ma_chi_nhanh, now(), now() FROM source
    RETURNING ma_khoa_phong, ten_khoa_phong
)
SELECT s.branch_no, s.department_no, i.ma_khoa_phong
FROM source s JOIN inserted i ON i.ten_khoa_phong = s.name;

CREATE TEMP TABLE seed_room ON COMMIT DROP AS
WITH source AS (
    SELECT d.*, r.n AS room_no, format('[MOCKFULL] Phòng %s-%s-%s', branch_no, department_no, r.n) AS name
    FROM seed_department d CROSS JOIN generate_series(1, 4) AS r(n)
), inserted AS (
    INSERT INTO public.phongkham (ten_phong_kham, ma_khoa_phong, mo_ta, thoi_diem_tao, thoi_diem_cap_nhat)
    SELECT name, ma_khoa_phong, 'Phòng giả lập kiểm thử', now(), now() FROM source
    RETURNING ma_phong_kham, ten_phong_kham
)
SELECT s.branch_no, s.department_no, s.room_no, s.ma_khoa_phong, i.ma_phong_kham
FROM source s JOIN inserted i ON i.ten_phong_kham = s.name;

CREATE TEMP TABLE seed_account_input ON COMMIT DROP AS
SELECT n, '09081' || lpad(n::text, 5, '0') AS phone, 'patient' AS role, n % 37 <> 0 AS active,
       format('[MOCKFULL] %s %s %s', (ARRAY['Nguyễn','Trần','Lê','Phạm','Hoàng','Vũ','Đỗ','Bùi'])[1 + n % 8],
              (ARRAY['Minh An','Lan Chi','Thanh Bình','Hà Anh','Khánh Linh','Nam Phong','Hải Yến'])[1 + n % 7],
              lpad(n::text, 3, '0')) AS name
FROM generate_series(1, 170) AS g(n)
UNION ALL
SELECT n, '090818' || lpad(n::text, 4, '0'), CASE WHEN n <= 4 THEN 'bac_si' ELSE 'doctor' END,
       n <> 16, format('[MOCKFULL] Bác sĩ %s', lpad(n::text, 2, '0'))
FROM generate_series(1, 16) AS g(n)
UNION ALL
SELECT n, '090817' || lpad(n::text, 4, '0'), 'receptionist', true,
       format('[MOCKFULL] Lễ tân %s', lpad(n::text, 2, '0'))
FROM generate_series(1, 8) AS g(n)
UNION ALL
SELECT n, '090819' || lpad(n::text, 4, '0'), 'admin', true,
       format('[MOCKFULL] Quản trị %s', lpad(n::text, 2, '0'))
FROM generate_series(1, 2) AS g(n);

DO $$
BEGIN
    IF EXISTS (
        SELECT 1 FROM seed_account_input s
        JOIN public.taikhoan a ON a.ten_dang_nhap = s.phone
    ) THEN
        RAISE EXCEPTION 'Trùng số đăng nhập MOCKFULL, giao dịch bị hủy';
    END IF;
END;
$$;

CREATE TEMP TABLE seed_people ON COMMIT DROP AS
WITH inserted AS (
    INSERT INTO public.nguoi (ho_ten, so_dien_thoai, ngay_sinh, gioi_tinh,
                              dia_chi_tinh_tp, dia_chi_xa_phuong, dia_chi_so_nha_thon_pho)
    SELECT name, phone, date '1955-01-01' + (n * 173) % 25000,
           CASE WHEN n % 2 = 0 THEN 'Nu' ELSE 'Nam' END,
           (ARRAY['Hà Nội','Hải Phòng','Đà Nẵng','Huế','TP. Hồ Chí Minh','Cần Thơ'])[1 + n % 6],
           format('Phường mẫu %s', 1 + n % 12), format('Đường giả lập %s', n)
    FROM seed_account_input
    RETURNING ma_nguoi, so_dien_thoai
)
SELECT s.*, i.ma_nguoi FROM seed_account_input s JOIN inserted i ON i.so_dien_thoai = s.phone;

INSERT INTO public.benhnhan (ma_benh_nhan, ma_his, nghe_nghiep, dan_toc, bhyt_so_the, bhyt_gia_tri_den)
SELECT ma_nguoi, format('MOCKFULL-%s', n),
       (ARRAY['Cong nhan','Nong dan','Hoc sinh - Sinh vien','Can bo cong chuc','Khac'])[1 + n % 5],
       (ARRAY['Kinh','Tày','Thái','Mường'])[1 + n % 4],
       CASE WHEN n % 4 <> 0 THEN '99000' || lpad(n::text, 5, '0') END,
       CASE WHEN n % 4 <> 0 THEN current_date + CASE WHEN n % 9 = 0 THEN -30 ELSE 180 END END
FROM seed_people WHERE role = 'patient';

INSERT INTO public.nhanvien (ma_nhan_vien, ma_chi_nhanh, ma_khoa_phong, ma_phong_kham)
SELECT p.ma_nguoi, b.ma_chi_nhanh, r.ma_khoa_phong, r.ma_phong_kham
FROM seed_people p
JOIN seed_branch b ON b.n = 1 + (p.n - 1) % 7
JOIN seed_room r ON r.branch_no = b.n AND r.department_no = 1 + (p.n - 1) % 4 AND r.room_no = 1
WHERE p.role <> 'patient';

CREATE TEMP TABLE seed_account ON COMMIT DROP AS
WITH inserted AS (
    INSERT INTO public.taikhoan (ma_nguoi, ma_vai_tro, ten_dang_nhap, mat_khau_ma_hoa, trang_thai_hoat_dong)
    SELECT p.ma_nguoi, v.ma_vai_tro, p.phone,
           '{bcrypt}$2y$10$vEbMje4bFTZOHRFIkFtR1eLwWt6AEjEkybTi4qd.D2XP.DMmQ2c0W', p.active
    FROM seed_people p JOIN public.vaitro v ON v.ten_vai_tro = p.role
    RETURNING ma_tai_khoan, ma_nguoi
)
SELECT p.*, a.ma_tai_khoan FROM seed_people p JOIN inserted a USING (ma_nguoi);
