-- lab requests and prescription migration

begin;

alter table donthuoc 
add column if not exists ma_bac_si bigint not null;

alter table donthuoc
add constraint fk_don_thuoc_bac_si
foreign key (ma_bac_si) references nhanvien(ma_nhan_vien) on delete restrict;

alter table chitietdonthuoc 
add column if not exists tan_suat varchar(100);

alter table chitietdonthuoc 
add column if not exists huong_dan_su_dung text;

-- 3. Bảng yêu cầu xét nghiệm cận lâm sàng (Header)
CREATE TABLE IF NOT EXISTS phieuyeucauxetnghiem (
    ma_phieu_xet_nghiem bigserial PRIMARY KEY,
    ma_ho_so bigint NOT NULL,
    ma_bac_si bigint NOT NULL,
    trang_thai character varying(50) DEFAULT 'pending' NOT NULL,
    ghi_chu text,
    thoi_diem_tao timestamptz DEFAULT CURRENT_TIMESTAMP NOT NULL,
    thoi_diem_cap_nhat timestamptz DEFAULT CURRENT_TIMESTAMP NOT NULL,
    CONSTRAINT fk_phieuyeucauxn_medical_record 
        FOREIGN KEY (ma_ho_so) REFERENCES hosobenhan(ma_ho_so) ON DELETE RESTRICT,
    CONSTRAINT fk_phieuyeucauxn_doctor 
        FOREIGN KEY (ma_bac_si) REFERENCES nhanvien(ma_nhan_vien) ON DELETE RESTRICT,
    CONSTRAINT ck_phieuyeucauxn_status 
        CHECK (trang_thai::text = ANY (ARRAY['pending'::text, 'in_progress'::text, 'completed'::text, 'cancelled'::text]))
);

CREATE INDEX IF NOT EXISTS idx_phieuyeucauxn_record ON public.phieuyeucauxetnghiem(ma_ho_so);
CREATE INDEX IF NOT EXISTS idx_phieuyeucauxn_doctor ON public.phieuyeucauxetnghiem(ma_bac_si);

-- 4. Bảng chi tiết các mục chỉ định xét nghiệm (Items)
CREATE TABLE IF NOT EXISTS chitietphieuxetnghiem (
    ma_chi_tiet_xn bigserial PRIMARY KEY,
    ma_phieu_xet_nghiem bigint NOT NULL,
    ten_xet_nghiem character varying(255) NOT NULL,
    mo_ta_yeu_cau text,
    thoi_diem_tao timestamp with time zone DEFAULT CURRENT_TIMESTAMP NOT NULL,
    CONSTRAINT fk_chitietphieuxn_parent 
        FOREIGN KEY (ma_phieu_xet_nghiem) REFERENCES phieuyeucauxetnghiem(ma_phieu_xet_nghiem) ON DELETE CASCADE,
    CONSTRAINT ck_chitietphieuxn_name CHECK (btrim(ten_xet_nghiem::text) <> ''::text)
);

CREATE TABLE IF NOT EXISTS ketquaxetnghiem (
    ma_ket_qua_xn bigserial PRIMARY KEY,
    ma_chi_tiet_xn bigint NOT NULL,
    gia_tri_ket_qua text,
    bac_si_ket_luan bigint,
    ghi_chu_ket_qua text,
    thoi_diem_tao timestamp with time zone DEFAULT CURRENT_TIMESTAMP NOT NULL,
    thoi_diem_cap_nhat timestamp with time zone DEFAULT CURRENT_TIMESTAMP NOT NULL,
    CONSTRAINT fk_ketquaxn_item 
        FOREIGN KEY (ma_chi_tiet_xn) REFERENCES chitietphieuxetnghiem(ma_chi_tiet_xn) ON DELETE CASCADE,
    CONSTRAINT fk_ketquaxn_doctor 
        FOREIGN KEY (bac_si_ket_luan) REFERENCES nhanvien(ma_nhan_vien) ON DELETE SET NULL
);

CREATE INDEX IF NOT EXISTS idx_ketquaxn_item ON public.ketquaxetnghiem(ma_chi_tiet_xn);


commit;