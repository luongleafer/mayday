-- Theo dõi triệu chứng, sinh hiệu, điểm bệnh và sàng lọc.
INSERT INTO public.dauhieusinhton (ma_phien_kham, ma_bac_si, thoi_diem, nhiet_do, spo2, mach,
                                    huyet_ap_tam_thu, huyet_ap_tam_truong, nhip_tho)
SELECT ma_phien_kham, doctor_id, ngay_kham + time '08:15', 36.4 + patient_no % 8 * 0.1,
       96 + patient_no % 5, 65 + patient_no % 33, 105 + patient_no % 24, 65 + patient_no % 16, 14 + patient_no % 7
FROM seed_visit;
INSERT INTO public.chitiettonthuongcaptinh (ma_phien_kham, so_luong_san_phu)
SELECT ma_phien_kham, patient_no % 21 + 1 FROM seed_visit WHERE type = 'CAP';
INSERT INTO public.dacdiemsanphu (ten_dac_diem, mo_ta)
VALUES ('[MOCKFULL] Đặc điểm sẩn', 'Danh mục đặc điểm giả lập');
INSERT INTO public.chitiettonthuongsanphu (ma_phien_kham, ma_dac_diem_san_phu, so_luong, vi_tri)
SELECT v.ma_phien_kham, c.ma_dac_diem_san_phu, 1 + v.patient_no % 8, '[MOCKFULL] Cẳng tay'
FROM seed_visit v JOIN public.dacdiemsanphu c ON c.ten_dac_diem = '[MOCKFULL] Đặc điểm sẩn'
WHERE v.type = 'MAN';
INSERT INTO public.ketquaproms (ma_phien_kham_man, uct_diem, aect_diem, dlqi_diem)
SELECT ma_phien_kham, patient_no % 17, (patient_no + 3) % 17, patient_no % 31
FROM seed_visit WHERE type = 'MAN';
INSERT INTO public.danhgiamucdohoatdongbenh (ma_phien_kham_man, ma_nguoi_danh_gia, du_du_lieu_7_ngay,
                                           hss7_san_phu_khong_dung_thuoc, iss7_ngua_khong_dung_thuoc,
                                           uas7_tong_khong_dung_thuoc, ghi_chu)
SELECT ma_phien_kham, doctor_id, patient_no % 6 <> 0, patient_no % 21, (patient_no + 2) % 21,
       patient_no % 21 + (patient_no + 2) % 21, '[MOCKFULL] Điểm giả lập'
FROM seed_visit WHERE type = 'MAN' AND lan_kham_thu = 2;

CREATE TEMP TABLE seed_cycle ON COMMIT DROP AS
WITH inserted AS (
    INSERT INTO public.chukytheodoiuas7 (ma_benh_nhan, ngay_bat_dau, ngay_ket_thuc, trang_thai_chu_ky)
    SELECT r.patient_id, current_date - 6 - g.n * 7, current_date - g.n * 7,
           CASE WHEN g.n = 0 THEN 'DANG_THEO_DOI' ELSE 'HOAN_THANH' END
    FROM seed_record r CROSS JOIN generate_series(0, 3) AS g(n)
    WHERE r.scenario = 3
    RETURNING ma_chu_ky, ma_benh_nhan, ngay_bat_dau
)
SELECT r.patient_no, r.ma_ho_so, i.* FROM inserted i
JOIN seed_record r ON r.patient_id = i.ma_benh_nhan AND r.scenario = 3;

INSERT INTO public.nhatkyuashangngay (ma_chu_ky, ma_ho_so_man, ma_benh_nhan, ngay_cham_diem,
                                      ngay_thu_may_trong_chu_ky, diem_san_phu_hss, diem_ngua_iss, trang_thai_ngay)
SELECT ma_chu_ky, ma_ho_so, ma_benh_nhan, ngay_bat_dau + g.n - 1, g.n,
       (patient_no + g.n) % 4, (patient_no + g.n * 2) % 4,
       CASE WHEN (patient_no + g.n) % 19 = 0 THEN 'KHONG_HOP_LE' ELSE 'HOP_LE' END
FROM seed_cycle CROSS JOIN generate_series(1, 7) AS g(n)
WHERE NOT (ngay_bat_dau = current_date - 6 AND patient_no % 3 = 0 AND g.n > 4);

INSERT INTO public.nhatkyaashangngay (ma_benh_nhan, ma_ho_so_man, ngay_theo_doi, co_dot_sung_phu,
                                      thoi_diem_xuat_hien, muc_kho_chiu, han_che_hoat_dong, anh_huong_ngoai_hinh, do_nang_tong_the)
