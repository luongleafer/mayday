BEGIN;

INSERT INTO public.danhmucloaimau (ma_loai_mau, ten_loai)
VALUES ('TU_KHAI_TRUOC_KHAM', 'Phiếu tự khai trước khám')
ON CONFLICT (ma_loai_mau) DO NOTHING;

DO $$
DECLARE
    template_id bigint;
    section_id bigint;
BEGIN
    IF EXISTS (SELECT 1 FROM public.maubieu WHERE ma_code = 'TU_KHAI_TRUOC_KHAM') THEN
        RETURN;
    END IF;

    INSERT INTO public.maubieu (ma_code, loai_mau, ten_mau)
    VALUES ('TU_KHAI_TRUOC_KHAM', 'TU_KHAI_TRUOC_KHAM', 'Phiếu tự khai trước khám')
    ON CONFLICT (ma_code, phien_ban) DO NOTHING
    RETURNING ma_mau INTO template_id;
    IF template_id IS NULL THEN
        RETURN;
    END IF;

    INSERT INTO public.phanmau (ma_mau, tieu_de, thu_tu, nguoi_tra_loi)
    VALUES (template_id, 'Thông tin bệnh nhân tự khai', 1, 'BENH_NHAN')
    RETURNING ma_phan INTO section_id;

    INSERT INTO public.cauhoi (ma_mau, ma_phan, ma_code, noi_dung, loai_cau_hoi, thu_tu, bat_buoc)
    VALUES
        (template_id, section_id, 'LY_DO_KHAM', 'Bạn đến khám vì lý do gì?', 'CHU', 1, true),
        (template_id, section_id, 'GHI_CHU_TRUOC_KHAM', 'Bạn muốn trao đổi thêm điều gì với bác sĩ?', 'CHU', 2, false);

    PERFORM public.fn_phat_hanh_mau(template_id);
END;
$$;

COMMIT;
