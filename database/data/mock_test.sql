-- Dữ liệu giả cho PostgreSQL local. Chạy sau các migration của dự án.
BEGIN;

-- Ngăn hai lượt nạp seed đồng thời tạo trùng dữ liệu.
SELECT pg_advisory_xact_lock(hashtext('mayday-local-mock-data'));

INSERT INTO public.vaitro (ten_vai_tro, ten_hien_thi)
VALUES ('patient', 'Bệnh nhân'), ('doctor', 'Bác sĩ')
ON CONFLICT (ten_vai_tro) DO NOTHING;

INSERT INTO public.danhmucloaimau (ma_loai_mau, ten_loai)
VALUES ('TU_KHAI_TRUOC_KHAM', 'Phiếu tự khai trước khám')
ON CONFLICT (ma_loai_mau) DO NOTHING;

DO $$
DECLARE
    account_seed record;
    record_seed record;
    person_id bigint;
    branch_id bigint;
    record_id bigint;
    visit_id bigint;
    template_id bigint;
    section_id bigint;
    visit_number integer;
    -- BCrypt của mật khẩu dùng riêng cho bộ dữ liệu giả: MaydayMock2026!
    mock_password_hash constant text := '{bcrypt}$2y$10$vEbMje4bFTZOHRFIkFtR1eLwWt6AEjEkybTi4qd.D2XP.DMmQ2c0W';