SELECT patient_id, ma_ho_so, current_date - g.n, (patient_no + g.n) % 3 = 0,
       CASE WHEN (patient_no + g.n) % 3 = 0 THEN '08:00' END,
       CASE WHEN (patient_no + g.n) % 3 = 0 THEN 1 + patient_no % 3 END,
       CASE WHEN (patient_no + g.n) % 3 = 0 THEN g.n % 4 END,
       CASE WHEN (patient_no + g.n) % 3 = 0 THEN patient_no % 4 END,
       CASE WHEN (patient_no + g.n) % 3 = 0 THEN 1 END
FROM seed_record CROSS JOIN generate_series(0, 20) AS g(n) WHERE scenario = 3;

INSERT INTO public.sanglocbaodongdo (ma_benh_nhan, co_kho_tho_kho_khe_nghen_hong, co_chong_mat_tuc_nguc_sap_ngat,
                                     co_sung_moi_luoi_co_hong, co_dau_bung_non_lien_tuc, xac_nhan_muon_goi_cap_cuu,
                                     da_nhan_nut_goi_cap_cuu, so_dien_thoai_cap_cuu, thoi_diem_nhan_nut_goi)
SELECT ma_nguoi, n % 8 = 0, false, false, false,
       CASE WHEN n % 8 = 0 THEN n % 16 = 0 END,
       n % 16 = 0, CASE WHEN n % 16 = 0 THEN '115' END, CASE WHEN n % 16 = 0 THEN now() END
FROM seed_account WHERE role = 'patient';

-- Đơn thuốc và các nhóm xét nghiệm.
INSERT INTO public.thuoc (ma_thuoc, ten_thuoc, hoat_chat)
SELECT 'MOCKFULL-' || lpad(n::text, 3, '0'), format('[MOCKFULL] Thuốc mẫu %s', n),
       format('Hoạt chất giả lập %s', n)
FROM generate_series(1, 48) AS g(n);

CREATE TEMP TABLE seed_prescription ON COMMIT DROP AS
WITH inserted AS (
    INSERT INTO public.donthuoc (ma_ho_so, ma_phien_kham, ma_bac_si, ngay_ke_don, trang_thai_don, ghi_chu_dieu_tri)
    SELECT ma_ho_so, ma_phien_kham, doctor_id, ngay_kham,
           CASE WHEN patient_no % 17 = 0 THEN 'HUY'
                WHEN status = 'completed' THEN 'HOAN_THANH' ELSE 'DANG_DIEU_TRI' END,
           '[MOCKFULL] Dữ liệu giả lập'
    FROM seed_visit WHERE lan_kham_thu = 2 AND patient_no % 4 <> 0
    RETURNING ma_don_thuoc, ma_phien_kham, ngay_ke_don
)
SELECT v.patient_no, i.* FROM inserted i JOIN seed_visit v USING (ma_phien_kham);

INSERT INTO public.chitietdonthuoc (ma_don_thuoc, ma_thuoc, ten_thuoc_bo_sung, lieu_dung,
                                    thoi_gian_dung, tan_suat, huong_dan_su_dung)
SELECT p.ma_don_thuoc, CASE WHEN g.n < 3 THEN 'MOCKFULL-' || lpad((1 + (p.patient_no + g.n) % 48)::text, 3, '0') END,
       CASE WHEN g.n = 3 THEN '[MOCKFULL] Thuốc nhập tay' END,
       'Liều giả lập', 'Thời gian giả lập', 'Tần suất giả lập', 'Dữ liệu dùng để thử giao diện'
FROM seed_prescription p CROSS JOIN generate_series(1, 3) AS g(n);
INSERT INTO public.chidanngungthuoc (ma_don_thuoc, thuoc_can_ngung, ngung_tu_ngay, thoi_gian_ngung_ngay)
SELECT ma_don_thuoc, '[MOCKFULL] Thuốc nhập tay', ngay_ke_don + 5, 3
FROM seed_prescription WHERE patient_no % 5 = 0;

