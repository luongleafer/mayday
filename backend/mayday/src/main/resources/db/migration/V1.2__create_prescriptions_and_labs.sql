-- Migration V1.2: Bổ sung các bảng Quản lý Đơn thuốc & Cận lâm sàng theo Slide 7 (Chuẩn hóa tên bảng Tiếng Việt)
BEGIN;

-- 1. Bảng quản lý đơn thuốc (Header)
CREATE TABLE IF NOT EXISTS public.donthuoc (
    ma_don_thuoc bigserial PRIMARY KEY,
    ma_ho_so bigint NOT NULL,
    ma_bac_si bigint NOT NULL,
    ghi_chu_dieu_tri text,
    thoi_diem_tao timestamp with time zone DEFAULT CURRENT_TIMESTAMP NOT NULL,
    thoi_diem_cap_nhat timestamp with time zone DEFAULT CURRENT_TIMESTAMP NOT NULL,
    CONSTRAINT fk_donthuoc_medical_record 
        FOREIGN KEY (ma_ho_so) REFERENCES public.hosobenhan(ma_ho_so) ON DELETE RESTRICT,
    CONSTRAINT fk_donthuoc_created_by 
        FOREIGN KEY (ma_bac_si) REFERENCES public.nguoi(ma_nguoi) ON DELETE RESTRICT
);

ALTER TABLE public.donthuoc ADD COLUMN IF NOT EXISTS ma_bac_si bigint;
DO $$
BEGIN
    IF EXISTS (SELECT 1 FROM information_schema.columns WHERE table_name='donthuoc' AND column_name='ma_phien_kham') THEN
        ALTER TABLE public.donthuoc ALTER COLUMN ma_phien_kham DROP NOT NULL;
    END IF;
    IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'fk_donthuoc_created_by') THEN
        ALTER TABLE public.donthuoc ADD CONSTRAINT fk_donthuoc_created_by 
            FOREIGN KEY (ma_bac_si) REFERENCES public.nguoi(ma_nguoi) ON DELETE RESTRICT;
    END IF;
END $$;

CREATE INDEX IF NOT EXISTS idx_donthuoc_record ON public.donthuoc(ma_ho_so);
CREATE INDEX IF NOT EXISTS idx_donthuoc_doctor ON public.donthuoc(ma_bac_si);

-- 2. Bảng chi tiết các loại thuốc trong đơn (Items)
CREATE TABLE IF NOT EXISTS public.chitietdonthuoc (
    ma_chi_tiet_don_thuoc bigserial PRIMARY KEY,
    ma_don_thuoc bigint NOT NULL,
    ten_thuoc character varying(255),
    lieu_dung character varying(100),
    tan_suat character varying(100),
    thoi_gian_dung character varying(100),
    huong_dan_su_dung text,
    thoi_diem_tao timestamp with time zone DEFAULT CURRENT_TIMESTAMP NOT NULL,
    CONSTRAINT fk_chitietdonthuoc_parent 
        FOREIGN KEY (ma_don_thuoc) REFERENCES public.donthuoc(ma_don_thuoc) ON DELETE CASCADE
);

ALTER TABLE public.chitietdonthuoc ADD COLUMN IF NOT EXISTS ten_thuoc character varying(255);
ALTER TABLE public.chitietdonthuoc ADD COLUMN IF NOT EXISTS tan_suat character varying(100);
ALTER TABLE public.chitietdonthuoc ADD COLUMN IF NOT EXISTS huong_dan_su_dung text;
ALTER TABLE public.chitietdonthuoc DROP CONSTRAINT IF EXISTS ck_ctdt_mot_thuoc;
ALTER TABLE public.chitietdonthuoc DROP CONSTRAINT IF EXISTS ck_ctdt_thoi_gian_dung;
ALTER TABLE public.chitietdonthuoc DROP CONSTRAINT IF EXISTS ck_ctdt_ma_ke_hoach_dieu_tri;
ALTER TABLE public.chitietdonthuoc DROP CONSTRAINT IF EXISTS ck_ctdt_lieu_dung;
ALTER TABLE public.chitietdonthuoc DROP CONSTRAINT IF EXISTS ck_ctdt_ten_thuoc_bo_sung;

