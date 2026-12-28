CREATE TEMP TABLE seed_record ON COMMIT DROP AS
WITH source AS (
    SELECT p.n AS patient_no, p.ma_nguoi AS patient_id, d.ma_nguoi AS doctor_id,
           staff.ma_phong_kham AS room_id, r.n AS scenario,
           CASE WHEN r.n = 3 OR (r.n <= 2 AND p.n % 3 = 0) THEN 'MAN' ELSE 'CAP' END AS type,
           CASE r.n WHEN 1 THEN CASE WHEN p.n % 7 = 0 THEN 'draft' ELSE 'pending' END
                    WHEN 2 THEN 'in_progress'
                    ELSE CASE WHEN p.n % 11 = 0 THEN 'cancelled' ELSE 'completed' END END AS status,
           current_date - 20 * (r.n - 1) - (p.n % 12) AS first_visit
    FROM seed_account p CROSS JOIN generate_series(1, 4) AS r(n)
    JOIN seed_account d ON d.role IN ('doctor','bac_si') AND d.n = 1 + (p.n - 1) % 15
    JOIN public.nhanvien staff ON staff.ma_nhan_vien = d.ma_nguoi
    WHERE p.role = 'patient' AND p.n <= 160
), inserted AS (
    INSERT INTO public.hosobenhan (ma_benh_nhan, loai_benh_an, trang_thai, thoi_diem_kham_lan_dau,
                                   thoi_gian_khoi_phat_tuan, chan_doan_ban_dau_phong_kham)
    SELECT patient_id, type, status,
           (first_visit + time '08:00') AT TIME ZONE 'Asia/Ho_Chi_Minh',
           CASE WHEN type = 'MAN' THEN 8 + patient_no % 24 ELSE 1 + patient_no % 4 END,
           CASE WHEN status IN ('in_progress','completed') THEN '[MOCKFULL] Hồ sơ giả lập' END
    FROM source
    RETURNING ma_ho_so, ma_benh_nhan, thoi_diem_kham_lan_dau
)
SELECT s.*, i.ma_ho_so
FROM source s JOIN inserted i ON i.ma_benh_nhan = s.patient_id
    AND i.thoi_diem_kham_lan_dau = (s.first_visit + time '08:00') AT TIME ZONE 'Asia/Ho_Chi_Minh';

INSERT INTO public.benhanmaydaycap (ma_ho_so, cd_may_day_cap_thong_thuong, nhap_vien)
SELECT ma_ho_so, true, patient_no % 12 = 0 FROM seed_record WHERE type = 'CAP';
INSERT INTO public.tinhtrangnhiemtrung (ma_ho_so, ho_hap_ho, ho_hap_so_mui)
SELECT ma_ho_so, patient_no % 7 = 0, patient_no % 5 = 0 FROM seed_record WHERE type = 'CAP';
INSERT INTO public.hoancanhkhoiphatdiung (ma_ho_so, thuoc_tung_bi)
SELECT ma_ho_so, false FROM seed_record WHERE type = 'CAP';

INSERT INTO public.benhanmaydayman (ma_ho_so, chan_doan_chinh, bieu_hien_qua_trinh_benh)
SELECT ma_ho_so, CASE WHEN patient_no % 5 = 0 THEN 'CIndU' ELSE 'CSU' END,
       CASE WHEN patient_no % 4 = 0 THEN 'San phu + phu mach' ELSE 'Chi san phu' END
FROM seed_record WHERE type = 'MAN';
INSERT INTO public.benhsucacdotbenhtruoc (ma_ho_so, tung_co_dot_tuong_tu, so_dot_truoc)
SELECT ma_ho_so, true, 1 + patient_no % 9 FROM seed_record WHERE type = 'MAN';
INSERT INTO public.tiensubanthan (ma_ho_so, tien_su_di_ung)
SELECT ma_ho_so, false FROM seed_record WHERE type = 'MAN';

CREATE TEMP TABLE seed_visit ON COMMIT DROP AS
WITH inserted AS (
    INSERT INTO public.phienkham (ma_ho_so, ma_bac_si, ma_phong_kham, loai_benh_an, loai_phien_kham,
                                  ngay_kham, lan_kham_thu, ngay_hen_tai_kham, tom_tat_buoi_kham, dan_do)
    SELECT r.ma_ho_so, r.doctor_id, r.room_id, r.type, r.type, r.first_visit + (g.n - 1) * 7,
           g.n, r.first_visit + g.n * 7,
           format('[MOCKFULL] Lần khám %s, kịch bản %s', g.n, r.scenario),
           CASE WHEN r.status = 'completed' THEN '[MOCKFULL] Theo dõi và hẹn tái khám' END
    FROM seed_record r CROSS JOIN generate_series(1, 2) AS g(n)
    WHERE r.status IN ('in_progress','completed')
    RETURNING ma_phien_kham, ma_ho_so, lan_kham_thu, ngay_kham
)
SELECT r.*, i.ma_phien_kham, i.lan_kham_thu, i.ngay_kham FROM inserted i JOIN seed_record r USING (ma_ho_so);