BEGIN
    SELECT ma_chi_nhanh INTO branch_id FROM public.chinhanh
    WHERE ten_chi_nhanh = '[MOCK] Phòng khám Mayday' ORDER BY ma_chi_nhanh LIMIT 1;
    IF branch_id IS NULL THEN
        INSERT INTO public.chinhanh (ten_chi_nhanh, dia_chi)
        VALUES ('[MOCK] Phòng khám Mayday', 'Địa chỉ giả lập')
        RETURNING ma_chi_nhanh INTO branch_id;
    END IF;

    FOR account_seed IN
        SELECT * FROM (VALUES
            ('0900009101', '[MOCK] Bệnh nhân A', 'patient', DATE '1995-06-15', 'Nu'),
            ('0900009102', '[MOCK] Bệnh nhân B', 'patient', DATE '1987-03-24', 'Nam'),
            ('0900009201', '[MOCK] Bác sĩ A', 'doctor', DATE '1984-08-21', 'Nu'),
            ('0900009202', '[MOCK] Bác sĩ B', 'doctor', DATE '1989-11-12', 'Nam')
        ) AS x(phone, full_name, role_name, birth_date, gender)
    LOOP
        SELECT a.ma_nguoi INTO person_id
        FROM public.taikhoan a JOIN public.nguoi n USING (ma_nguoi)
        JOIN public.vaitro v USING (ma_vai_tro)
        WHERE a.ten_dang_nhap = account_seed.phone
          AND n.ho_ten = account_seed.full_name AND v.ten_vai_tro = account_seed.role_name;
        IF person_id IS NOT NULL THEN
            CONTINUE;
        END IF;
        IF EXISTS (SELECT 1 FROM public.taikhoan WHERE ten_dang_nhap = account_seed.phone) THEN
            RAISE EXCEPTION 'Số % đã thuộc tài khoản khác', account_seed.phone;
        END IF;

        INSERT INTO public.nguoi (ho_ten, so_dien_thoai, ngay_sinh, gioi_tinh, dia_chi_tinh_tp)
        VALUES (account_seed.full_name, account_seed.phone, account_seed.birth_date, account_seed.gender, 'Hà Nội')
        RETURNING ma_nguoi INTO person_id;

        IF account_seed.role_name = 'patient' THEN
            INSERT INTO public.benhnhan (ma_benh_nhan, nghe_nghiep) VALUES (person_id, 'Khac');
        ELSE
            INSERT INTO public.nhanvien (ma_nhan_vien, ma_chi_nhanh) VALUES (person_id, branch_id);
        END IF;

        INSERT INTO public.taikhoan (ma_nguoi, ma_vai_tro, ten_dang_nhap, mat_khau_ma_hoa)
        SELECT person_id, ma_vai_tro, account_seed.phone, mock_password_hash
        FROM public.vaitro WHERE ten_vai_tro = account_seed.role_name;
    END LOOP;

    IF NOT EXISTS (SELECT 1 FROM public.maubieu WHERE loai_mau = 'PHAN_LOAI' AND trang_thai = 'DANG_DUNG') THEN
        INSERT INTO public.maubieu (ma_code, loai_mau, ten_mau)
        VALUES ('MOCK_PHAN_LOAI', 'PHAN_LOAI', '[MOCK] Phiếu sàng lọc phân loại')
        RETURNING ma_mau INTO template_id;
        INSERT INTO public.phanmau (ma_mau, tieu_de, thu_tu, nguoi_tra_loi)
        VALUES (template_id, 'Sàng lọc', 1, 'BENH_NHAN') RETURNING ma_phan INTO section_id;
        INSERT INTO public.cauhoi (ma_mau, ma_phan, ma_code, noi_dung, loai_cau_hoi, thu_tu, bat_buoc)
        VALUES (template_id, section_id, 'THOI_GIAN_BENH_TUAN', 'Triệu chứng đã kéo dài bao nhiêu tuần?', 'SO', 1, true),
               (template_id, section_id, 'HAS_PRIOR_EPISODES', 'Bạn đã từng có đợt tương tự chưa?', 'CO_KHONG', 2, false);
        PERFORM public.fn_phat_hanh_mau(template_id);
    END IF;

    IF NOT EXISTS (SELECT 1 FROM public.maubieu WHERE loai_mau = 'TU_KHAI_TRUOC_KHAM'
                   AND ma_code = 'TU_KHAI_TRUOC_KHAM' AND trang_thai = 'DANG_DUNG') THEN
        INSERT INTO public.maubieu (ma_code, loai_mau, ten_mau)
        VALUES ('TU_KHAI_TRUOC_KHAM', 'TU_KHAI_TRUOC_KHAM', '[MOCK] Phiếu tự khai trước khám')
        RETURNING ma_mau INTO template_id;
        INSERT INTO public.phanmau (ma_mau, tieu_de, thu_tu, nguoi_tra_loi)
        VALUES (template_id, 'Thông tin bệnh nhân tự khai', 1, 'BENH_NHAN') RETURNING ma_phan INTO section_id;
        INSERT INTO public.cauhoi (ma_mau, ma_phan, ma_code, noi_dung, loai_cau_hoi, thu_tu, bat_buoc)
        VALUES (template_id, section_id, 'LY_DO_KHAM', 'Bạn đến khám vì lý do gì?', 'CHU', 1, true),
               (template_id, section_id, 'GHI_CHU_TRUOC_KHAM', 'Bạn muốn trao đổi thêm điều gì?', 'CHU', 2, false);
        PERFORM public.fn_phat_hanh_mau(template_id);
    END IF;

    FOR record_seed IN
        SELECT p.ma_nguoi AS patient_id, d.ma_nguoi AS doctor_id, x.*
        FROM (VALUES
            ('0900009101', '0900009201', 'CAP', 'pending',     TIMESTAMPTZ '2026-12-14 09:00+07', 1),
            ('0900009101', '0900009201', 'CAP', 'in_progress', TIMESTAMPTZ '2026-12-10 09:00+07', 1),
            ('0900009101', '0900009201', 'MAN', 'completed',   TIMESTAMPTZ '2026-11-16 09:00+07', 2),
            ('0900009102', '0900009202', 'CAP', 'completed',   TIMESTAMPTZ '2026-12-03 09:00+07', 1)
        ) AS x(patient_phone, doctor_phone, record_type, record_status, first_visit, visit_count)
        JOIN public.taikhoan p ON p.ten_dang_nhap = x.patient_phone
        JOIN public.taikhoan d ON d.ten_dang_nhap = x.doctor_phone
    LOOP
        IF EXISTS (
            SELECT 1 FROM public.hosobenhan WHERE ma_benh_nhan = record_seed.patient_id
                AND thoi_diem_kham_lan_dau = record_seed.first_visit AND loai_benh_an = record_seed.record_type
        ) THEN
            CONTINUE;
        END IF;

        INSERT INTO public.hosobenhan (ma_benh_nhan, loai_benh_an, trang_thai, thoi_diem_kham_lan_dau)
        VALUES (record_seed.patient_id, record_seed.record_type, record_seed.record_status, record_seed.first_visit)
        RETURNING ma_ho_so INTO record_id;

        IF record_seed.record_type = 'CAP' THEN
            INSERT INTO public.benhanmaydaycap (ma_ho_so, cd_may_day_cap_thong_thuong) VALUES (record_id, true);
            INSERT INTO public.tinhtrangnhiemtrung (ma_ho_so, ho_hap_ho) VALUES (record_id, false);
        ELSE
            INSERT INTO public.benhanmaydayman (ma_ho_so, chan_doan_chinh) VALUES (record_id, 'CSU');
            INSERT INTO public.benhsucacdotbenhtruoc (ma_ho_so, so_dot_truoc) VALUES (record_id, 2);
            INSERT INTO public.tiensubanthan (ma_ho_so, tien_su_di_ung) VALUES (record_id, false);
        END IF;

        FOR visit_number IN 1..record_seed.visit_count LOOP
            INSERT INTO public.phienkham (ma_ho_so, ma_bac_si, loai_benh_an, ngay_kham, lan_kham_thu, tom_tat_buoi_kham)
            VALUES (record_id, record_seed.doctor_id, record_seed.record_type,
                    (record_seed.first_visit AT TIME ZONE 'Asia/Ho_Chi_Minh')::date + (visit_number - 1) * 14,
                    visit_number, '[MOCK] Phiên khám mẫu ' || visit_number)
            RETURNING ma_phien_kham INTO visit_id;

            IF record_seed.record_type = 'CAP' THEN
                INSERT INTO public.phienkhamcap (ma_phien_kham, trieu_chung_da, co_san_phu)
                VALUES (visit_id, '[MOCK] Sẩn phù và ngứa', true);
            ELSE
                INSERT INTO public.phienkhamman (ma_phien_kham, hien_tai_co_san_phu) VALUES (visit_id, visit_number = 1);
            END IF;
        END LOOP;
    END LOOP;
END;
$$;

COMMIT;