CREATE TEMP TABLE seed_lab ON COMMIT DROP AS
WITH inserted AS (
    INSERT INTO public.phieuyeucauxetnghiem (ma_ho_so, ma_bac_si, trang_thai, ghi_chu, thoi_diem_tao, thoi_diem_cap_nhat)
    SELECT ma_ho_so, doctor_id,
           (ARRAY['pending','in_progress','completed','cancelled'])[1 + patient_no % 4],
           '[MOCKFULL] Phiếu xét nghiệm mẫu', ngay_kham + time '09:00', ngay_kham + time '09:00'
    FROM seed_visit WHERE lan_kham_thu = 2 AND patient_no % 3 <> 0
    RETURNING ma_phieu_xet_nghiem, ma_bac_si, trang_thai, thoi_diem_tao
)
SELECT * FROM inserted;

WITH items AS (
    INSERT INTO public.chitietphieuxetnghiem (ma_phieu_xet_nghiem, ten_xet_nghiem, mo_ta_yeu_cau, thoi_diem_tao)
    SELECT l.ma_phieu_xet_nghiem, (ARRAY['Công thức máu','CRP','IgE toàn phần'])[g.n],
           '[MOCKFULL] Mục xét nghiệm mẫu', l.thoi_diem_tao
    FROM seed_lab l CROSS JOIN generate_series(1, 3) AS g(n)
    RETURNING ma_chi_tiet_xn, ma_phieu_xet_nghiem
)
INSERT INTO public.ketquaxetnghiem (ma_chi_tiet_xn, gia_tri_ket_qua, bac_si_ket_luan,
                                   ghi_chu_ket_qua, thoi_diem_tao, thoi_diem_cap_nhat)
SELECT i.ma_chi_tiet_xn, (3 + i.ma_chi_tiet_xn % 20)::text, l.ma_bac_si, '[MOCKFULL] Kết quả giả lập',
       l.thoi_diem_tao + interval '2 hours', l.thoi_diem_tao + interval '2 hours'
FROM items i JOIN seed_lab l USING (ma_phieu_xet_nghiem)
WHERE l.trang_thai = 'completed' OR (l.trang_thai = 'in_progress' AND i.ma_chi_tiet_xn % 3 = 0);

CREATE TEMP TABLE seed_clinical_lab ON COMMIT DROP AS
WITH inserted AS (
    INSERT INTO public.ketquacanlamsang (ma_phien_kham, loai_ket_qua_can_lam_sang, wbc, crp, ige_toan_phan,
                                          thoi_diem_thuc_hien, can_lam_sang_khac_ghi_chu)
    SELECT ma_phien_kham, type, 4 + patient_no % 6, patient_no % 12, 25 + patient_no % 90,
           ngay_kham + time '10:00', '[MOCKFULL] Kết quả cận lâm sàng'
    FROM seed_visit WHERE lan_kham_thu = 1 AND patient_no % 4 = 0
    RETURNING ma_ket_qua_can_lam_sang, loai_ket_qua_can_lam_sang
)
SELECT * FROM inserted;
INSERT INTO public.ketquacanlamsangcap (ma_ket_qua_can_lam_sang, lym, neu, plt)
SELECT ma_ket_qua_can_lam_sang, 2, 4, 220 FROM seed_clinical_lab WHERE loai_ket_qua_can_lam_sang = 'CAP';
INSERT INTO public.ketquacanlamsangman (ma_ket_qua_can_lam_sang, eo, tsh)
SELECT ma_ket_qua_can_lam_sang, 0.3, 2 FROM seed_clinical_lab WHERE loai_ket_qua_can_lam_sang = 'MAN';

WITH catalog AS (
    INSERT INTO public.loainghiemphap (ten_nghiem_phap, phuong_phap_thuc_hien)
    VALUES ('[MOCKFULL] Nghiệm pháp mẫu', 'Phương pháp giả lập')
    RETURNING ma_nghiem_phap
), tests AS (
    INSERT INTO public.phiennghiemphapkichthich (ma_phien_kham)
    SELECT ma_phien_kham FROM seed_visit WHERE type = 'MAN' AND lan_kham_thu = 2 AND patient_no % 5 = 0
    RETURNING ma_phien_nghiem_phap
)
INSERT INTO public.chitietketquanghiemphap (ma_phien_nghiem_phap, loai_nghiem_phap, diem_ngua_nrs)
SELECT t.ma_phien_nghiem_phap, c.ma_nghiem_phap, 3 FROM tests t CROSS JOIN catalog c;