INSERT INTO public.phienkhamcap (ma_phien_kham, trieu_chung_da, co_san_phu, so_lan_non)
SELECT ma_phien_kham, format('[MOCKFULL] Biểu hiện lần %s', lan_kham_thu), true, patient_no % 3
FROM seed_visit WHERE type = 'CAP';
INSERT INTO public.phienkhamman (ma_phien_kham, hien_tai_co_san_phu, vi_tri_san_phu)
SELECT ma_phien_kham, patient_no % 3 <> 0, (ARRAY['Cẳng tay','Cẳng chân','Thân mình'])[1 + patient_no % 3]
FROM seed_visit WHERE type = 'MAN';

CREATE TEMP TABLE seed_custom_form (
    ma_phieu bigint PRIMARY KEY, patient_id bigint, ma_phien_kham bigint, ma_mau bigint
) ON COMMIT DROP;

DO $$
DECLARE
    item record;
    clinical_doctor bigint;
    template_id bigint;
    section_id bigint;
    record_id bigint;
    visit_id bigint;
    response_id bigint;
    visit_no integer;
    visit_total integer;
BEGIN
    -- Một mẫu riêng, một mẫu công khai, một mẫu nháp và một mẫu đã ngừng dùng.
    FOR item IN SELECT n, ma_nguoi FROM seed_account WHERE role = 'bac_si' ORDER BY n LOOP
        PERFORM set_config('mayday.ma_nguoi', item.ma_nguoi::text, true);
        INSERT INTO public.maubieu (ma_code, loai_mau, ten_mau, ma_nguoi_tao, pham_vi_chia_se)
        VALUES ('MOCKFULL_CLINICAL_' || item.n, 'BENH_AN',
                format('[MOCKFULL] Khám theo mẫu %s', item.n), item.ma_nguoi,
                CASE WHEN item.n % 2 = 0 THEN 'CONG_KHAI' ELSE 'RIENG_TU' END)
        RETURNING ma_mau INTO template_id;

        INSERT INTO public.phanmau (ma_mau, tieu_de, thu_tu, nguoi_tra_loi)
        VALUES (template_id, 'Khám và đánh giá', 1, 'BAC_SI') RETURNING ma_phan INTO section_id;
        INSERT INTO public.cauhoi (ma_mau, ma_phan, ma_code, noi_dung, loai_cau_hoi, thu_tu, bat_buoc)
        SELECT template_id, section_id, q.code, q.label, q.type, q.n, q.n = 1
        FROM (VALUES (1,'NOTE','Nhận xét phiên khám','CHU'),
                     (2,'SCORE','Điểm ghi nhận','SO'), (3,'DATE','Ngày ghi nhận','NGAY'),
                     (4,'RELIEF','Có cải thiện?','CO_KHONG'), (5,'LEVEL','Mức độ','CHON_MOT'),
                     (6,'AREAS','Vị trí ghi nhận','CHON_NHIEU')) AS q(n,code,label,type);
        INSERT INTO public.luachon (ma_cau_hoi, loai_cau_hoi, ma_code, noi_dung, thu_tu)
        SELECT q.ma_cau_hoi, q.loai_cau_hoi, o.code, o.label, o.n
        FROM public.cauhoi q JOIN (VALUES
            ('LEVEL',1,'LOW','Nhẹ'), ('LEVEL',2,'HIGH','Nặng'),
            ('AREAS',1,'ARM','Tay'), ('AREAS',2,'LEG','Chân'), ('AREAS',3,'BODY','Thân mình')
        ) AS o(question_code,n,code,label) ON o.question_code = q.ma_code
        WHERE q.ma_mau = template_id;

        IF item.n <> 3 THEN
            PERFORM public.fn_phat_hanh_mau(template_id);
        END IF;
        IF item.n = 4 THEN
            UPDATE public.maubieu SET trang_thai = 'NGUNG_DUNG' WHERE ma_mau = template_id;
        END IF;
    END LOOP;

    FOR item IN
        SELECT p.n, p.ma_nguoi, d.ma_nguoi AS doctor_id, m.ma_mau
        FROM seed_account p
        JOIN seed_account d ON d.role = 'bac_si' AND d.n = 1 + p.n % 2
        JOIN public.maubieu m ON m.ma_code = 'MOCKFULL_CLINICAL_' || d.n
        WHERE p.role = 'patient' AND p.n <= 30
        ORDER BY p.n
    LOOP
        clinical_doctor := item.doctor_id;
        PERFORM set_config('mayday.ma_nguoi', clinical_doctor::text, true);
        INSERT INTO public.hosobenhan (ma_benh_nhan, loai_benh_an, trang_thai, ma_mau_ban_dau, thoi_diem_kham_lan_dau)
        VALUES (item.ma_nguoi, 'TUY_CHINH',
                CASE WHEN item.n % 5 = 0 THEN 'pending' WHEN item.n % 3 = 0 THEN 'completed' ELSE 'in_progress' END,
                item.ma_mau, (current_date - 14 + time '09:00') AT TIME ZONE 'Asia/Ho_Chi_Minh')
        RETURNING ma_ho_so INTO record_id;
        visit_total := CASE WHEN item.n % 5 = 0 THEN 0 ELSE 2 END;
        FOR visit_no IN 1..visit_total LOOP
            INSERT INTO public.phienkham (ma_ho_so, ma_bac_si, loai_benh_an, ngay_kham,
                                          lan_kham_thu, loai_phien_kham, ma_mau, tom_tat_buoi_kham)
            VALUES (record_id, clinical_doctor, 'TUY_CHINH', current_date - 14 + (visit_no - 1) * 7,
                    visit_no, 'TUY_CHINH', item.ma_mau, '[MOCKFULL] Phiên khám theo mẫu')
            RETURNING ma_phien_kham INTO visit_id;
            INSERT INTO public.phieutraloi (ma_mau, ma_benh_nhan, ma_ho_so, ma_nguoi_tra_loi, ma_phien_kham)
            VALUES (item.ma_mau, item.ma_nguoi, record_id, clinical_doctor, visit_id)
            RETURNING ma_phieu INTO response_id;
            PERFORM public.fn_luu_cau_tra_loi(response_id, jsonb_build_object(
                'NOTE', format('[MOCKFULL] Phiên %s của ca %s', visit_no, item.n),
                'SCORE', (item.n + visit_no) % 11, 'DATE', current_date - 7,
                'RELIEF', visit_no = 2, 'LEVEL', CASE WHEN item.n % 4 = 0 THEN 'HIGH' ELSE 'LOW' END,
                'AREAS', jsonb_build_array('ARM', CASE WHEN visit_no = 1 THEN 'LEG' ELSE 'BODY' END)));
            IF visit_no = 1 OR item.n % 3 = 0 THEN
                PERFORM public.fn_nop_phieu(response_id);
            END IF;
            INSERT INTO seed_custom_form VALUES (response_id, item.ma_nguoi, visit_id, item.ma_mau);
        END LOOP;
    END LOOP;

    SELECT ma_mau INTO template_id FROM public.maubieu
    WHERE ma_code = 'TU_KHAI_TRUOC_KHAM' AND loai_mau = 'TU_KHAI_TRUOC_KHAM' AND trang_thai = 'DANG_DUNG';
    IF EXISTS (SELECT 1 FROM public.cauhoi WHERE ma_mau = template_id AND ma_code = 'LY_DO_KHAM' AND loai_cau_hoi = 'CHU') THEN
        FOR item IN SELECT * FROM seed_record WHERE scenario = 1 AND patient_no % 3 <> 0 LOOP
            INSERT INTO public.phieutraloi (ma_mau, ma_benh_nhan, ma_ho_so, ma_nguoi_tra_loi)
            VALUES (template_id, item.patient_id, item.ma_ho_so, item.patient_id) RETURNING ma_phieu INTO response_id;
            PERFORM public.fn_luu_cau_tra_loi(response_id, jsonb_build_object(
                'LY_DO_KHAM', format('[MOCKFULL] Lý do đến khám của ca %s', item.patient_no)));
        END LOOP;
    END IF;

    IF EXISTS (SELECT 1 FROM public.maubieu WHERE ma_code = 'MOCK_PHAN_LOAI'
               AND loai_mau = 'PHAN_LOAI' AND trang_thai = 'DANG_DUNG') THEN
        FOR item IN SELECT * FROM seed_record WHERE scenario = 1 AND patient_no % 2 = 0 LOOP
            response_id := public.fn_tao_phieu_phan_loai(item.patient_id, item.patient_id);
            PERFORM public.fn_luu_cau_tra_loi(response_id, jsonb_build_object(
                'THOI_GIAN_BENH_TUAN', CASE WHEN item.type = 'MAN' THEN 8 ELSE 2 END,
                'HAS_PRIOR_EPISODES', item.type = 'MAN'));
            PERFORM public.fn_nop_phieu_phan_loai(response_id, item.type, 'legacy-v1');
            IF item.patient_no % 4 = 0 THEN
                UPDATE public.phieutraloi SET ma_ho_so = item.ma_ho_so WHERE ma_phieu = response_id;
            END IF;
        END LOOP;
    END IF;
END;
$$;