CREATE INDEX IF NOT EXISTS idx_chitietdonthuoc_parent ON public.chitietdonthuoc(ma_don_thuoc);

-- 3. Bảng yêu cầu xét nghiệm cận lâm sàng (Header)
CREATE TABLE IF NOT EXISTS public.phieuyeucauxetnghiem (
    ma_phieu_xet_nghiem bigserial PRIMARY KEY,
    ma_ho_so bigint NOT NULL,
    ma_bac_si bigint NOT NULL,
    trang_thai character varying(50) DEFAULT 'pending' NOT NULL,
    ghi_chu text,
    thoi_diem_tao timestamp with time zone DEFAULT CURRENT_TIMESTAMP NOT NULL,
    thoi_diem_cap_nhat timestamp with time zone DEFAULT CURRENT_TIMESTAMP NOT NULL,
    CONSTRAINT fk_phieuyeucauxn_medical_record 
        FOREIGN KEY (ma_ho_so) REFERENCES public.hosobenhan(ma_ho_so) ON DELETE RESTRICT,
    CONSTRAINT fk_phieuyeucauxn_doctor 
        FOREIGN KEY (ma_bac_si) REFERENCES public.nguoi(ma_nguoi) ON DELETE RESTRICT,
    CONSTRAINT ck_phieuyeucauxn_status 
        CHECK (trang_thai::text = ANY (ARRAY['pending'::text, 'in_progress'::text, 'completed'::text, 'cancelled'::text]))
);

CREATE INDEX IF NOT EXISTS idx_phieuyeucauxn_record ON public.phieuyeucauxetnghiem(ma_ho_so);
CREATE INDEX IF NOT EXISTS idx_phieuyeucauxn_doctor ON public.phieuyeucauxetnghiem(ma_bac_si);

-- 4. Bảng chi tiết các mục chỉ định xét nghiệm (Items)
CREATE TABLE IF NOT EXISTS public.chitietphieuxetnghiem (
    ma_chi_tiet_xn bigserial PRIMARY KEY,
    ma_phieu_xet_nghiem bigint NOT NULL,
    ten_xet_nghiem character varying(255) NOT NULL,
    mo_ta text,
    thoi_diem_tao timestamp with time zone DEFAULT CURRENT_TIMESTAMP NOT NULL,
    CONSTRAINT fk_chitietphieuxn_parent 
        FOREIGN KEY (ma_phieu_xet_nghiem) REFERENCES public.phieuyeucauxetnghiem(ma_phieu_xet_nghiem) ON DELETE CASCADE,
    CONSTRAINT ck_chitietphieuxn_name CHECK (btrim(ten_xet_nghiem::text) <> ''::text)
);

CREATE INDEX IF NOT EXISTS idx_chitietphieuxn_parent ON public.chitietphieuxetnghiem(ma_phieu_xet_nghiem);

-- 5. Bảng lưu kết quả xét nghiệm thực tế
CREATE TABLE IF NOT EXISTS public.ketquaxetnghiem (
    ma_ket_qua_xn bigserial PRIMARY KEY,
    ma_chi_tiet_xn bigint NOT NULL,
    gia_tri_ket_qua text,
    bac_si_ket_luan bigint,
    ghi_chu_ket_qua text,
    thoi_diem_tao timestamp with time zone DEFAULT CURRENT_TIMESTAMP NOT NULL,
    thoi_diem_cap_nhat timestamp with time zone DEFAULT CURRENT_TIMESTAMP NOT NULL,
    CONSTRAINT fk_ketquaxn_item 
        FOREIGN KEY (ma_chi_tiet_xn) REFERENCES public.chitietphieuxetnghiem(ma_chi_tiet_xn) ON DELETE CASCADE,
    CONSTRAINT fk_ketquaxn_doctor 
        FOREIGN KEY (bac_si_ket_luan) REFERENCES public.nguoi(ma_nguoi) ON DELETE SET NULL
);

CREATE INDEX IF NOT EXISTS idx_ketquaxn_item ON public.ketquaxetnghiem(ma_chi_tiet_xn);

COMMIT;