-- Kho ảnh giả lập. Chỉ seed metadata và quan hệ, không tạo object trên GCS.
CREATE TEMP TABLE seed_lesion ON COMMIT DROP AS
WITH inserted AS (
    INSERT INTO public.dottonthuongda (ma_benh_nhan, ma_ho_so_man, ten_dot_ton_thuong_da,
                                       thoi_diem_xuat_hien, chi_tiet_dot_ton_thuong)
    SELECT r.patient_id, r.ma_ho_so, format('[MOCKFULL] Đợt tổn thương %s', g.n),
           current_date - g.n * 8 + time '07:00', 'Đợt giả lập dùng kiểm thử'
    FROM seed_record r CROSS JOIN generate_series(1, 2) AS g(n)
    WHERE r.scenario = 3 AND r.patient_no <= 100
    RETURNING ma_dot_ton_thuong_da, ma_benh_nhan, ma_ho_so_man, thoi_diem_xuat_hien
)
SELECT * FROM inserted;

CREATE TEMP TABLE seed_location ON COMMIT DROP AS
WITH inserted AS (
    INSERT INTO public.vitritonthuong (ma_dot_ton_thuong_da, vi_tri_co_the, thoi_diem_xuat_hien)
    SELECT ma_dot_ton_thuong_da, area, thoi_diem_xuat_hien
    FROM seed_lesion CROSS JOIN (VALUES ('Cẳng tay'), ('Cẳng chân')) AS a(area)
    RETURNING ma_vi_tri_ton_thuong, ma_dot_ton_thuong_da, thoi_diem_xuat_hien
)
SELECT i.*, l.ma_benh_nhan, l.ma_ho_so_man FROM inserted i JOIN seed_lesion l USING (ma_dot_ton_thuong_da);

WITH attachments AS (
    INSERT INTO public.tepdinhkem (ma_ho_so, ma_tai_khoan, ten_tep_goc, duong_dan_luu_tru,
                                   dinh_dang_tep, loai_phuong_tien, dung_luong_byte, phan_loai_muc_dich, mo_ta_tep)
    SELECT l.ma_ho_so_man, a.ma_tai_khoan, format('mockfull-lesion-%s.jpg', l.ma_vi_tri_ton_thuong),
           'images/' || gen_random_uuid()::text, 'image/jpeg', 'image',
           2048 + l.ma_vi_tri_ton_thuong % 10000, 'lesion', '[MOCKFULL] Metadata ảnh tổn thương'
    FROM seed_location l JOIN seed_account a ON a.ma_nguoi = l.ma_benh_nhan
    RETURNING ma_tep_dinh_kem, ten_tep_goc
)
INSERT INTO public.anhchuptonthuong (ma_tep_dinh_kem, ma_dot_ton_thuong_da, ma_vi_tri_ton_thuong, thoi_diem_chup,
                                    diem_ngua_nrs, diem_dau_nrs, diem_bong_rat_nrs, so_luong_not_san)
SELECT a.ma_tep_dinh_kem, l.ma_dot_ton_thuong_da, l.ma_vi_tri_ton_thuong, l.thoi_diem_xuat_hien,
       l.ma_vi_tri_ton_thuong % 11, 1, 2, l.ma_vi_tri_ton_thuong % 20
FROM seed_location l JOIN attachments a ON a.ten_tep_goc = format('mockfull-lesion-%s.jpg', l.ma_vi_tri_ton_thuong);

-- Chạy trên schema có migration ảnh Slide 8. Kiểm tra trực tiếp để không tạo bảng thay thế.
DO $$
BEGIN
    IF to_regclass('public.answer_images') IS NULL THEN
        RAISE EXCEPTION 'Thiếu migration ảnh Slide 8 (answer_images)';
    END IF;
END;
$$;

INSERT INTO public.tepdinhkem (ma_tai_khoan, ten_tep_goc, duong_dan_luu_tru,
                               dinh_dang_tep, loai_phuong_tien, dung_luong_byte, phan_loai_muc_dich)
SELECT ma_tai_khoan, format('mockfull-library-%s.jpg', n), 'images/' || gen_random_uuid()::text,
       'image/jpeg', 'image', 4096, 'library'
FROM seed_account WHERE role = 'patient' AND n <= 70;

