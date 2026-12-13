-- Migration V1.2: Bổ sung Đơn thuốc & Phiếu yêu cầu xét nghiệm (Slide 7)
-- Bám theo schema chung trong ngminhan/mayday-database (New_restructured.sql / final_restructured.sql).
-- Lưu ý: project chưa dùng Flyway; script này được nhóm DB chạy thủ công.
BEGIN;

-- 1. Đơn thuốc: bổ sung bác sĩ kê đơn.
-- Bảng public.donthuoc và public.chitietdonthuoc đã tồn tại trong schema chung,
-- nên không tạo lại và không thêm các cột không có trong schema.
ALTER TABLE public.donthuoc
    ADD COLUMN IF NOT EXISTS ma_bac_si BIGINT;

-- Backfill bác sĩ từ phiên khám nếu bảng donthuoc có cột ma_phien_kham.
DO $$
BEGIN
    IF EXISTS (
        SELECT 1
        FROM information_schema.columns
        WHERE table_schema = 'public'
          AND table_name = 'donthuoc'
          AND column_name = 'ma_phien_kham'
    ) THEN
        EXECUTE '
            UPDATE public.donthuoc d
            SET ma_bac_si = p.ma_bac_si
            FROM public.phienkham p
            WHERE d.ma_bac_si IS NULL
              AND d.ma_phien_kham = p.ma_phien_kham
        ';
    END IF;
END $$;

DO $$
BEGIN
    IF NOT EXISTS (
        SELECT 1 FROM pg_constraint WHERE conname = 'fk_donthuoc_bacsi'
    ) THEN
        ALTER TABLE public.donthuoc
            ADD CONSTRAINT fk_donthuoc_bacsi
            FOREIGN KEY (ma_bac_si) REFERENCES public.nhanvien (ma_nhan_vien)
            ON DELETE RESTRICT;
    END IF;

    -- Chỉ đặt NOT NULL khi dữ liệu cũ đã được backfill đầy đủ.
    IF NOT EXISTS (SELECT 1 FROM public.donthuoc WHERE ma_bac_si IS NULL) THEN
        ALTER TABLE public.donthuoc ALTER COLUMN ma_bac_si SET NOT NULL;
    ELSE
        RAISE NOTICE 'donthuoc.ma_bac_si còn NULL; cần backfill trước khi đặt NOT NULL.';
    END IF;
END $$;

CREATE INDEX IF NOT EXISTS idx_donthuoc_ma_ho_so ON public.donthuoc (ma_ho_so);
CREATE INDEX IF NOT EXISTS idx_donthuoc_ma_bac_si ON public.donthuoc (ma_bac_si);

-- 2. Phiếu yêu cầu xét nghiệm (Header).
CREATE TABLE IF NOT EXISTS public.phieuyeucauxetnghiem (
    ma_phieu_xet_nghiem  BIGINT GENERATED ALWAYS AS IDENTITY,
    ma_ho_so             BIGINT NOT NULL,
    ma_bac_si            BIGINT NOT NULL,
    trang_thai           VARCHAR(50) NOT NULL DEFAULT 'PENDING',
    ghi_chu              TEXT,
    thoi_diem_tao        TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    thoi_diem_cap_nhat   TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT pk_phieuyeucauxetnghiem PRIMARY KEY (ma_phieu_xet_nghiem),
    CONSTRAINT fk_phieuyeucauxn_hosobenhan FOREIGN KEY (ma_ho_so)
        REFERENCES public.hosobenhan (ma_ho_so) ON DELETE RESTRICT,
    CONSTRAINT fk_phieuyeucauxn_bacsi FOREIGN KEY (ma_bac_si)
        REFERENCES public.nhanvien (ma_nhan_vien) ON DELETE RESTRICT,
    CONSTRAINT ck_phieuyeucauxn_trangthai CHECK (
        trang_thai IN ('PENDING', 'DANG_XU_LY', 'HOAN_THANH', 'HUY')
    )
);

CREATE INDEX IF NOT EXISTS idx_phieuyeucauxn_ma_ho_so
    ON public.phieuyeucauxetnghiem (ma_ho_so);
CREATE INDEX IF NOT EXISTS idx_phieuyeucauxn_ma_bac_si
    ON public.phieuyeucauxetnghiem (ma_bac_si);

-- 3. Chi tiết các xét nghiệm được chỉ định (Items).
CREATE TABLE IF NOT EXISTS public.chitietphieuxetnghiem (
    ma_chi_tiet_xn       BIGINT GENERATED ALWAYS AS IDENTITY,
    ma_phieu_xet_nghiem  BIGINT NOT NULL,
    ten_xet_nghiem       VARCHAR(255) NOT NULL,
    mo_ta_yeu_cau        TEXT,
    thoi_diem_tao        TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT pk_chitietphieuxetnghiem PRIMARY KEY (ma_chi_tiet_xn),
    CONSTRAINT fk_chitietphieuxn_phieu FOREIGN KEY (ma_phieu_xet_nghiem)
        REFERENCES public.phieuyeucauxetnghiem (ma_phieu_xet_nghiem) ON DELETE CASCADE,
    CONSTRAINT ck_chitietphieuxn_ten CHECK (btrim(ten_xet_nghiem) <> '')
);

CREATE INDEX IF NOT EXISTS idx_chitietphieuxn_ma_phieu
    ON public.chitietphieuxetnghiem (ma_phieu_xet_nghiem);

-- 4. Kết quả xét nghiệm trả về.
CREATE TABLE IF NOT EXISTS public.ketquaxetnghiem (
    ma_ket_qua_xn        BIGINT GENERATED ALWAYS AS IDENTITY,
    ma_chi_tiet_xn       BIGINT NOT NULL,
    gia_tri_ket_qua      TEXT,
    bac_si_ket_luan      BIGINT,
    ghi_chu_ket_qua      TEXT,
    thoi_diem_tao        TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    thoi_diem_cap_nhat   TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT pk_ketquaxetnghiem PRIMARY KEY (ma_ket_qua_xn),
    CONSTRAINT uq_ketquaxn_chi_tiet UNIQUE (ma_chi_tiet_xn),
    CONSTRAINT fk_ketquaxn_chi_tiet FOREIGN KEY (ma_chi_tiet_xn)
        REFERENCES public.chitietphieuxetnghiem (ma_chi_tiet_xn) ON DELETE CASCADE,
    CONSTRAINT fk_ketquaxn_bacsi FOREIGN KEY (bac_si_ket_luan)
        REFERENCES public.nhanvien (ma_nhan_vien) ON DELETE SET NULL
);

CREATE INDEX IF NOT EXISTS idx_ketquaxn_ma_chi_tiet
    ON public.ketquaxetnghiem (ma_chi_tiet_xn);

COMMIT;