WITH source AS (
    SELECT c.ma_cau_tra_loi, c.ma_cau_hoi, s.ma_ho_so, a.ma_tai_khoan,
           format('mockfull-answer-%s.jpg', c.ma_cau_tra_loi) AS file_name
    FROM seed_custom_form f
    JOIN public.phienkham s USING (ma_phien_kham)
    JOIN public.cautraloi c ON c.ma_phieu = f.ma_phieu
    JOIN public.cauhoi q ON q.ma_cau_hoi = c.ma_cau_hoi AND q.ma_code = 'LEVEL'
    JOIN seed_account a ON a.ma_nguoi = s.ma_bac_si
), attachments AS (
    INSERT INTO public.tepdinhkem (ma_ho_so, ma_tai_khoan, ma_cau_hoi, ten_tep_goc, duong_dan_luu_tru,
                                   dinh_dang_tep, loai_phuong_tien, dung_luong_byte, phan_loai_muc_dich)
    SELECT ma_ho_so, ma_tai_khoan, ma_cau_hoi, file_name, 'images/' || gen_random_uuid()::text,
           'image/jpeg', 'image', 5120, 'answer'
    FROM source RETURNING ma_tep_dinh_kem, ten_tep_goc
)
INSERT INTO public.answer_images (ma_cau_tra_loi, ma_tep_dinh_kem, option_value)
SELECT s.ma_cau_tra_loi, a.ma_tep_dinh_kem, l.ma_code
FROM source s JOIN attachments a ON a.ten_tep_goc = s.file_name
JOIN public.cautraloi c ON c.ma_cau_tra_loi = s.ma_cau_tra_loi
JOIN public.luachon l ON l.ma_lua_chon = c.ma_lua_chon;

-- Thông báo đã đọc, chưa đọc, đã xóa và dữ liệu xác thực đã hết hạn.
INSERT INTO public.thongbao (ma_tai_khoan, ma_loai_thong_bao, ma_ung_dung, tieu_de, noi_dung,
                             du_lieu, thoi_diem_tao, thoi_diem_doc, thoi_diem_xoa)
SELECT a.ma_tai_khoan,
       (ARRAY['HE_THONG','NHAC_TAI_KHAM','NHAC_NHAT_KY','KET_QUA_CAN_LAM_SANG','DON_THUOC'])[1 + g.n % 5],
       CASE WHEN g.n % 3 <> 0 THEN 'DRMAYDAY_WEB' END,
       format('[MOCKFULL] Thông báo %s', g.n), 'Nội dung giả lập',
       jsonb_build_object('mock', true, 'number', g.n), now() - make_interval(hours => g.n * 6),
       CASE WHEN g.n % 2 = 0 THEN now() - make_interval(hours => g.n * 6 - 1) END,
       CASE WHEN g.n % 11 = 0 THEN now() END
FROM seed_account a CROSS JOIN generate_series(1, 12) AS g(n);

INSERT INTO public.thietbinhanthongbao
    (ma_tai_khoan, ma_ung_dung, nha_cung_cap, nen_tang, token, thoi_diem_vo_hieu, ly_do_vo_hieu)
SELECT ma_tai_khoan, 'DRMAYDAY_WEB', 'WEB_PUSH', 'WEB',
       'MOCKFULL-DISABLED-' || phone, now(), 'NGUOI_DUNG_TAT'
FROM seed_account WHERE role = 'patient' AND n <= 40;

WITH expired AS (
    INSERT INTO public.phiendangnhap
        (ma_tai_khoan, thoi_diem_tao, thoi_diem_hoat_dong_cuoi, thoi_diem_het_han, thoi_diem_thu_hoi, ly_do_thu_hoi)
    SELECT ma_tai_khoan, now() - interval '10 days', now() - interval '9 days',
           now() - interval '8 days',
           CASE WHEN n % 2 = 0 THEN now() - interval '9 days' END,
           CASE WHEN n % 2 = 0 THEN 'DANG_XUAT' END
    FROM seed_account WHERE role = 'patient' AND n <= 48
    RETURNING ma_phien_dang_nhap, ma_tai_khoan, thoi_diem_tao, thoi_diem_het_han
)
INSERT INTO public.refreshtoken
    (ma_phien_dang_nhap, token_hash, thoi_diem_tao, thoi_diem_het_han, thoi_diem_da_su_dung)
SELECT ma_phien_dang_nhap, sha256(convert_to('MOCKFULL-EXPIRED-' || ma_tai_khoan, 'UTF8')),
       thoi_diem_tao, thoi_diem_het_han, thoi_diem_tao + interval '1 hour'
FROM expired;

INSERT INTO public.makhoiphuc (ma_tai_khoan, ma_hash, kenh_gui, dia_chi_nhan,
                               thoi_diem_tao, thoi_diem_het_han, so_lan_nhap_sai)
SELECT ma_tai_khoan, sha256(convert_to('MOCKFULL-RECOVERY-' || phone, 'UTF8')), 'SMS', phone,
       now() - interval '3 days', now() - interval '3 days' + interval '5 minutes', n % 4
FROM seed_account WHERE role = 'patient' AND n <= 36;
