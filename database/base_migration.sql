--
-- PostgreSQL database dump
--



-- Dumped from database version 17.10
-- Dumped by pg_dump version 18.6

-- Started on 2026-10-21 21:22:24 +07

SET statement_timeout = 0;
SET lock_timeout = 0;
SET idle_in_transaction_session_timeout = 0;
SET transaction_timeout = 0;
SET client_encoding = 'UTF8';
SET standard_conforming_strings = on;
SELECT pg_catalog.set_config('search_path', '', false);
SET check_function_bodies = false;
SET xmloption = content;
SET client_min_messages = warning;
SET row_security = off;

--
-- TOC entry 297 (class 1255 OID 17304)
-- Name: fn_cap_nhat_cha_kqcls(); Type: FUNCTION; Schema: public; Owner: -
--

CREATE FUNCTION public.fn_cap_nhat_cha_kqcls() RETURNS trigger
    LANGUAGE plpgsql
    AS $$
BEGIN
    UPDATE public.ketquacanlamsang
    SET thoi_diem_cap_nhat = clock_timestamp()
    WHERE ma_ket_qua_can_lam_sang = NEW.ma_ket_qua_can_lam_sang;
    RETURN NEW;
END;
$$;


--
-- TOC entry 296 (class 1255 OID 17303)
-- Name: fn_cap_nhat_thoi_gian(); Type: FUNCTION; Schema: public; Owner: -
--

CREATE FUNCTION public.fn_cap_nhat_thoi_gian() RETURNS trigger
    LANGUAGE plpgsql
    AS $$
BEGIN
    IF TG_ARGV[0] = 'protect_tao' THEN
        NEW.thoi_diem_tao := OLD.thoi_diem_tao;
    END IF;
    NEW.thoi_diem_cap_nhat := clock_timestamp();
    RETURN NEW;
END;
$$;


SET default_tablespace = '';

SET default_table_access_method = heap;

--
-- TOC entry 292 (class 1259 OID 17221)
-- Name: anhchuptonthuong; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.anhchuptonthuong (
    ma_anh bigint NOT NULL,
    ma_tep_dinh_kem bigint NOT NULL,
    ma_dot_ton_thuong_da bigint,
    ma_vi_tri_ton_thuong bigint,
    thoi_diem_chup timestamp with time zone NOT NULL,
    moc_tien_trien character varying(50),
    diem_ngua_nrs smallint,
    diem_dau_nrs smallint,
    diem_bong_rat_nrs smallint,
    so_luong_not_san integer,
    chi_so_auas_cuc_bo numeric(5,2),
    url_anh character varying(500),
    thoi_diem_tao timestamp with time zone DEFAULT CURRENT_TIMESTAMP NOT NULL,
    thoi_diem_cap_nhat timestamp with time zone DEFAULT CURRENT_TIMESTAMP NOT NULL,
    CONSTRAINT ck_anh_bong_rat_nrs CHECK (((diem_bong_rat_nrs >= 0) AND (diem_bong_rat_nrs <= 10))),
    CONSTRAINT ck_anh_dau_nrs CHECK (((diem_dau_nrs >= 0) AND (diem_dau_nrs <= 10))),
    CONSTRAINT ck_anh_ngua_nrs CHECK (((diem_ngua_nrs >= 0) AND (diem_ngua_nrs <= 10))),
    CONSTRAINT ck_anh_so_luong CHECK ((so_luong_not_san >= 0)),
    CONSTRAINT ck_anh_vitri_can_dot CHECK (((ma_vi_tri_ton_thuong IS NULL) OR (ma_dot_ton_thuong_da IS NOT NULL)))
);


--
-- TOC entry 4294 (class 0 OID 0)
-- Dependencies: 292
-- Name: TABLE anhchuptonthuong; Type: COMMENT; Schema: public; Owner: -
--

COMMENT ON TABLE public.anhchuptonthuong IS 'Ảnh chụp tổn thương liên kết với tệp đính kèm.';


--
-- TOC entry 291 (class 1259 OID 17220)
-- Name: anhchuptonthuong_ma_anh_seq; Type: SEQUENCE; Schema: public; Owner: -
--

ALTER TABLE public.anhchuptonthuong ALTER COLUMN ma_anh ADD GENERATED ALWAYS AS IDENTITY (
    SEQUENCE NAME public.anhchuptonthuong_ma_anh_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1
);


--
-- TOC entry 238 (class 1259 OID 16617)
-- Name: benhanmaydaycap; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.benhanmaydaycap (
    ma_ho_so bigint NOT NULL,
    loai_benh_an text GENERATED ALWAYS AS ('CAP'::text) STORED,
    nhap_vien boolean,
    cd_soc_phan_ve boolean,
    cd_phan_ve boolean,
    cd_may_day_cap_nang boolean,
    cd_may_day_cap_thong_thuong boolean,
    tien_su_benh_nen_da text,
    tien_su_benh_nen_ho_hap text,
    tien_su_benh_nen_tuan_hoan text,
    tien_su_benh_tim_mach_ghi_ro text,
    tien_su_benh_tieu_hoa_man_tinh_ghi_ro text,
    tien_su_benh_nen_tieu_hoa text,
    nhom_yeu_to_nghi_ngo text,
    co_nghi_ngo_dot_nay boolean,
    ten_yeu_to_nghi_ngo text,
    loai_tien_su text,
    da_tung_phan_ung_truoc_day boolean,
    thoi_gian_tiep_xuc_den_khoi_phat interval,
    thoi_gian_keo_dai_tb interval,
    dot_gan_nhat_cach interval,
    tien_su_phan_ve_ghi_ro text,
    tien_su_di_ung_ghi_ro text,
    da_dieu_tri_benh_dot_nay boolean,
    tuoi_lan_dau_bi_benh integer,
    so_lan_may_day_cap_truoc integer,
    thoi_diem_cap_nhat timestamp with time zone DEFAULT CURRENT_TIMESTAMP NOT NULL,
    benh_phu text,
    CONSTRAINT ck_benhanmaydaycap_dot_gan_nhat CHECK ((dot_gan_nhat_cach >= '00:00:00'::interval)),
    CONSTRAINT ck_benhanmaydaycap_keo_dai CHECK ((thoi_gian_keo_dai_tb >= '00:00:00'::interval)),
    CONSTRAINT ck_benhanmaydaycap_so_lan CHECK ((so_lan_may_day_cap_truoc >= 0)),
    CONSTRAINT ck_benhanmaydaycap_tiep_xuc CHECK ((thoi_gian_tiep_xuc_den_khoi_phat >= '00:00:00'::interval)),
    CONSTRAINT ck_benhanmaydaycap_tuoi CHECK ((tuoi_lan_dau_bi_benh >= 0))
);


--
-- TOC entry 4295 (class 0 OID 0)
-- Dependencies: 238
-- Name: TABLE benhanmaydaycap; Type: COMMENT; Schema: public; Owner: -
--

COMMENT ON TABLE public.benhanmaydaycap IS 'Thông tin chuyên biệt của bệnh án mề đay cấp.';


--
-- TOC entry 239 (class 1259 OID 16636)
-- Name: benhanmaydayman; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.benhanmaydayman (
    ma_ho_so bigint NOT NULL,
    loai_benh_an text GENERATED ALWAYS AS ('MAN'::text) STORED,
    chan_doan_chinh text,
    phan_nhom_csu text,
    chung_da_ve_noi boolean,
    may_day_cholinergic boolean,
    may_day_do_lanh boolean,
    may_day_adrenergic boolean,
    may_day_do_nuoc boolean,
    may_day_do_anh_sang boolean,
    may_day_cam_ung_khac boolean,
    may_day_cam_ung_khac_ghi_ro text,
    bieu_hien_qua_trinh_benh text,
    CONSTRAINT ck_benhanmaydayman_bieu_hien CHECK ((bieu_hien_qua_trinh_benh = ANY (ARRAY['Chi san phu'::text, 'Chi phu mach'::text, 'San phu + phu mach'::text]))),
    CONSTRAINT ck_benhanmaydayman_chan_doan CHECK ((chan_doan_chinh = ANY (ARRAY['CSU'::text, 'CIndU'::text, 'CSU + CIndU'::text, 'Phu mach don thuan'::text]))),
    CONSTRAINT ck_benhanmaydayman_csu CHECK ((phan_nhom_csu = ANY (ARRAY['CSU Type I'::text, 'CSU Type IIb'::text, 'Chong lap Type I + Type IIb'::text, 'Khong xac dinh'::text]))),
    CONSTRAINT ck_detail_may_day_cam_ung_khac CHECK ((((may_day_cam_ung_khac IS TRUE) AND (may_day_cam_ung_khac_ghi_ro IS NOT NULL) AND (btrim(may_day_cam_ung_khac_ghi_ro) <> ''::text)) OR ((NOT (may_day_cam_ung_khac IS TRUE)) AND (may_day_cam_ung_khac_ghi_ro IS NULL))))
);


--
-- TOC entry 4296 (class 0 OID 0)
-- Dependencies: 239
-- Name: TABLE benhanmaydayman; Type: COMMENT; Schema: public; Owner: -
--

COMMENT ON TABLE public.benhanmaydayman IS 'Thông tin chuyên biệt của bệnh án mề đay mạn.';


--
-- TOC entry 229 (class 1259 OID 16488)
-- Name: benhnhan; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.benhnhan (
    ma_benh_nhan bigint NOT NULL,
    ma_his character varying(50),
    nghe_nghiep character varying(40),
    dan_toc character varying(50),
    bhyt_so_the character varying(30),
    bhyt_gia_tri_den date,
    nguoi_nha_ho_ten_dia_chi text,
    nguoi_nha_so_dien_thoai character varying(10),
    CONSTRAINT ck_benh_nhan_bhyt CHECK ((btrim((bhyt_so_the)::text) <> ''::text)),
    CONSTRAINT ck_benh_nhan_ma_his CHECK ((btrim((ma_his)::text) <> ''::text)),
    CONSTRAINT ck_benh_nhan_nghe_nghiep CHECK (((nghe_nghiep)::text = ANY ((ARRAY['Cong nhan'::character varying, 'Nong dan'::character varying, 'Hoc sinh - Sinh vien'::character varying, 'Can bo cong chuc'::character varying, 'Khac'::character varying])::text[]))),
    CONSTRAINT ck_benh_nhan_sdt_nguoi_nha CHECK (((nguoi_nha_so_dien_thoai)::text ~ '^[0-9]{10}$'::text))
);


--
-- TOC entry 4297 (class 0 OID 0)
-- Dependencies: 229
-- Name: TABLE benhnhan; Type: COMMENT; Schema: public; Owner: -
--

COMMENT ON TABLE public.benhnhan IS 'Subtype của Nguoi; ma_benh_nhan đồng thời là PK và FK tới Nguoi.';


--
-- TOC entry 4298 (class 0 OID 0)
-- Dependencies: 229
-- Name: COLUMN benhnhan.ma_his; Type: COMMENT; Schema: public; Owner: -
--

COMMENT ON COLUMN public.benhnhan.ma_his IS 'Mã HIS dạng chuỗi; NULL nếu chưa đồng bộ HIS.';


--
-- TOC entry 249 (class 1259 OID 16754)
-- Name: benhsucacdotbenhtruoc; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.benhsucacdotbenhtruoc (
    ma_tien_su bigint NOT NULL,
    ma_ho_so bigint NOT NULL,
    tung_co_dot_tuong_tu boolean,
    tuoi_khoi_phat smallint,
    so_dot_truoc integer,
    kieu_dien_bien character varying,
    bieu_hien_dot_truoc text,
    da_tung_nhap_vien boolean,
    so_lan_nhap_vien integer,
    thoi_gian_tu_dot_gan_nhat numeric,
    dien_bien_cac_dot_truoc text,
    CONSTRAINT ck_benh_su_so_dot CHECK ((so_dot_truoc >= 0)),
    CONSTRAINT ck_benh_su_so_lan_nhap_vien CHECK ((so_lan_nhap_vien >= 0)),
    CONSTRAINT ck_benh_su_thoi_gian CHECK (((thoi_gian_tu_dot_gan_nhat >= (0)::numeric) AND (thoi_gian_tu_dot_gan_nhat < 'Infinity'::numeric))),
    CONSTRAINT ck_benh_su_tuoi CHECK ((tuoi_khoi_phat >= 0))
);


--
-- TOC entry 4299 (class 0 OID 0)
-- Dependencies: 249
-- Name: TABLE benhsucacdotbenhtruoc; Type: COMMENT; Schema: public; Owner: -
--

COMMENT ON TABLE public.benhsucacdotbenhtruoc IS 'Bản tổng hợp bệnh sử các đợt trước của bệnh án mạn.';


--
-- TOC entry 248 (class 1259 OID 16753)
-- Name: benhsucacdotbenhtruoc_ma_tien_su_seq; Type: SEQUENCE; Schema: public; Owner: -
--

ALTER TABLE public.benhsucacdotbenhtruoc ALTER COLUMN ma_tien_su ADD GENERATED ALWAYS AS IDENTITY (
    SEQUENCE NAME public.benhsucacdotbenhtruoc_ma_tien_su_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1
);


--
-- TOC entry 278 (class 1259 OID 17076)
-- Name: chidanngungthuoc; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.chidanngungthuoc (
    ma_chi_dan_ngung bigint NOT NULL,
    ma_don_thuoc bigint NOT NULL,
    thuoc_can_ngung character varying(255) NOT NULL,
    ngung_tu_ngay date,
    thoi_gian_ngung_ngay integer,
    muc_dich character varying(100),
    muc_dich_khac_ghi_ro character varying(255),
    CONSTRAINT ck_chidan_muc_dich CHECK (((muc_dich IS NULL) OR ((muc_dich)::text = ANY ((ARRAY['Test huyet thanh tu than'::character varying, 'Test kich thich'::character varying, 'Khac'::character varying])::text[])))),
    CONSTRAINT ck_chidan_thoi_gian CHECK ((thoi_gian_ngung_ngay >= 0)),
    CONSTRAINT ck_ngung_mucdich_detail CHECK ((((NOT ((muc_dich)::text IS DISTINCT FROM 'Khac'::text)) AND (muc_dich_khac_ghi_ro IS NOT NULL) AND (btrim((muc_dich_khac_ghi_ro)::text) <> ''::text)) OR ((NOT (NOT ((muc_dich)::text IS DISTINCT FROM 'Khac'::text))) AND (muc_dich_khac_ghi_ro IS NULL))))
);


--
-- TOC entry 4300 (class 0 OID 0)
-- Dependencies: 278
-- Name: TABLE chidanngungthuoc; Type: COMMENT; Schema: public; Owner: -
--

COMMENT ON TABLE public.chidanngungthuoc IS 'Chỉ dẫn ngừng thuốc trước tái khám.';


--
-- TOC entry 277 (class 1259 OID 17075)
-- Name: chidanngungthuoc_ma_chi_dan_ngung_seq; Type: SEQUENCE; Schema: public; Owner: -
--

ALTER TABLE public.chidanngungthuoc ALTER COLUMN ma_chi_dan_ngung ADD GENERATED ALWAYS AS IDENTITY (
    SEQUENCE NAME public.chidanngungthuoc_ma_chi_dan_ngung_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1
);


--
-- TOC entry 218 (class 1259 OID 16407)
-- Name: chinhanh; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.chinhanh (
    ma_chi_nhanh bigint NOT NULL,
    ten_chi_nhanh character varying(150) NOT NULL,
    dia_chi text NOT NULL,
    so_dien_thoai character varying(20),
    trang_thai boolean DEFAULT true NOT NULL,
    CONSTRAINT ck_chi_nhanh_dia_chi CHECK ((btrim(dia_chi) <> ''::text)),
    CONSTRAINT ck_chi_nhanh_sdt CHECK ((btrim((so_dien_thoai)::text) <> ''::text)),
    CONSTRAINT ck_chi_nhanh_ten CHECK ((btrim((ten_chi_nhanh)::text) <> ''::text))
);


--
-- TOC entry 4301 (class 0 OID 0)
-- Dependencies: 218
-- Name: TABLE chinhanh; Type: COMMENT; Schema: public; Owner: -
--

COMMENT ON TABLE public.chinhanh IS 'Chi nhánh phòng khám.';


--
-- TOC entry 217 (class 1259 OID 16406)
-- Name: chinhanh_ma_chi_nhanh_seq; Type: SEQUENCE; Schema: public; Owner: -
--

ALTER TABLE public.chinhanh ALTER COLUMN ma_chi_nhanh ADD GENERATED ALWAYS AS IDENTITY (
    SEQUENCE NAME public.chinhanh_ma_chi_nhanh_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1
);


--
-- TOC entry 276 (class 1259 OID 17057)
-- Name: chitietdonthuoc; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.chitietdonthuoc (
    ma_chi_tiet_don_thuoc bigint NOT NULL,
    ma_don_thuoc bigint NOT NULL,
    ma_thuoc character varying(50),
    ten_thuoc_bo_sung character varying(255),
    lieu_dung character varying(100) NOT NULL,
    thoi_gian_dung character varying(100) NOT NULL,
    ma_ke_hoach_dieu_tri character varying(50),
    thoi_diem_tao timestamp with time zone DEFAULT CURRENT_TIMESTAMP NOT NULL,
    CONSTRAINT ck_ctdt_lieu_dung CHECK ((btrim((lieu_dung)::text) <> ''::text)),
    CONSTRAINT ck_ctdt_ma_ke_hoach_dieu_tri CHECK ((btrim((ma_ke_hoach_dieu_tri)::text) <> ''::text)),
    CONSTRAINT ck_ctdt_mot_thuoc CHECK (((ma_thuoc IS NOT NULL) <> (ten_thuoc_bo_sung IS NOT NULL))),
    CONSTRAINT ck_ctdt_ten_thuoc_bo_sung CHECK ((btrim((ten_thuoc_bo_sung)::text) <> ''::text)),
    CONSTRAINT ck_ctdt_thoi_gian_dung CHECK ((btrim((thoi_gian_dung)::text) <> ''::text))
);


--
-- TOC entry 4302 (class 0 OID 0)
-- Dependencies: 276
-- Name: TABLE chitietdonthuoc; Type: COMMENT; Schema: public; Owner: -
--

COMMENT ON TABLE public.chitietdonthuoc IS 'Chi tiết từng thuốc trong đơn.';


--
-- TOC entry 4303 (class 0 OID 0)
-- Dependencies: 276
-- Name: COLUMN chitietdonthuoc.ma_ke_hoach_dieu_tri; Type: COMMENT; Schema: public; Owner: -
--

COMMENT ON COLUMN public.chitietdonthuoc.ma_ke_hoach_dieu_tri IS 'Mã tham chiếu kế hoạch từ hệ thống ngoài, không phải FK nội bộ; NULL nếu không sử dụng.';


--
-- TOC entry 275 (class 1259 OID 17056)
-- Name: chitietdonthuoc_ma_chi_tiet_don_thuoc_seq; Type: SEQUENCE; Schema: public; Owner: -
--

ALTER TABLE public.chitietdonthuoc ALTER COLUMN ma_chi_tiet_don_thuoc ADD GENERATED ALWAYS AS IDENTITY (
    SEQUENCE NAME public.chitietdonthuoc_ma_chi_tiet_don_thuoc_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1
);


--
-- TOC entry 267 (class 1259 OID 16960)
-- Name: chitietketquanghiemphap; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.chitietketquanghiemphap (
    ma_chi_tiet_ket_qua_nghiem_phap bigint NOT NULL,
    ma_phien_nghiem_phap bigint NOT NULL,
    loai_nghiem_phap bigint NOT NULL,
    ket_qua character varying(12),
    nguong_gia_tri_so numeric(12,4),
    nguong_gia_tri_chu text,
    don_vi_do character varying(30),
    diem_ngua_nrs smallint,
    diem_bong_rat_nrs smallint,
    diem_dau_nrs smallint,
    can_nguyen_khac_ten text,
    la_can_nguyen_khac boolean DEFAULT false NOT NULL,
    CONSTRAINT ck_chi_tiet_kqnp_bong_nrs CHECK (((diem_bong_rat_nrs >= 0) AND (diem_bong_rat_nrs <= 10))),
    CONSTRAINT ck_chi_tiet_kqnp_can_nguyen CHECK ((btrim(can_nguyen_khac_ten) <> ''::text)),
    CONSTRAINT ck_chi_tiet_kqnp_dau_nrs CHECK (((diem_dau_nrs >= 0) AND (diem_dau_nrs <= 10))),
    CONSTRAINT ck_chi_tiet_kqnp_don_vi CHECK ((((nguong_gia_tri_so IS NULL) AND (nguong_gia_tri_chu IS NULL)) OR (don_vi_do IS NOT NULL))),
    CONSTRAINT ck_chi_tiet_kqnp_don_vi_val CHECK ((btrim((don_vi_do)::text) <> ''::text)),
    CONSTRAINT ck_chi_tiet_kqnp_ket_qua CHECK (((ket_qua)::text = ANY ((ARRAY['Duong tinh'::character varying, 'Am tinh'::character varying])::text[]))),
    CONSTRAINT ck_chi_tiet_kqnp_ngua_nrs CHECK (((diem_ngua_nrs >= 0) AND (diem_ngua_nrs <= 10))),
    CONSTRAINT ck_chi_tiet_kqnp_nguong CHECK (((nguong_gia_tri_so IS NULL) OR (nguong_gia_tri_chu IS NULL))),
    CONSTRAINT ck_chi_tiet_kqnp_nguong_chu CHECK ((btrim(nguong_gia_tri_chu) <> ''::text)),
    CONSTRAINT ck_chi_tiet_kqnp_nguong_khong_am CHECK ((((don_vi_do)::text <> ALL ((ARRAY['phut'::character varying, 'kg'::character varying, 'nm'::character varying, 'diem'::character varying])::text[])) OR (nguong_gia_tri_so >= (0)::numeric))),
    CONSTRAINT ck_chi_tiet_kqnp_nguong_so CHECK ((nguong_gia_tri_so < 'Infinity'::numeric)),
    CONSTRAINT ck_kqnp_can_nguyen_detail CHECK ((((la_can_nguyen_khac IS TRUE) AND (can_nguyen_khac_ten IS NOT NULL) AND (btrim(can_nguyen_khac_ten) <> ''::text)) OR ((NOT (la_can_nguyen_khac IS TRUE)) AND (can_nguyen_khac_ten IS NULL))))
);


--
-- TOC entry 4304 (class 0 OID 0)
-- Dependencies: 267
-- Name: TABLE chitietketquanghiemphap; Type: COMMENT; Schema: public; Owner: -
--

COMMENT ON TABLE public.chitietketquanghiemphap IS 'Chi tiết kết quả từng loại nghiệm pháp.';


--
-- TOC entry 4305 (class 0 OID 0)
-- Dependencies: 267
-- Name: COLUMN chitietketquanghiemphap.loai_nghiem_phap; Type: COMMENT; Schema: public; Owner: -
--

COMMENT ON COLUMN public.chitietketquanghiemphap.loai_nghiem_phap IS 'FK tới loainghiemphap.ma_nghiem_phap.';


--
-- TOC entry 4306 (class 0 OID 0)
-- Dependencies: 267
-- Name: COLUMN chitietketquanghiemphap.don_vi_do; Type: COMMENT; Schema: public; Owner: -
--

COMMENT ON COLUMN public.chitietketquanghiemphap.don_vi_do IS 'Quy ước: diem, phut, degC, kg, nm.';


--
-- TOC entry 4307 (class 0 OID 0)
-- Dependencies: 267
-- Name: COLUMN chitietketquanghiemphap.la_can_nguyen_khac; Type: COMMENT; Schema: public; Owner: -
--

COMMENT ON COLUMN public.chitietketquanghiemphap.la_can_nguyen_khac IS 'Phải khớp danh mục loại nghiệm pháp; TRUE bắt buộc can_nguyen_khac_ten.';


--
-- TOC entry 266 (class 1259 OID 16959)
-- Name: chitietketquanghiemphap_ma_chi_tiet_ket_qua_nghiem_phap_seq; Type: SEQUENCE; Schema: public; Owner: -
--

ALTER TABLE public.chitietketquanghiemphap ALTER COLUMN ma_chi_tiet_ket_qua_nghiem_phap ADD GENERATED ALWAYS AS IDENTITY (
    SEQUENCE NAME public.chitietketquanghiemphap_ma_chi_tiet_ket_qua_nghiem_phap_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1
);


--
-- TOC entry 255 (class 1259 OID 16824)
-- Name: chitiettonthuongcaptinh; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.chitiettonthuongcaptinh (
    ma_chi_tiet_ton_thuong_cap_tinh bigint NOT NULL,
    ma_phien_kham bigint NOT NULL,
    dang_ton_thuong character varying,
    dang_ton_thuong_khac text,
    kich_thuoc_max_mm numeric,
    kich_thuoc_min_mm numeric,
    kich_thuoc_dong_deu_mm numeric,
    loai_kich_thuoc character varying,
    thoi_gian_ton_tai_tb numeric,
    dien_bien text,
    so_luong_san_phu integer,
    phu_mach_ben boolean,
    vi_tri text,
    vi_tri_dac_biet_ghi_ro text,
    CONSTRAINT ck_dang_tonthuong_khac CHECK ((((NOT ((dang_ton_thuong)::text IS DISTINCT FROM 'Khac'::text)) AND (dang_ton_thuong_khac IS NOT NULL) AND (btrim(dang_ton_thuong_khac) <> ''::text)) OR ((NOT (NOT ((dang_ton_thuong)::text IS DISTINCT FROM 'Khac'::text))) AND (dang_ton_thuong_khac IS NULL)))),
    CONSTRAINT ck_ton_thuong_cap_kich_thuoc_dong_deu CHECK (((kich_thuoc_dong_deu_mm >= (0)::numeric) AND (kich_thuoc_dong_deu_mm < 'Infinity'::numeric))),
    CONSTRAINT ck_ton_thuong_cap_kich_thuoc_max CHECK (((kich_thuoc_max_mm >= (0)::numeric) AND (kich_thuoc_max_mm < 'Infinity'::numeric))),
    CONSTRAINT ck_ton_thuong_cap_kich_thuoc_min CHECK (((kich_thuoc_min_mm >= (0)::numeric) AND (kich_thuoc_min_mm < 'Infinity'::numeric))),
    CONSTRAINT ck_ton_thuong_cap_min_max CHECK ((kich_thuoc_max_mm >= kich_thuoc_min_mm)),
    CONSTRAINT ck_ton_thuong_cap_so_luong CHECK ((so_luong_san_phu >= 0)),
    CONSTRAINT ck_ton_thuong_cap_thoi_gian CHECK (((thoi_gian_ton_tai_tb >= (0)::numeric) AND (thoi_gian_ton_tai_tb < 'Infinity'::numeric)))
);


--
-- TOC entry 4308 (class 0 OID 0)
-- Dependencies: 255
-- Name: TABLE chitiettonthuongcaptinh; Type: COMMENT; Schema: public; Owner: -
--

COMMENT ON TABLE public.chitiettonthuongcaptinh IS 'Chi tiết tổn thương ghi nhận trong phiên khám cấp.';


--
-- TOC entry 4309 (class 0 OID 0)
-- Dependencies: 255
-- Name: COLUMN chitiettonthuongcaptinh.kich_thuoc_max_mm; Type: COMMENT; Schema: public; Owner: -
--

COMMENT ON COLUMN public.chitiettonthuongcaptinh.kich_thuoc_max_mm IS 'Đơn vị: mm.';


--
-- TOC entry 4310 (class 0 OID 0)
-- Dependencies: 255
-- Name: COLUMN chitiettonthuongcaptinh.kich_thuoc_min_mm; Type: COMMENT; Schema: public; Owner: -
--

COMMENT ON COLUMN public.chitiettonthuongcaptinh.kich_thuoc_min_mm IS 'Đơn vị: mm.';


--
-- TOC entry 4311 (class 0 OID 0)
-- Dependencies: 255
-- Name: COLUMN chitiettonthuongcaptinh.kich_thuoc_dong_deu_mm; Type: COMMENT; Schema: public; Owner: -
--

COMMENT ON COLUMN public.chitiettonthuongcaptinh.kich_thuoc_dong_deu_mm IS 'Đơn vị: mm.';


--
-- TOC entry 254 (class 1259 OID 16823)
-- Name: chitiettonthuongcaptinh_ma_chi_tiet_ton_thuong_cap_tinh_seq; Type: SEQUENCE; Schema: public; Owner: -
--

ALTER TABLE public.chitiettonthuongcaptinh ALTER COLUMN ma_chi_tiet_ton_thuong_cap_tinh ADD GENERATED ALWAYS AS IDENTITY (
    SEQUENCE NAME public.chitiettonthuongcaptinh_ma_chi_tiet_ton_thuong_cap_tinh_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1
);


--
-- TOC entry 257 (class 1259 OID 16843)
-- Name: chitiettonthuongsanphu; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.chitiettonthuongsanphu (
    ma_chi_tiet_ton_thuong bigint NOT NULL,
    ma_phien_kham bigint NOT NULL,
    dang_ton_thuong character varying,
    kich_thuoc numeric,
    thoi_gian_ton_tai numeric,
    thoi_diem timestamp with time zone,
    tinh_trang_dung_thuoc character varying,
    ma_dac_diem_san_phu bigint,
    so_luong integer,
    vi_tri text,
    CONSTRAINT ck_san_phu_kich_thuoc CHECK (((kich_thuoc >= (0)::numeric) AND (kich_thuoc < 'Infinity'::numeric))),
    CONSTRAINT ck_san_phu_so_luong CHECK ((so_luong >= 0)),
    CONSTRAINT ck_san_phu_thoi_gian CHECK (((thoi_gian_ton_tai >= (0)::numeric) AND (thoi_gian_ton_tai < 'Infinity'::numeric)))
);


--
-- TOC entry 4312 (class 0 OID 0)
-- Dependencies: 257
-- Name: TABLE chitiettonthuongsanphu; Type: COMMENT; Schema: public; Owner: -
--

COMMENT ON TABLE public.chitiettonthuongsanphu IS 'Chi tiết tổn thương sẩn phù trong phiên khám mạn.';


--
-- TOC entry 256 (class 1259 OID 16842)
-- Name: chitiettonthuongsanphu_ma_chi_tiet_ton_thuong_seq; Type: SEQUENCE; Schema: public; Owner: -
--

ALTER TABLE public.chitiettonthuongsanphu ALTER COLUMN ma_chi_tiet_ton_thuong ADD GENERATED ALWAYS AS IDENTITY (
    SEQUENCE NAME public.chitiettonthuongsanphu_ma_chi_tiet_ton_thuong_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1
);


--
-- TOC entry 274 (class 1259 OID 17042)
-- Name: chukytheodoiuas7; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.chukytheodoiuas7 (
    ma_chu_ky bigint NOT NULL,
    ma_benh_nhan bigint NOT NULL,
    ngay_bat_dau date NOT NULL,
    ngay_ket_thuc date NOT NULL,
    trang_thai_chu_ky character varying(50) DEFAULT 'DANG_THEO_DOI'::character varying,
    thoi_diem_tao timestamp with time zone DEFAULT CURRENT_TIMESTAMP NOT NULL,
    thoi_diem_cap_nhat timestamp with time zone DEFAULT CURRENT_TIMESTAMP NOT NULL,
    CONSTRAINT ck_chukyuas7_ngay CHECK ((ngay_ket_thuc = (ngay_bat_dau + 6)))
);


--
-- TOC entry 4313 (class 0 OID 0)
-- Dependencies: 274
-- Name: TABLE chukytheodoiuas7; Type: COMMENT; Schema: public; Owner: -
--

COMMENT ON TABLE public.chukytheodoiuas7 IS 'Chu kỳ theo dõi UAS7 (7 ngày).';


--
-- TOC entry 273 (class 1259 OID 17041)
-- Name: chukytheodoiuas7_ma_chu_ky_seq; Type: SEQUENCE; Schema: public; Owner: -
--

ALTER TABLE public.chukytheodoiuas7 ALTER COLUMN ma_chu_ky ADD GENERATED ALWAYS AS IDENTITY (
    SEQUENCE NAME public.chukytheodoiuas7_ma_chu_ky_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1
);


--
-- TOC entry 222 (class 1259 OID 16433)
-- Name: dacdiemsanphu; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.dacdiemsanphu (
    ma_dac_diem_san_phu bigint NOT NULL,
    ten_dac_diem character varying(150) NOT NULL,
    mo_ta text,
    CONSTRAINT dacdiemsanphu_ten_dac_diem_check CHECK ((btrim((ten_dac_diem)::text) <> ''::text))
);


--
-- TOC entry 221 (class 1259 OID 16432)
-- Name: dacdiemsanphu_ma_dac_diem_san_phu_seq; Type: SEQUENCE; Schema: public; Owner: -
--

ALTER TABLE public.dacdiemsanphu ALTER COLUMN ma_dac_diem_san_phu ADD GENERATED ALWAYS AS IDENTITY (
    SEQUENCE NAME public.dacdiemsanphu_ma_dac_diem_san_phu_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1
);


--
-- TOC entry 282 (class 1259 OID 17120)
-- Name: danhgiamucdohoatdongbenh; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.danhgiamucdohoatdongbenh (
    ma_danh_gia_hoat_dong bigint NOT NULL,
    ma_phien_kham_man bigint NOT NULL,
    du_du_lieu_7_ngay boolean DEFAULT true,
    ma_nguoi_danh_gia bigint,
    thoi_diem_danh_gia timestamp with time zone DEFAULT CURRENT_TIMESTAMP NOT NULL,
    hss7_san_phu_khong_dung_thuoc smallint,
    hss7_san_phu_dung_thuoc_deu smallint,
    hss7_san_phu_dung_thuoc_khong_deu smallint,
    iss7_ngua_khong_dung_thuoc smallint,
    iss7_ngua_dung_thuoc_deu smallint,
    iss7_ngua_dung_thuoc_khong_deu smallint,
    uas7_tong_khong_dung_thuoc smallint,
    uas7_tong_dung_thuoc_deu smallint,
    uas7_tong_dung_thuoc_khong_deu smallint,
    ghi_chu text,
    CONSTRAINT ck_danhgia_hss7_1 CHECK (((hss7_san_phu_khong_dung_thuoc >= 0) AND (hss7_san_phu_khong_dung_thuoc <= 21))),
    CONSTRAINT ck_danhgia_hss7_2 CHECK (((hss7_san_phu_dung_thuoc_deu >= 0) AND (hss7_san_phu_dung_thuoc_deu <= 21))),
    CONSTRAINT ck_danhgia_hss7_3 CHECK (((hss7_san_phu_dung_thuoc_khong_deu >= 0) AND (hss7_san_phu_dung_thuoc_khong_deu <= 21))),
    CONSTRAINT ck_danhgia_iss7_1 CHECK (((iss7_ngua_khong_dung_thuoc >= 0) AND (iss7_ngua_khong_dung_thuoc <= 21))),
    CONSTRAINT ck_danhgia_iss7_2 CHECK (((iss7_ngua_dung_thuoc_deu >= 0) AND (iss7_ngua_dung_thuoc_deu <= 21))),
    CONSTRAINT ck_danhgia_iss7_3 CHECK (((iss7_ngua_dung_thuoc_khong_deu >= 0) AND (iss7_ngua_dung_thuoc_khong_deu <= 21))),
    CONSTRAINT ck_danhgia_uas7_1 CHECK (((uas7_tong_khong_dung_thuoc >= 0) AND (uas7_tong_khong_dung_thuoc <= 42))),
    CONSTRAINT ck_danhgia_uas7_2 CHECK (((uas7_tong_dung_thuoc_deu >= 0) AND (uas7_tong_dung_thuoc_deu <= 42))),
    CONSTRAINT ck_danhgia_uas7_3 CHECK (((uas7_tong_dung_thuoc_khong_deu >= 0) AND (uas7_tong_dung_thuoc_khong_deu <= 42)))
);


--
-- TOC entry 4314 (class 0 OID 0)
-- Dependencies: 282
-- Name: TABLE danhgiamucdohoatdongbenh; Type: COMMENT; Schema: public; Owner: -
--

COMMENT ON TABLE public.danhgiamucdohoatdongbenh IS 'Đánh giá mức độ hoạt động bệnh theo phiên khám mạn.';


--
-- TOC entry 4315 (class 0 OID 0)
-- Dependencies: 282
-- Name: COLUMN danhgiamucdohoatdongbenh.ma_nguoi_danh_gia; Type: COMMENT; Schema: public; Owner: -
--

COMMENT ON COLUMN public.danhgiamucdohoatdongbenh.ma_nguoi_danh_gia IS 'Người thực hiện đánh giá, tham chiếu nguoi; có thể là nhân viên hoặc bệnh nhân.';


--
-- TOC entry 281 (class 1259 OID 17119)
-- Name: danhgiamucdohoatdongbenh_ma_danh_gia_hoat_dong_seq; Type: SEQUENCE; Schema: public; Owner: -
--

ALTER TABLE public.danhgiamucdohoatdongbenh ALTER COLUMN ma_danh_gia_hoat_dong ADD GENERATED ALWAYS AS IDENTITY (
    SEQUENCE NAME public.danhgiamucdohoatdongbenh_ma_danh_gia_hoat_dong_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1
);


--
-- TOC entry 253 (class 1259 OID 16797)
-- Name: dauhieusinhton; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.dauhieusinhton (
    ma_dau_hieu_sinh_ton bigint NOT NULL,
    ma_phien_kham bigint NOT NULL,
    ma_bac_si bigint,
    thoi_diem timestamp with time zone,
    tri_giac character varying,
    nhiet_do numeric,
    spo2 numeric,
    mach numeric,
    huyet_ap_tam_thu numeric,
    huyet_ap_tam_truong numeric,
    nhip_tho numeric,
    bat_thuong_co_quan_khac boolean,
    bat_thuong_co_quan_khac_ghi_ro text,
    thoi_diem_tao timestamp with time zone DEFAULT CURRENT_TIMESTAMP NOT NULL,
    thoi_diem_cap_nhat timestamp with time zone DEFAULT CURRENT_TIMESTAMP NOT NULL,
    CONSTRAINT ck_detail_bat_thuong_co_quan_khac CHECK ((((bat_thuong_co_quan_khac IS TRUE) AND (bat_thuong_co_quan_khac_ghi_ro IS NOT NULL) AND (btrim(bat_thuong_co_quan_khac_ghi_ro) <> ''::text)) OR ((NOT (bat_thuong_co_quan_khac IS TRUE)) AND (bat_thuong_co_quan_khac_ghi_ro IS NULL)))),
    CONSTRAINT ck_dhst_bat_thuong_ghi_ro CHECK ((btrim(bat_thuong_co_quan_khac_ghi_ro) <> ''::text)),
    CONSTRAINT ck_dhst_huyet_ap_tam_thu CHECK (((huyet_ap_tam_thu >= (0)::numeric) AND (huyet_ap_tam_thu < 'Infinity'::numeric))),
    CONSTRAINT ck_dhst_huyet_ap_tam_truong CHECK (((huyet_ap_tam_truong >= (0)::numeric) AND (huyet_ap_tam_truong < 'Infinity'::numeric))),
    CONSTRAINT ck_dhst_mach CHECK (((mach >= (0)::numeric) AND (mach < 'Infinity'::numeric))),
    CONSTRAINT ck_dhst_nhiet_do CHECK (((nhiet_do > '-Infinity'::numeric) AND (nhiet_do < 'Infinity'::numeric))),
    CONSTRAINT ck_dhst_nhip_tho CHECK (((nhip_tho >= (0)::numeric) AND (nhip_tho < 'Infinity'::numeric))),
    CONSTRAINT ck_dhst_spo2 CHECK (((spo2 >= (0)::numeric) AND (spo2 <= (100)::numeric)))
);


--
-- TOC entry 4316 (class 0 OID 0)
-- Dependencies: 253
-- Name: TABLE dauhieusinhton; Type: COMMENT; Schema: public; Owner: -
--

COMMENT ON TABLE public.dauhieusinhton IS 'Các lần đo dấu hiệu sinh tồn trong phiên khám.';


--
-- TOC entry 4317 (class 0 OID 0)
-- Dependencies: 253
-- Name: COLUMN dauhieusinhton.nhiet_do; Type: COMMENT; Schema: public; Owner: -
--

COMMENT ON COLUMN public.dauhieusinhton.nhiet_do IS 'Đơn vị: độ C.';


--
-- TOC entry 4318 (class 0 OID 0)
-- Dependencies: 253
-- Name: COLUMN dauhieusinhton.spo2; Type: COMMENT; Schema: public; Owner: -
--

COMMENT ON COLUMN public.dauhieusinhton.spo2 IS 'Độ bão hòa oxy ngoại vi, đơn vị: %.';


--
-- TOC entry 4319 (class 0 OID 0)
-- Dependencies: 253
-- Name: COLUMN dauhieusinhton.mach; Type: COMMENT; Schema: public; Owner: -
--

COMMENT ON COLUMN public.dauhieusinhton.mach IS 'Đơn vị: lần/phút.';


--
-- TOC entry 4320 (class 0 OID 0)
-- Dependencies: 253
-- Name: COLUMN dauhieusinhton.huyet_ap_tam_thu; Type: COMMENT; Schema: public; Owner: -
--

COMMENT ON COLUMN public.dauhieusinhton.huyet_ap_tam_thu IS 'Đơn vị: mmHg.';


--
-- TOC entry 4321 (class 0 OID 0)
-- Dependencies: 253
-- Name: COLUMN dauhieusinhton.huyet_ap_tam_truong; Type: COMMENT; Schema: public; Owner: -
--

COMMENT ON COLUMN public.dauhieusinhton.huyet_ap_tam_truong IS 'Đơn vị: mmHg.';


--
-- TOC entry 4322 (class 0 OID 0)
-- Dependencies: 253
-- Name: COLUMN dauhieusinhton.nhip_tho; Type: COMMENT; Schema: public; Owner: -
--

COMMENT ON COLUMN public.dauhieusinhton.nhip_tho IS 'Đơn vị: lần/phút.';


--
-- TOC entry 252 (class 1259 OID 16796)
-- Name: dauhieusinhton_ma_dau_hieu_sinh_ton_seq; Type: SEQUENCE; Schema: public; Owner: -
--

ALTER TABLE public.dauhieusinhton ALTER COLUMN ma_dau_hieu_sinh_ton ADD GENERATED ALWAYS AS IDENTITY (
    SEQUENCE NAME public.dauhieusinhton_ma_dau_hieu_sinh_ton_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1
);


--
-- TOC entry 270 (class 1259 OID 17000)
-- Name: donthuoc; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.donthuoc (
    ma_don_thuoc bigint NOT NULL,
    ma_ho_so bigint NOT NULL,
    ngay_ke_don date DEFAULT CURRENT_DATE NOT NULL,
    trang_thai_don character varying(50) DEFAULT 'DANG_DIEU_TRI'::character varying,
    ghi_chu_dieu_tri text,
    ngung_thuoc_lan_sau boolean DEFAULT false,
    thuoc_can_ngung_truoc_tai_kham text,
    thoi_diem_tao timestamp with time zone DEFAULT CURRENT_TIMESTAMP NOT NULL,
    thoi_diem_cap_nhat timestamp with time zone DEFAULT CURRENT_TIMESTAMP NOT NULL,
    ma_phien_kham bigint NOT NULL,
    CONSTRAINT ck_donthuoc_ngung_detail CHECK ((((ngung_thuoc_lan_sau IS TRUE) AND (thuoc_can_ngung_truoc_tai_kham IS NOT NULL) AND (btrim(thuoc_can_ngung_truoc_tai_kham) <> ''::text)) OR ((NOT (ngung_thuoc_lan_sau IS TRUE)) AND (thuoc_can_ngung_truoc_tai_kham IS NULL)))),
    CONSTRAINT ck_donthuoc_trang_thai CHECK (((trang_thai_don)::text = ANY ((ARRAY['DANG_DIEU_TRI'::character varying, 'HOAN_THANH'::character varying, 'HUY'::character varying])::text[])))
);


--
-- TOC entry 4323 (class 0 OID 0)
-- Dependencies: 270
-- Name: TABLE donthuoc; Type: COMMENT; Schema: public; Owner: -
--

COMMENT ON TABLE public.donthuoc IS 'Đơn thuốc theo hồ sơ bệnh án.';


--
-- TOC entry 269 (class 1259 OID 16999)
-- Name: donthuoc_ma_don_thuoc_seq; Type: SEQUENCE; Schema: public; Owner: -
--

ALTER TABLE public.donthuoc ALTER COLUMN ma_don_thuoc ADD GENERATED ALWAYS AS IDENTITY (
    SEQUENCE NAME public.donthuoc_ma_don_thuoc_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1
);


--
-- TOC entry 288 (class 1259 OID 17186)
-- Name: dottonthuongda; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.dottonthuongda (
    ma_dot_ton_thuong_da bigint NOT NULL,
    ma_benh_nhan bigint NOT NULL,
    ma_ho_so_man bigint,
    ten_dot_ton_thuong_da character varying(255),
    thoi_diem_xuat_hien timestamp with time zone,
    hoan_canh_xuat_hien character varying(255),
    hoan_canh_xuat_hien_khac text,
    ten_thuoc_dung_gan_thoi_diem_xuat_hien character varying(255),
    thoi_gian_dung_thuoc_truoc_khi_xuat_hien character varying(100),
    don_vi_thoi_gian character varying(50),
    chi_tiet_dot_ton_thuong text,
    thoi_diem_tao timestamp with time zone DEFAULT CURRENT_TIMESTAMP NOT NULL,
    thoi_diem_cap_nhat timestamp with time zone DEFAULT CURRENT_TIMESTAMP NOT NULL,
    CONSTRAINT ck_dottonthuongda_hoancanh CHECK ((((NOT ((hoan_canh_xuat_hien)::text IS DISTINCT FROM 'Khac'::text)) AND (hoan_canh_xuat_hien_khac IS NOT NULL) AND (btrim(hoan_canh_xuat_hien_khac) <> ''::text)) OR ((NOT (NOT ((hoan_canh_xuat_hien)::text IS DISTINCT FROM 'Khac'::text))) AND (hoan_canh_xuat_hien_khac IS NULL))))
);


--
-- TOC entry 4324 (class 0 OID 0)
-- Dependencies: 288
-- Name: TABLE dottonthuongda; Type: COMMENT; Schema: public; Owner: -
--

COMMENT ON TABLE public.dottonthuongda IS 'Đợt tổn thương da của bệnh nhân.';


--
-- TOC entry 287 (class 1259 OID 17185)
-- Name: dottonthuongda_ma_dot_ton_thuong_da_seq; Type: SEQUENCE; Schema: public; Owner: -
--

ALTER TABLE public.dottonthuongda ALTER COLUMN ma_dot_ton_thuong_da ADD GENERATED ALWAYS AS IDENTITY (
    SEQUENCE NAME public.dottonthuongda_ma_dot_ton_thuong_da_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1
);


--
-- TOC entry 245 (class 1259 OID 16703)
-- Name: hoancanhkhoiphatdiung; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.hoancanhkhoiphatdiung (
    ma_hoan_canh_khoi_phat bigint NOT NULL,
    ma_ho_so bigint NOT NULL,
    thuc_an_nghi_ngo text,
    thuc_an_thoi_gian numeric,
    thuc_an_tung_bi boolean,
    thuc_an_loai_tien_su character varying,
    thuc_an_tien_su_ghi_ro text,
    thuoc_nghi_ngo text,
    thuoc_thoi_gian numeric,
    thuoc_tung_bi boolean,
    thuoc_loai_tien_su character varying,
    thuoc_tien_su_ghi_ro text,
    con_trung_nghi_ngo text,
    con_trung_thoi_gian numeric,
    con_trung_tung_bi boolean,
    con_trung_loai_tien_su character varying,
    con_trung_tien_su_ghi_ro text,
    khac_nghi_ngo text,
    khac_thoi_gian numeric,
    khac_tung_bi boolean,
    khac_loai_tien_su character varying,
    khac_tien_su_ghi_ro text,
    CONSTRAINT ck_hoan_canh_con_trung_thoi_gian CHECK (((con_trung_thoi_gian >= (0)::numeric) AND (con_trung_thoi_gian < 'Infinity'::numeric))),
    CONSTRAINT ck_hoan_canh_khac_thoi_gian CHECK (((khac_thoi_gian >= (0)::numeric) AND (khac_thoi_gian < 'Infinity'::numeric))),
    CONSTRAINT ck_hoan_canh_thuc_an_thoi_gian CHECK (((thuc_an_thoi_gian >= (0)::numeric) AND (thuc_an_thoi_gian < 'Infinity'::numeric))),
    CONSTRAINT ck_hoan_canh_thuoc_thoi_gian CHECK (((thuoc_thoi_gian >= (0)::numeric) AND (thuoc_thoi_gian < 'Infinity'::numeric))),
    CONSTRAINT ck_hoancanh_con_trung_tiensu CHECK ((((con_trung_tung_bi IS TRUE) AND (con_trung_tien_su_ghi_ro IS NOT NULL) AND (btrim(con_trung_tien_su_ghi_ro) <> ''::text)) OR ((NOT (con_trung_tung_bi IS TRUE)) AND (con_trung_tien_su_ghi_ro IS NULL)))),
    CONSTRAINT ck_hoancanh_khac_tiensu CHECK ((((khac_tung_bi IS TRUE) AND (khac_tien_su_ghi_ro IS NOT NULL) AND (btrim(khac_tien_su_ghi_ro) <> ''::text)) OR ((NOT (khac_tung_bi IS TRUE)) AND (khac_tien_su_ghi_ro IS NULL)))),
    CONSTRAINT ck_hoancanh_thuc_an_tiensu CHECK ((((thuc_an_tung_bi IS TRUE) AND (thuc_an_tien_su_ghi_ro IS NOT NULL) AND (btrim(thuc_an_tien_su_ghi_ro) <> ''::text)) OR ((NOT (thuc_an_tung_bi IS TRUE)) AND (thuc_an_tien_su_ghi_ro IS NULL)))),
    CONSTRAINT ck_hoancanh_thuoc_tiensu CHECK ((((thuoc_tung_bi IS TRUE) AND (thuoc_tien_su_ghi_ro IS NOT NULL) AND (btrim(thuoc_tien_su_ghi_ro) <> ''::text)) OR ((NOT (thuoc_tung_bi IS TRUE)) AND (thuoc_tien_su_ghi_ro IS NULL))))
);


--
-- TOC entry 4325 (class 0 OID 0)
-- Dependencies: 245
-- Name: TABLE hoancanhkhoiphatdiung; Type: COMMENT; Schema: public; Owner: -
--

COMMENT ON TABLE public.hoancanhkhoiphatdiung IS 'Hoàn cảnh khởi phát dị ứng ghi nhận theo hồ sơ.';


--
-- TOC entry 244 (class 1259 OID 16702)
-- Name: hoancanhkhoiphatdiung_ma_hoan_canh_khoi_phat_seq; Type: SEQUENCE; Schema: public; Owner: -
--

ALTER TABLE public.hoancanhkhoiphatdiung ALTER COLUMN ma_hoan_canh_khoi_phat ADD GENERATED ALWAYS AS IDENTITY (
    SEQUENCE NAME public.hoancanhkhoiphatdiung_ma_hoan_canh_khoi_phat_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1
);


--
-- TOC entry 237 (class 1259 OID 16594)
-- Name: hosobenhan; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.hosobenhan (
    ma_ho_so bigint NOT NULL,
    ma_benh_nhan bigint NOT NULL,
    loai_benh_an text NOT NULL,
    ma_subtype_cap bigint GENERATED ALWAYS AS (
CASE
    WHEN (loai_benh_an = 'CAP'::text) THEN ma_ho_so
    ELSE NULL::bigint
END) STORED,
    ma_subtype_man bigint GENERATED ALWAYS AS (
CASE
    WHEN (loai_benh_an = 'MAN'::text) THEN ma_ho_so
    ELSE NULL::bigint
END) STORED,
    thoi_diem_kham_lan_dau timestamp with time zone,
    ngay_bat_dau_dieu_tri_ngoai_tru date,
    ngay_ket_thuc_dieu_tri_ngoai_tru date,
    chan_doan_tuyen_truoc text,
    chan_doan_ban_dau_phong_kham text,
    ket_qua_dieu_tri_bao_hiem text,
    thoi_gian_khoi_phat_tuan numeric(12,2),
    trang_thai text DEFAULT 'draft'::text NOT NULL,
    tien_su_gia_dinh text,
    tien_su_gia_dinh_ghi_ro text,
    da_dieu_tri_truoc_kham boolean,
    CONSTRAINT ck_hoso_giadinh_detail CHECK ((((NOT (tien_su_gia_dinh IS DISTINCT FROM 'Co'::text)) AND (tien_su_gia_dinh_ghi_ro IS NOT NULL) AND (btrim(tien_su_gia_dinh_ghi_ro) <> ''::text)) OR ((NOT (NOT (tien_su_gia_dinh IS DISTINCT FROM 'Co'::text))) AND (tien_su_gia_dinh_ghi_ro IS NULL)))),
    CONSTRAINT ck_hosobenhan_ket_qua CHECK ((ket_qua_dieu_tri_bao_hiem = ANY (ARRAY['Khoi benh'::text, 'Do'::text, 'Khong do'::text, 'Nang hon'::text, 'Chet'::text, 'Bien chung'::text]))),
    CONSTRAINT ck_hosobenhan_loai CHECK ((loai_benh_an = ANY (ARRAY['CAP'::text, 'MAN'::text]))),
    CONSTRAINT ck_hosobenhan_ngay_dieu_tri CHECK ((ngay_ket_thuc_dieu_tri_ngoai_tru >= ngay_bat_dau_dieu_tri_ngoai_tru)),
    CONSTRAINT ck_hosobenhan_thoi_gian CHECK (((thoi_gian_khoi_phat_tuan >= (0)::numeric) AND (thoi_gian_khoi_phat_tuan < 'Infinity'::numeric))),
    CONSTRAINT ck_hosobenhan_tien_su_gia_dinh CHECK ((tien_su_gia_dinh = ANY (ARRAY['Co'::text, 'Khong'::text, 'Khong ro'::text]))),
    CONSTRAINT ck_hosobenhan_trang_thai CHECK ((trang_thai = ANY (ARRAY['draft'::text, 'pending'::text, 'in_progress'::text, 'completed'::text, 'cancelled'::text])))
);


--
-- TOC entry 4326 (class 0 OID 0)
-- Dependencies: 237
-- Name: TABLE hosobenhan; Type: COMMENT; Schema: public; Owner: -
--

COMMENT ON TABLE public.hosobenhan IS 'Hồ sơ bệnh án của bệnh nhân; phân loại cấp hoặc mạn.';


--
-- TOC entry 236 (class 1259 OID 16593)
-- Name: hosobenhan_ma_ho_so_seq; Type: SEQUENCE; Schema: public; Owner: -
--

ALTER TABLE public.hosobenhan ALTER COLUMN ma_ho_so ADD GENERATED ALWAYS AS IDENTITY (
    SEQUENCE NAME public.hosobenhan_ma_ho_so_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1
);


--
-- TOC entry 261 (class 1259 OID 16874)
-- Name: ketquacanlamsang; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.ketquacanlamsang (
    ma_ket_qua_can_lam_sang bigint NOT NULL,
    ma_phien_kham bigint NOT NULL,
    loai_ket_qua_can_lam_sang character varying(3) NOT NULL,
    wbc numeric(12,4),
    crp numeric(12,4),
    ige_toan_phan numeric(12,4),
    can_lam_sang_khac_ghi_chu text,
    xet_nghiem_khac text,
    thoi_diem_thuc_hien timestamp with time zone,
    thoi_diem_cap_nhat timestamp with time zone DEFAULT CURRENT_TIMESTAMP NOT NULL,
    ma_subtype_cap bigint GENERATED ALWAYS AS (
CASE
    WHEN ((loai_ket_qua_can_lam_sang)::text = 'CAP'::text) THEN ma_ket_qua_can_lam_sang
    ELSE NULL::bigint
END) STORED,
    ma_subtype_man bigint GENERATED ALWAYS AS (
CASE
    WHEN ((loai_ket_qua_can_lam_sang)::text = 'MAN'::text) THEN ma_ket_qua_can_lam_sang
    ELSE NULL::bigint
END) STORED,
    CONSTRAINT ck_kqcls_crp CHECK (((crp >= (0)::numeric) AND (crp < 'Infinity'::numeric))),
    CONSTRAINT ck_kqcls_ige CHECK (((ige_toan_phan >= (0)::numeric) AND (ige_toan_phan < 'Infinity'::numeric))),
    CONSTRAINT ck_kqcls_loai CHECK (((loai_ket_qua_can_lam_sang)::text = ANY ((ARRAY['CAP'::character varying, 'MAN'::character varying])::text[]))),
    CONSTRAINT ck_kqcls_wbc CHECK (((wbc >= (0)::numeric) AND (wbc < 'Infinity'::numeric)))
);


--
-- TOC entry 4327 (class 0 OID 0)
-- Dependencies: 261
-- Name: TABLE ketquacanlamsang; Type: COMMENT; Schema: public; Owner: -
--

COMMENT ON TABLE public.ketquacanlamsang IS 'Supertype kết quả cận lâm sàng.';


--
-- TOC entry 4328 (class 0 OID 0)
-- Dependencies: 261
-- Name: COLUMN ketquacanlamsang.wbc; Type: COMMENT; Schema: public; Owner: -
--

COMMENT ON COLUMN public.ketquacanlamsang.wbc IS 'Đơn vị: G/L';


--
-- TOC entry 4329 (class 0 OID 0)
-- Dependencies: 261
-- Name: COLUMN ketquacanlamsang.crp; Type: COMMENT; Schema: public; Owner: -
--

COMMENT ON COLUMN public.ketquacanlamsang.crp IS 'Đơn vị: mg/L';


--
-- TOC entry 4330 (class 0 OID 0)
-- Dependencies: 261
-- Name: COLUMN ketquacanlamsang.ige_toan_phan; Type: COMMENT; Schema: public; Owner: -
--

COMMENT ON COLUMN public.ketquacanlamsang.ige_toan_phan IS 'Đơn vị: IU/mL';


--
-- TOC entry 260 (class 1259 OID 16873)
-- Name: ketquacanlamsang_ma_ket_qua_can_lam_sang_seq; Type: SEQUENCE; Schema: public; Owner: -
--

ALTER TABLE public.ketquacanlamsang ALTER COLUMN ma_ket_qua_can_lam_sang ADD GENERATED ALWAYS AS IDENTITY (
    SEQUENCE NAME public.ketquacanlamsang_ma_ket_qua_can_lam_sang_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1
);


--
-- TOC entry 262 (class 1259 OID 16893)
-- Name: ketquacanlamsangcap; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.ketquacanlamsangcap (
    ma_ket_qua_can_lam_sang bigint NOT NULL,
    loai_ket_qua_can_lam_sang character varying(3) GENERATED ALWAYS AS ('CAP'::character varying(3)) STORED,
    lym numeric(12,4),
    neu numeric(12,4),
    plt numeric(12,4),
    tryptase_cap numeric(12,4),
    tryptase_nen numeric(12,4),
    nlr numeric GENERATED ALWAYS AS (round((neu / NULLIF(lym, (0)::numeric)), 6)) STORED,
    plr numeric GENERATED ALWAYS AS (round((plt / NULLIF(lym, (0)::numeric)), 6)) STORED,
    CONSTRAINT ck_kqcls_cap_lym CHECK (((lym >= (0)::numeric) AND (lym < 'Infinity'::numeric))),
    CONSTRAINT ck_kqcls_cap_neu CHECK (((neu >= (0)::numeric) AND (neu < 'Infinity'::numeric))),
    CONSTRAINT ck_kqcls_cap_plt CHECK (((plt >= (0)::numeric) AND (plt < 'Infinity'::numeric))),
    CONSTRAINT ck_kqcls_cap_tryptase_cap CHECK (((tryptase_cap >= (0)::numeric) AND (tryptase_cap < 'Infinity'::numeric))),
    CONSTRAINT ck_kqcls_cap_tryptase_nen CHECK (((tryptase_nen >= (0)::numeric) AND (tryptase_nen < 'Infinity'::numeric)))
);


--
-- TOC entry 4331 (class 0 OID 0)
-- Dependencies: 262
-- Name: TABLE ketquacanlamsangcap; Type: COMMENT; Schema: public; Owner: -
--

COMMENT ON TABLE public.ketquacanlamsangcap IS 'Subtype cấp; NLR và PLR tự tính từ NEU, PLT, LYM.';


--
-- TOC entry 4332 (class 0 OID 0)
-- Dependencies: 262
-- Name: COLUMN ketquacanlamsangcap.lym; Type: COMMENT; Schema: public; Owner: -
--

COMMENT ON COLUMN public.ketquacanlamsangcap.lym IS 'Đơn vị: G/L';


--
-- TOC entry 4333 (class 0 OID 0)
-- Dependencies: 262
-- Name: COLUMN ketquacanlamsangcap.neu; Type: COMMENT; Schema: public; Owner: -
--

COMMENT ON COLUMN public.ketquacanlamsangcap.neu IS 'Đơn vị: G/L';


--
-- TOC entry 4334 (class 0 OID 0)
-- Dependencies: 262
-- Name: COLUMN ketquacanlamsangcap.plt; Type: COMMENT; Schema: public; Owner: -
--

COMMENT ON COLUMN public.ketquacanlamsangcap.plt IS 'Đơn vị: G/L';


--
-- TOC entry 4335 (class 0 OID 0)
-- Dependencies: 262
-- Name: COLUMN ketquacanlamsangcap.tryptase_cap; Type: COMMENT; Schema: public; Owner: -
--

COMMENT ON COLUMN public.ketquacanlamsangcap.tryptase_cap IS 'Đơn vị: ng/mL';


--
-- TOC entry 4336 (class 0 OID 0)
-- Dependencies: 262
-- Name: COLUMN ketquacanlamsangcap.tryptase_nen; Type: COMMENT; Schema: public; Owner: -
--

COMMENT ON COLUMN public.ketquacanlamsangcap.tryptase_nen IS 'Đơn vị: ng/mL';


--
-- TOC entry 4337 (class 0 OID 0)
-- Dependencies: 262
-- Name: COLUMN ketquacanlamsangcap.nlr; Type: COMMENT; Schema: public; Owner: -
--

COMMENT ON COLUMN public.ketquacanlamsangcap.nlr IS 'Tỷ số NEU/LYM, tự tính.';


--
-- TOC entry 4338 (class 0 OID 0)
-- Dependencies: 262
-- Name: COLUMN ketquacanlamsangcap.plr; Type: COMMENT; Schema: public; Owner: -
--

COMMENT ON COLUMN public.ketquacanlamsangcap.plr IS 'Tỷ số PLT/LYM, tự tính.';


--
-- TOC entry 263 (class 1259 OID 16913)
-- Name: ketquacanlamsangman; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.ketquacanlamsangman (
    ma_ket_qua_can_lam_sang bigint NOT NULL,
    loai_ket_qua_can_lam_sang character varying(3) GENERATED ALWAYS AS ('MAN'::character varying(3)) STORED,
    test_huyet_thanh_tu_than character varying(12),
    ige_khang_tpo_ket_qua character varying(12),
    bat_ket_qua character varying(12),
    ige_khang_il24_ket_qua character varying(12),
    asst_duong_kinh_mm numeric(12,4),
    eo numeric(12,4),
    ba_bach_cau numeric(12,4),
    anti_tpo numeric(12,4),
    tsh numeric(12,4),
    ft4 numeric(12,4),
    ft3 numeric(12,4),
    mau_lang_2h numeric(12,4),
    mau_lang_1h numeric(12,4),
    ana_hep2 character varying(12),
    sieu_am_tuyen_giap text,
    CONSTRAINT ck_kqcls_man_ana CHECK (((ana_hep2)::text = ANY ((ARRAY['Duong tinh'::character varying, 'Am tinh'::character varying])::text[]))),
    CONSTRAINT ck_kqcls_man_anti_tpo CHECK (((anti_tpo >= (0)::numeric) AND (anti_tpo < 'Infinity'::numeric))),
    CONSTRAINT ck_kqcls_man_asst CHECK (((asst_duong_kinh_mm >= (0)::numeric) AND (asst_duong_kinh_mm < 'Infinity'::numeric))),
    CONSTRAINT ck_kqcls_man_asst_logic CHECK (((asst_duong_kinh_mm IS NULL) OR (NOT ((test_huyet_thanh_tu_than)::text IS DISTINCT FROM 'Duong tinh'::text)))),
    CONSTRAINT ck_kqcls_man_ba CHECK (((ba_bach_cau >= (0)::numeric) AND (ba_bach_cau < 'Infinity'::numeric))),
    CONSTRAINT ck_kqcls_man_bat CHECK (((bat_ket_qua)::text = ANY ((ARRAY['Duong tinh'::character varying, 'Am tinh'::character varying, 'Chua lam'::character varying])::text[]))),
    CONSTRAINT ck_kqcls_man_eo CHECK (((eo >= (0)::numeric) AND (eo < 'Infinity'::numeric))),
    CONSTRAINT ck_kqcls_man_ft3 CHECK (((ft3 >= (0)::numeric) AND (ft3 < 'Infinity'::numeric))),
    CONSTRAINT ck_kqcls_man_ft4 CHECK (((ft4 >= (0)::numeric) AND (ft4 < 'Infinity'::numeric))),
    CONSTRAINT ck_kqcls_man_ige_il24 CHECK (((ige_khang_il24_ket_qua)::text = ANY ((ARRAY['Duong tinh'::character varying, 'Am tinh'::character varying, 'Chua lam'::character varying])::text[]))),
    CONSTRAINT ck_kqcls_man_ige_tpo CHECK (((ige_khang_tpo_ket_qua)::text = ANY ((ARRAY['Duong tinh'::character varying, 'Am tinh'::character varying, 'Chua lam'::character varying])::text[]))),
    CONSTRAINT ck_kqcls_man_ml_1h CHECK (((mau_lang_1h >= (0)::numeric) AND (mau_lang_1h < 'Infinity'::numeric))),
    CONSTRAINT ck_kqcls_man_ml_2h CHECK (((mau_lang_2h >= (0)::numeric) AND (mau_lang_2h < 'Infinity'::numeric))),
    CONSTRAINT ck_kqcls_man_test_ht CHECK (((test_huyet_thanh_tu_than)::text = ANY ((ARRAY['Duong tinh'::character varying, 'Am tinh'::character varying, 'Chua lam'::character varying])::text[]))),
    CONSTRAINT ck_kqcls_man_tsh CHECK (((tsh >= (0)::numeric) AND (tsh < 'Infinity'::numeric)))
);


--
-- TOC entry 4339 (class 0 OID 0)
-- Dependencies: 263
-- Name: TABLE ketquacanlamsangman; Type: COMMENT; Schema: public; Owner: -
--

COMMENT ON TABLE public.ketquacanlamsangman IS 'Subtype mạn; IgE kháng TPO định tính khác anti_tpo định lượng.';


--
-- TOC entry 4340 (class 0 OID 0)
-- Dependencies: 263
-- Name: COLUMN ketquacanlamsangman.asst_duong_kinh_mm; Type: COMMENT; Schema: public; Owner: -
--

COMMENT ON COLUMN public.ketquacanlamsangman.asst_duong_kinh_mm IS 'Đơn vị: mm';


--
-- TOC entry 4341 (class 0 OID 0)
-- Dependencies: 263
-- Name: COLUMN ketquacanlamsangman.eo; Type: COMMENT; Schema: public; Owner: -
--

COMMENT ON COLUMN public.ketquacanlamsangman.eo IS 'Đơn vị: G/L';


--
-- TOC entry 4342 (class 0 OID 0)
-- Dependencies: 263
-- Name: COLUMN ketquacanlamsangman.ba_bach_cau; Type: COMMENT; Schema: public; Owner: -
--

COMMENT ON COLUMN public.ketquacanlamsangman.ba_bach_cau IS 'Đơn vị: G/L';


--
-- TOC entry 4343 (class 0 OID 0)
-- Dependencies: 263
-- Name: COLUMN ketquacanlamsangman.anti_tpo; Type: COMMENT; Schema: public; Owner: -
--

COMMENT ON COLUMN public.ketquacanlamsangman.anti_tpo IS 'Đơn vị: IU/mL';


--
-- TOC entry 4344 (class 0 OID 0)
-- Dependencies: 263
-- Name: COLUMN ketquacanlamsangman.tsh; Type: COMMENT; Schema: public; Owner: -
--

COMMENT ON COLUMN public.ketquacanlamsangman.tsh IS 'Đơn vị: micro-IU/mL';


--
-- TOC entry 4345 (class 0 OID 0)
-- Dependencies: 263
-- Name: COLUMN ketquacanlamsangman.ft4; Type: COMMENT; Schema: public; Owner: -
--

COMMENT ON COLUMN public.ketquacanlamsangman.ft4 IS 'Đơn vị: pmol/L';


--
-- TOC entry 4346 (class 0 OID 0)
-- Dependencies: 263
-- Name: COLUMN ketquacanlamsangman.ft3; Type: COMMENT; Schema: public; Owner: -
--

COMMENT ON COLUMN public.ketquacanlamsangman.ft3 IS 'Đơn vị: pmol/L';


--
-- TOC entry 4347 (class 0 OID 0)
-- Dependencies: 263
-- Name: COLUMN ketquacanlamsangman.mau_lang_2h; Type: COMMENT; Schema: public; Owner: -
--

COMMENT ON COLUMN public.ketquacanlamsangman.mau_lang_2h IS 'Đơn vị: mm';


--
-- TOC entry 4348 (class 0 OID 0)
-- Dependencies: 263
-- Name: COLUMN ketquacanlamsangman.mau_lang_1h; Type: COMMENT; Schema: public; Owner: -
--

COMMENT ON COLUMN public.ketquacanlamsangman.mau_lang_1h IS 'Đơn vị: mm';


--
-- TOC entry 286 (class 1259 OID 17169)
-- Name: ketquaproms; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.ketquaproms (
    ma_ket_qua_proms bigint NOT NULL,
    ma_phien_kham_man bigint NOT NULL,
    uct_diem smallint,
    aect_diem smallint,
    act_diem_legacy smallint,
    dlqi_diem smallint,
    cu_q2ol_diem numeric(5,2),
    thoi_diem_cap_nhat timestamp with time zone DEFAULT CURRENT_TIMESTAMP NOT NULL,
    CONSTRAINT ck_proms_act CHECK (((act_diem_legacy >= 0) AND (act_diem_legacy <= 16))),
    CONSTRAINT ck_proms_aect CHECK (((aect_diem >= 0) AND (aect_diem <= 16))),
    CONSTRAINT ck_proms_cu_q2ol CHECK ((cu_q2ol_diem >= (0)::numeric)),
    CONSTRAINT ck_proms_dlqi CHECK (((dlqi_diem >= 0) AND (dlqi_diem <= 30))),
    CONSTRAINT ck_proms_uct CHECK (((uct_diem >= 0) AND (uct_diem <= 16)))
);


--
-- TOC entry 4349 (class 0 OID 0)
-- Dependencies: 286
-- Name: TABLE ketquaproms; Type: COMMENT; Schema: public; Owner: -
--

COMMENT ON TABLE public.ketquaproms IS 'Kết quả đo lường PROMs (UCT, AE-CT, DLQI, CU-Q2oL).';


--
-- TOC entry 285 (class 1259 OID 17168)
-- Name: ketquaproms_ma_ket_qua_proms_seq; Type: SEQUENCE; Schema: public; Owner: -
--

ALTER TABLE public.ketquaproms ALTER COLUMN ma_ket_qua_proms ADD GENERATED ALWAYS AS IDENTITY (
    SEQUENCE NAME public.ketquaproms_ma_ket_qua_proms_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1
);


--
-- TOC entry 295 (class 1259 OID 17473)
-- Name: khoaphong; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.khoaphong (
    ma_khoa_phong bigint NOT NULL,
    ten_khoa_phong character varying(150) NOT NULL,
    loai_khoa character varying(50) NOT NULL,
    mo_ta text,
    ma_chi_nhanh bigint NOT NULL,
    CONSTRAINT ck_khoa_phong_loai CHECK ((btrim((loai_khoa)::text) <> ''::text)),
    CONSTRAINT ck_khoa_phong_ten CHECK ((btrim((ten_khoa_phong)::text) <> ''::text))
);


--
-- TOC entry 294 (class 1259 OID 17472)
-- Name: khoaphong_ma_khoa_phong_seq; Type: SEQUENCE; Schema: public; Owner: -
--

ALTER TABLE public.khoaphong ALTER COLUMN ma_khoa_phong ADD GENERATED ALWAYS AS IDENTITY (
    SEQUENCE NAME public.khoaphong_ma_khoa_phong_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1
);


--
-- TOC entry 259 (class 1259 OID 16859)
-- Name: loainghiemphap; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.loainghiemphap (
    ma_nghiem_phap bigint NOT NULL,
    ten_nghiem_phap character varying(150) NOT NULL,
    phuong_phap_thuc_hien text,
    thoi_gian_chuan numeric(10,2),
    thoi_diem_tao timestamp with time zone DEFAULT CURRENT_TIMESTAMP NOT NULL,
    thoi_diem_cap_nhat timestamp with time zone DEFAULT CURRENT_TIMESTAMP NOT NULL,
    la_can_nguyen_khac boolean DEFAULT false NOT NULL,
    CONSTRAINT ck_loai_nghiem_phap_ten CHECK ((btrim((ten_nghiem_phap)::text) <> ''::text)),
    CONSTRAINT ck_loai_nghiem_phap_thoi_gian CHECK ((thoi_diem_cap_nhat >= thoi_diem_tao)),
    CONSTRAINT ck_loai_nghiem_phap_thoi_gian_chuan CHECK (((thoi_gian_chuan >= (0)::numeric) AND (thoi_gian_chuan < 'Infinity'::numeric)))
);


--
-- TOC entry 4350 (class 0 OID 0)
-- Dependencies: 259
-- Name: TABLE loainghiemphap; Type: COMMENT; Schema: public; Owner: -
--

COMMENT ON TABLE public.loainghiemphap IS 'Danh mục loại nghiệm pháp kích thích.';


--
-- TOC entry 4351 (class 0 OID 0)
-- Dependencies: 259
-- Name: COLUMN loainghiemphap.thoi_gian_chuan; Type: COMMENT; Schema: public; Owner: -
--

COMMENT ON COLUMN public.loainghiemphap.thoi_gian_chuan IS 'Quy ước: phút. NULL nếu chưa xác định.';


--
-- TOC entry 258 (class 1259 OID 16858)
-- Name: loainghiemphap_ma_nghiem_phap_seq; Type: SEQUENCE; Schema: public; Owner: -
--

ALTER TABLE public.loainghiemphap ALTER COLUMN ma_nghiem_phap ADD GENERATED ALWAYS AS IDENTITY (
    SEQUENCE NAME public.loainghiemphap_ma_nghiem_phap_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1
);


--
-- TOC entry 224 (class 1259 OID 16444)
-- Name: nguoi; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.nguoi (
    ma_nguoi bigint NOT NULL,
    ho_ten character varying(150) NOT NULL,
    ngay_sinh date,
    gioi_tinh character varying(3),
    so_dien_thoai character varying(10) NOT NULL,
    dia_chi_tinh_tp character varying(100),
    dia_chi_xa_phuong character varying(100),
    dia_chi_so_nha_thon_pho character varying(255),
    thoi_diem_tao timestamp with time zone DEFAULT CURRENT_TIMESTAMP NOT NULL,
    thoi_diem_cap_nhat timestamp with time zone DEFAULT CURRENT_TIMESTAMP NOT NULL,
    CONSTRAINT ck_nguoi_gioi_tinh CHECK (((gioi_tinh)::text = ANY ((ARRAY['Nam'::character varying, 'Nu'::character varying])::text[]))),
    CONSTRAINT ck_nguoi_ho_ten CHECK ((btrim((ho_ten)::text) <> ''::text)),
    CONSTRAINT ck_nguoi_ngay_sinh CHECK ((ngay_sinh <= CURRENT_DATE)),
    CONSTRAINT ck_nguoi_sdt CHECK (((so_dien_thoai)::text ~ '^[0-9]{10}$'::text)),
    CONSTRAINT ck_nguoi_thoi_gian CHECK ((thoi_diem_cap_nhat >= thoi_diem_tao))
);


--
-- TOC entry 4352 (class 0 OID 0)
-- Dependencies: 224
-- Name: TABLE nguoi; Type: COMMENT; Schema: public; Owner: -
--

COMMENT ON TABLE public.nguoi IS 'Supertype: thông tin chung của bệnh nhân và nhân viên.';


--
-- TOC entry 4353 (class 0 OID 0)
-- Dependencies: 224
-- Name: COLUMN nguoi.so_dien_thoai; Type: COMMENT; Schema: public; Owner: -
--

COMMENT ON COLUMN public.nguoi.so_dien_thoai IS '10 chữ số; không UNIQUE vì người thân có thể dùng chung số.';


--
-- TOC entry 223 (class 1259 OID 16443)
-- Name: nguoi_ma_nguoi_seq; Type: SEQUENCE; Schema: public; Owner: -
--

ALTER TABLE public.nguoi ALTER COLUMN ma_nguoi ADD GENERATED ALWAYS AS IDENTITY (
    SEQUENCE NAME public.nguoi_ma_nguoi_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1
);


--
-- TOC entry 232 (class 1259 OID 16531)
-- Name: nhanvien; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.nhanvien (
    ma_nhan_vien bigint NOT NULL,
    ma_chi_nhanh bigint NOT NULL
);


--
-- TOC entry 4354 (class 0 OID 0)
-- Dependencies: 232
-- Name: TABLE nhanvien; Type: COMMENT; Schema: public; Owner: -
--

COMMENT ON TABLE public.nhanvien IS 'Subtype của Nguoi; mỗi nhân viên thuộc một chi nhánh.';


--
-- TOC entry 284 (class 1259 OID 17144)
-- Name: nhatkyaashangngay; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.nhatkyaashangngay (
    ma_nhat_ky_aas bigint NOT NULL,
    ma_benh_nhan bigint NOT NULL,
    ma_ho_so_man bigint,
    ngay_theo_doi date NOT NULL,
    co_dot_sung_phu boolean DEFAULT false NOT NULL,
    thoi_diem_xuat_hien character varying(50),
    muc_kho_chiu smallint,
    han_che_hoat_dong smallint,
    anh_huong_ngoai_hinh smallint,
    do_nang_tong_the smallint,
    diem_aas_ngay smallint GENERATED ALWAYS AS (
CASE
    WHEN (co_dot_sung_phu = true) THEN ((((muc_kho_chiu + han_che_hoat_dong) + anh_huong_ngoai_hinh) + do_nang_tong_the))::integer
    ELSE 0
END) STORED,
    thoi_diem_cap_nhat timestamp with time zone DEFAULT CURRENT_TIMESTAMP NOT NULL,
    CONSTRAINT ck_aas_day_du_diem CHECK (((co_dot_sung_phu AND (muc_kho_chiu IS NOT NULL) AND (han_che_hoat_dong IS NOT NULL) AND (anh_huong_ngoai_hinh IS NOT NULL) AND (do_nang_tong_the IS NOT NULL)) OR ((NOT co_dot_sung_phu) AND (muc_kho_chiu IS NULL) AND (han_che_hoat_dong IS NULL) AND (anh_huong_ngoai_hinh IS NULL) AND (do_nang_tong_the IS NULL)))),
    CONSTRAINT ck_aas_do_nang CHECK (((do_nang_tong_the >= 0) AND (do_nang_tong_the <= 3))),
    CONSTRAINT ck_aas_han_che CHECK (((han_che_hoat_dong >= 0) AND (han_che_hoat_dong <= 3))),
    CONSTRAINT ck_aas_kho_chiu CHECK (((muc_kho_chiu >= 0) AND (muc_kho_chiu <= 3))),
    CONSTRAINT ck_aas_ngoai_hinh CHECK (((anh_huong_ngoai_hinh >= 0) AND (anh_huong_ngoai_hinh <= 3)))
);


--
-- TOC entry 4355 (class 0 OID 0)
-- Dependencies: 284
-- Name: TABLE nhatkyaashangngay; Type: COMMENT; Schema: public; Owner: -
--

COMMENT ON TABLE public.nhatkyaashangngay IS 'Nhật ký AAS hằng ngày (phù mạch).';


--
-- TOC entry 283 (class 1259 OID 17143)
-- Name: nhatkyaashangngay_ma_nhat_ky_aas_seq; Type: SEQUENCE; Schema: public; Owner: -
--

ALTER TABLE public.nhatkyaashangngay ALTER COLUMN ma_nhat_ky_aas ADD GENERATED ALWAYS AS IDENTITY (
    SEQUENCE NAME public.nhatkyaashangngay_ma_nhat_ky_aas_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1
);


--
-- TOC entry 280 (class 1259 OID 17091)
-- Name: nhatkyuashangngay; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.nhatkyuashangngay (
    ma_nhat_ky_uas bigint NOT NULL,
    ma_chu_ky bigint,
    ma_ho_so_man bigint,
    ma_benh_nhan bigint NOT NULL,
    ngay_cham_diem date NOT NULL,
    ngay_thu_may_trong_chu_ky smallint,
    diem_san_phu_hss smallint NOT NULL,
    diem_ngua_iss smallint NOT NULL,
    diem_uas_ngay smallint GENERATED ALWAYS AS ((diem_san_phu_hss + diem_ngua_iss)) STORED,
    trang_thai_dung_thuoc character varying(50),
    trang_thai_ngay character varying(50) DEFAULT 'HOP_LE'::character varying NOT NULL,
    thoi_diem_cap_nhat timestamp with time zone DEFAULT CURRENT_TIMESTAMP NOT NULL,
    ngay_bat_dau_chu_ky date GENERATED ALWAYS AS ((ngay_cham_diem - ((ngay_thu_may_trong_chu_ky)::integer - 1))) STORED,
    CONSTRAINT ck_nhatkyuas_hss CHECK (((diem_san_phu_hss >= 0) AND (diem_san_phu_hss <= 3))),
    CONSTRAINT ck_nhatkyuas_iss CHECK (((diem_ngua_iss >= 0) AND (diem_ngua_iss <= 3))),
    CONSTRAINT ck_nhatkyuas_thu_may CHECK (((ngay_thu_may_trong_chu_ky >= 1) AND (ngay_thu_may_trong_chu_ky <= 7))),
    CONSTRAINT ck_uas_chuky_ngay CHECK (((ma_chu_ky IS NULL) = (ngay_thu_may_trong_chu_ky IS NULL))),
    CONSTRAINT ck_uas_trangthai CHECK (((trang_thai_ngay)::text = ANY ((ARRAY['HOP_LE'::character varying, 'KHONG_HOP_LE'::character varying])::text[])))
);


--
-- TOC entry 4356 (class 0 OID 0)
-- Dependencies: 280
-- Name: TABLE nhatkyuashangngay; Type: COMMENT; Schema: public; Owner: -
--

COMMENT ON TABLE public.nhatkyuashangngay IS 'Nhật ký UAS hằng ngày của bệnh nhân.';


--
-- TOC entry 279 (class 1259 OID 17090)
-- Name: nhatkyuashangngay_ma_nhat_ky_uas_seq; Type: SEQUENCE; Schema: public; Owner: -
--

ALTER TABLE public.nhatkyuashangngay ALTER COLUMN ma_nhat_ky_uas ADD GENERATED ALWAYS AS IDENTITY (
    SEQUENCE NAME public.nhatkyuashangngay_ma_nhat_ky_uas_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1
);


--
-- TOC entry 241 (class 1259 OID 16653)
-- Name: phienkham; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.phienkham (
    ma_phien_kham bigint NOT NULL,
    ma_ho_so bigint NOT NULL,
    ma_bac_si bigint NOT NULL,
    ma_phong_kham bigint,
    loai_benh_an text NOT NULL,
    ma_subtype_cap bigint GENERATED ALWAYS AS (
CASE
    WHEN (loai_benh_an = 'CAP'::text) THEN ma_phien_kham
    ELSE NULL::bigint
END) STORED,
    ma_subtype_man bigint GENERATED ALWAYS AS (
CASE
    WHEN (loai_benh_an = 'MAN'::text) THEN ma_phien_kham
    ELSE NULL::bigint
END) STORED,
    ngay_kham date NOT NULL,
    lan_kham_thu integer NOT NULL,
    loai_phien_kham text,
    luu_huyet_thanh boolean,
    sot boolean,
    sot_nhiet_do_c numeric(4,1),
    ngay_hen_tai_kham date,
    tom_tat_buoi_kham text,
    huong_xu_tri_lan_sau text,
    dan_do text,
    CONSTRAINT ck_phienkham_lan_kham CHECK ((lan_kham_thu > 0)),
    CONSTRAINT ck_phienkham_loai CHECK ((loai_benh_an = ANY (ARRAY['CAP'::text, 'MAN'::text]))),
    CONSTRAINT ck_phienkham_ngay_hen CHECK ((ngay_hen_tai_kham >= ngay_kham)),
    CONSTRAINT ck_phienkham_nhiet_do CHECK (((sot_nhiet_do_c > (0)::numeric) AND (sot_nhiet_do_c < 'Infinity'::numeric)))
);


--
-- TOC entry 4357 (class 0 OID 0)
-- Dependencies: 241
-- Name: TABLE phienkham; Type: COMMENT; Schema: public; Owner: -
--

COMMENT ON TABLE public.phienkham IS 'Các lần khám thuộc một hồ sơ bệnh án.';


--
-- TOC entry 4358 (class 0 OID 0)
-- Dependencies: 241
-- Name: COLUMN phienkham.ma_phong_kham; Type: COMMENT; Schema: public; Owner: -
--

COMMENT ON COLUMN public.phienkham.ma_phong_kham IS 'FK tới danh mục phòng khám; NULL khi chưa phân phòng.';


--
-- TOC entry 4359 (class 0 OID 0)
-- Dependencies: 241
-- Name: COLUMN phienkham.sot_nhiet_do_c; Type: COMMENT; Schema: public; Owner: -
--

COMMENT ON COLUMN public.phienkham.sot_nhiet_do_c IS 'Đơn vị: độ C.';


--
-- TOC entry 240 (class 1259 OID 16652)
-- Name: phienkham_ma_phien_kham_seq; Type: SEQUENCE; Schema: public; Owner: -
--

ALTER TABLE public.phienkham ALTER COLUMN ma_phien_kham ADD GENERATED ALWAYS AS IDENTITY (
    SEQUENCE NAME public.phienkham_ma_phien_kham_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1
);


--
-- TOC entry 246 (class 1259 OID 16721)
-- Name: phienkhamcap; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.phienkhamcap (
    ma_phien_kham bigint NOT NULL,
    loai_benh_an text GENERATED ALWAYS AS ('CAP'::text) STORED,
    trieu_chung_da text,
    trieu_chung_ho_hap text,
    so_voi_thuong_ngay_ho_hap text,
    trieu_chung_tuan_hoan text,
    so_voi_thuong_ngay_tuan_hoan text,
    trieu_chung_tieu_hoa text,
    so_voi_thuong_ngay_tieu_hoa text,
    co_san_phu boolean,
    co_anh_san_phu boolean,
    so_lan_non integer,
    CONSTRAINT ck_phienkhamcap_so_lan_non CHECK ((so_lan_non >= 0))
);


--
-- TOC entry 4360 (class 0 OID 0)
-- Dependencies: 246
-- Name: TABLE phienkhamcap; Type: COMMENT; Schema: public; Owner: -
--

COMMENT ON TABLE public.phienkhamcap IS 'Thông tin chuyên biệt của phiên khám cấp.';


--
-- TOC entry 247 (class 1259 OID 16735)
-- Name: phienkhamman; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.phienkhamman (
    ma_phien_kham bigint NOT NULL,
    loai_benh_an text GENERATED ALWAYS AS ('MAN'::text) STORED,
    hien_tai_co_san_phu boolean,
    uu_the_ngau_nhien boolean,
    vi_tri_san_phu text,
    yeu_to_lam_nang_sa_phu text,
    hoan_canh_xuat_hien_san_phu text,
    trong_dot_co_phu_mach boolean,
    hien_tai_co_phu_mach boolean,
    so_lan_phu_mach_dot_nay integer,
    hoan_canh_xuat_hien_phu_mach text,
    so_lan_phu_mach_nang_phai_nhap_vien integer,
    thoi_gian_ton_tai_phu_mach_co_dung_thuoc text,
    thoi_gian_ton_tai_phu_mach_khong_dung_thuoc text,
    diem_aas7 smallint,
    ben_phu_mach text,
    thoi_gian_ngau_nhien_tuan numeric(12,2),
    uu_the_kich_thich boolean,
    thoi_gian_kich_thich_tuan numeric(12,2),
    uu_the_tuong_duong boolean,
    uu_the_khong_ro boolean,
    thu_tu_xuat_hien_so_voi_san_phu text,
    phu_mach_1_tuan_gan_day boolean,
    chan_doan_tai_kham text,
    khoang_cach_xuat_hien text,
    phu_mi_mat boolean,
    phu_luoi boolean,
    phu_moi boolean,
    phu_vung_mat_khac boolean,
    phu_thanh_quan boolean,
    phu_ban_chan boolean,
    phu_sinh_duc boolean,
    phu_vi_tri_khac boolean,
    phu_vi_tri_khac_ghi_ro text,
    phu_ban_tay boolean,
    CONSTRAINT ck_detail_phu_vi_tri_khac CHECK ((((phu_vi_tri_khac IS TRUE) AND (phu_vi_tri_khac_ghi_ro IS NOT NULL) AND (btrim(phu_vi_tri_khac_ghi_ro) <> ''::text)) OR ((NOT (phu_vi_tri_khac IS TRUE)) AND (phu_vi_tri_khac_ghi_ro IS NULL)))),
    CONSTRAINT ck_phienkhamman_aas7 CHECK (((diem_aas7 >= 0) AND (diem_aas7 <= 105))),
    CONSTRAINT ck_phienkhamman_so_lan_nhap_vien CHECK ((so_lan_phu_mach_nang_phai_nhap_vien >= 0)),
    CONSTRAINT ck_phienkhamman_so_lan_phu CHECK ((so_lan_phu_mach_dot_nay >= 0)),
    CONSTRAINT ck_phienkhamman_tuan_kich_thich CHECK (((thoi_gian_kich_thich_tuan >= (0)::numeric) AND (thoi_gian_kich_thich_tuan < 'Infinity'::numeric))),
    CONSTRAINT ck_phienkhamman_tuan_ngau_nhien CHECK (((thoi_gian_ngau_nhien_tuan >= (0)::numeric) AND (thoi_gian_ngau_nhien_tuan < 'Infinity'::numeric)))
);


--
-- TOC entry 4361 (class 0 OID 0)
-- Dependencies: 247
-- Name: TABLE phienkhamman; Type: COMMENT; Schema: public; Owner: -
--

COMMENT ON TABLE public.phienkhamman IS 'Thông tin chuyên biệt của phiên khám mạn.';


--
-- TOC entry 4362 (class 0 OID 0)
-- Dependencies: 247
-- Name: COLUMN phienkhamman.diem_aas7; Type: COMMENT; Schema: public; Owner: -
--

COMMENT ON COLUMN public.phienkhamman.diem_aas7 IS 'Điểm AAS7, từ 0 đến 105.';


--
-- TOC entry 265 (class 1259 OID 16942)
-- Name: phiennghiemphapkichthich; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.phiennghiemphapkichthich (
    ma_phien_nghiem_phap bigint NOT NULL,
    ma_phien_kham bigint NOT NULL,
    ngung_khang_histamine boolean,
    thoi_gian_ngung_histamine numeric(8,2),
    ngung_corticoid boolean,
    thoi_gian_ngung_corticoid numeric(8,2),
    thoi_diem_cap_nhat timestamp with time zone DEFAULT CURRENT_TIMESTAMP NOT NULL,
    CONSTRAINT ck_phien_np_corticoid CHECK (((thoi_gian_ngung_corticoid IS NULL) OR (ngung_corticoid IS TRUE))),
    CONSTRAINT ck_phien_np_corticoid_val CHECK (((thoi_gian_ngung_corticoid >= (0)::numeric) AND (thoi_gian_ngung_corticoid < 'Infinity'::numeric))),
    CONSTRAINT ck_phien_np_histamine CHECK (((thoi_gian_ngung_histamine IS NULL) OR (ngung_khang_histamine IS TRUE))),
    CONSTRAINT ck_phien_np_histamine_val CHECK (((thoi_gian_ngung_histamine >= (0)::numeric) AND (thoi_gian_ngung_histamine < 'Infinity'::numeric)))
);


--
-- TOC entry 4363 (class 0 OID 0)
-- Dependencies: 265
-- Name: TABLE phiennghiemphapkichthich; Type: COMMENT; Schema: public; Owner: -
--

COMMENT ON TABLE public.phiennghiemphapkichthich IS 'Phiên nghiệm pháp kích thích (1:1 với phiên khám mạn).';


--
-- TOC entry 4364 (class 0 OID 0)
-- Dependencies: 265
-- Name: COLUMN phiennghiemphapkichthich.thoi_gian_ngung_histamine; Type: COMMENT; Schema: public; Owner: -
--

COMMENT ON COLUMN public.phiennghiemphapkichthich.thoi_gian_ngung_histamine IS 'Đơn vị: ngày.';


--
-- TOC entry 4365 (class 0 OID 0)
-- Dependencies: 265
-- Name: COLUMN phiennghiemphapkichthich.thoi_gian_ngung_corticoid; Type: COMMENT; Schema: public; Owner: -
--

COMMENT ON COLUMN public.phiennghiemphapkichthich.thoi_gian_ngung_corticoid IS 'Đơn vị: ngày.';


--
-- TOC entry 264 (class 1259 OID 16941)
-- Name: phiennghiemphapkichthich_ma_phien_nghiem_phap_seq; Type: SEQUENCE; Schema: public; Owner: -
--

ALTER TABLE public.phiennghiemphapkichthich ALTER COLUMN ma_phien_nghiem_phap ADD GENERATED ALWAYS AS IDENTITY (
    SEQUENCE NAME public.phiennghiemphapkichthich_ma_phien_nghiem_phap_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1
);


--
-- TOC entry 220 (class 1259 OID 16419)
-- Name: phongkham; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.phongkham (
    ma_phong_kham bigint NOT NULL,
    ten_phong_kham character varying(150) NOT NULL,
    ma_khoa_phong bigint NOT NULL,
    CONSTRAINT phongkham_ten_phong_kham_check CHECK ((btrim((ten_phong_kham)::text) <> ''::text))
);


--
-- TOC entry 219 (class 1259 OID 16418)
-- Name: phongkham_ma_phong_kham_seq; Type: SEQUENCE; Schema: public; Owner: -
--

ALTER TABLE public.phongkham ALTER COLUMN ma_phong_kham ADD GENERATED ALWAYS AS IDENTITY (
    SEQUENCE NAME public.phongkham_ma_phong_kham_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1
);


--
-- TOC entry 228 (class 1259 OID 16474)
-- Name: quyenhan; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.quyenhan (
    ma_quyen_han bigint NOT NULL,
    ten_quyen_han character varying(100) NOT NULL,
    nhom_quyen character varying(100),
    mo_ta text,
    thoi_diem_tao timestamp with time zone DEFAULT CURRENT_TIMESTAMP NOT NULL,
    thoi_diem_cap_nhat timestamp with time zone DEFAULT CURRENT_TIMESTAMP NOT NULL,
    CONSTRAINT ck_quyen_han_nhom CHECK ((btrim((nhom_quyen)::text) <> ''::text)),
    CONSTRAINT ck_quyen_han_ten CHECK ((btrim((ten_quyen_han)::text) <> ''::text)),
    CONSTRAINT ck_quyen_han_thoi_gian CHECK ((thoi_diem_cap_nhat >= thoi_diem_tao))
);


--
-- TOC entry 4366 (class 0 OID 0)
-- Dependencies: 228
-- Name: TABLE quyenhan; Type: COMMENT; Schema: public; Owner: -
--

COMMENT ON TABLE public.quyenhan IS 'Danh mục quyền hạn ứng dụng.';


--
-- TOC entry 227 (class 1259 OID 16473)
-- Name: quyenhan_ma_quyen_han_seq; Type: SEQUENCE; Schema: public; Owner: -
--

ALTER TABLE public.quyenhan ALTER COLUMN ma_quyen_han ADD GENERATED ALWAYS AS IDENTITY (
    SEQUENCE NAME public.quyenhan_ma_quyen_han_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1
);


--
-- TOC entry 231 (class 1259 OID 16507)
-- Name: sanglocbaodongdo; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.sanglocbaodongdo (
    ma_luot_sang_loc bigint NOT NULL,
    ma_phien_ung_dung uuid DEFAULT gen_random_uuid() NOT NULL,
    ma_benh_nhan bigint,
    phien_ban_bo_cau_hoi character varying(30) DEFAULT 'APP_GD1_V1'::character varying NOT NULL,
    co_kho_tho_kho_khe_nghen_hong boolean NOT NULL,
    co_chong_mat_tuc_nguc_sap_ngat boolean NOT NULL,
    co_sung_moi_luoi_co_hong boolean NOT NULL,
    co_dau_bung_non_lien_tuc boolean NOT NULL,
    co_nguy_co_phan_ve boolean GENERATED ALWAYS AS ((co_kho_tho_kho_khe_nghen_hong OR co_chong_mat_tuc_nguc_sap_ngat OR co_sung_moi_luoi_co_hong OR co_dau_bung_non_lien_tuc)) STORED,
    ket_qua_dieu_huong character varying(30) GENERATED ALWAYS AS (
CASE
    WHEN (co_kho_tho_kho_khe_nghen_hong OR co_chong_mat_tuc_nguc_sap_ngat OR co_sung_moi_luoi_co_hong OR co_dau_bung_non_lien_tuc) THEN 'NGUY_CO_PHAN_VE'::text
    ELSE 'CHUYEN_BUOC_1'::text
END) STORED,
    xac_nhan_muon_goi_cap_cuu boolean,
    da_nhan_nut_goi_cap_cuu boolean DEFAULT false NOT NULL,
    so_dien_thoai_cap_cuu character varying(20),
    thoi_diem_nhan_nut_goi timestamp with time zone,
    thoi_diem_bat_dau timestamp with time zone DEFAULT CURRENT_TIMESTAMP NOT NULL,
    thoi_diem_hoan_tat timestamp with time zone DEFAULT CURRENT_TIMESTAMP NOT NULL,
    thoi_diem_cap_nhat timestamp with time zone DEFAULT CURRENT_TIMESTAMP NOT NULL,
    CONSTRAINT ck_sanglocbaodongdo_goi_cap_cuu CHECK (((da_nhan_nut_goi_cap_cuu AND co_nguy_co_phan_ve AND (xac_nhan_muon_goi_cap_cuu IS TRUE) AND (thoi_diem_nhan_nut_goi IS NOT NULL) AND (so_dien_thoai_cap_cuu IS NOT NULL) AND (btrim((so_dien_thoai_cap_cuu)::text) <> ''::text)) OR ((NOT da_nhan_nut_goi_cap_cuu) AND (thoi_diem_nhan_nut_goi IS NULL) AND (so_dien_thoai_cap_cuu IS NULL)))),
    CONSTRAINT ck_sanglocbaodongdo_phien_ban CHECK ((btrim((phien_ban_bo_cau_hoi)::text) <> ''::text)),
    CONSTRAINT ck_sanglocbaodongdo_thoi_gian CHECK ((thoi_diem_hoan_tat >= thoi_diem_bat_dau)),
    CONSTRAINT ck_sanglocbaodongdo_xac_nhan CHECK (((co_nguy_co_phan_ve AND (xac_nhan_muon_goi_cap_cuu IS NOT NULL)) OR ((NOT co_nguy_co_phan_ve) AND (xac_nhan_muon_goi_cap_cuu IS NULL))))
);


--
-- TOC entry 4367 (class 0 OID 0)
-- Dependencies: 231
-- Name: TABLE sanglocbaodongdo; Type: COMMENT; Schema: public; Owner: -
--

COMMENT ON TABLE public.sanglocbaodongdo IS 'Mỗi dòng là một lượt sàng lọc báo động đỏ đã hoàn tất trước đăng nhập hoặc trước bước định danh.';


--
-- TOC entry 4368 (class 0 OID 0)
-- Dependencies: 231
-- Name: COLUMN sanglocbaodongdo.ma_phien_ung_dung; Type: COMMENT; Schema: public; Owner: -
--

COMMENT ON COLUMN public.sanglocbaodongdo.ma_phien_ung_dung IS 'Mã UUID duy nhất để ứng dụng gửi lại an toàn khi retry cùng một lượt sàng lọc.';


--
-- TOC entry 4369 (class 0 OID 0)
-- Dependencies: 231
-- Name: COLUMN sanglocbaodongdo.co_kho_tho_kho_khe_nghen_hong; Type: COMMENT; Schema: public; Owner: -
--

COMMENT ON COLUMN public.sanglocbaodongdo.co_kho_tho_kho_khe_nghen_hong IS 'Khó thở, thở khò khè hoặc cảm giác nghẹn họng.';


--
-- TOC entry 4370 (class 0 OID 0)
-- Dependencies: 231
-- Name: COLUMN sanglocbaodongdo.co_chong_mat_tuc_nguc_sap_ngat; Type: COMMENT; Schema: public; Owner: -
--

COMMENT ON COLUMN public.sanglocbaodongdo.co_chong_mat_tuc_nguc_sap_ngat IS 'Chóng mặt, xây xẩm mặt mày, tức ngực hoặc cảm thấy sắp ngất.';


--
-- TOC entry 4371 (class 0 OID 0)
-- Dependencies: 231
-- Name: COLUMN sanglocbaodongdo.co_sung_moi_luoi_co_hong; Type: COMMENT; Schema: public; Owner: -
--

COMMENT ON COLUMN public.sanglocbaodongdo.co_sung_moi_luoi_co_hong IS 'Sưng nề nhanh ở môi, lưỡi hoặc cổ họng.';


--
-- TOC entry 4372 (class 0 OID 0)
-- Dependencies: 231
-- Name: COLUMN sanglocbaodongdo.co_dau_bung_non_lien_tuc; Type: COMMENT; Schema: public; Owner: -
--

COMMENT ON COLUMN public.sanglocbaodongdo.co_dau_bung_non_lien_tuc IS 'Đau bụng quặn hoặc nôn mửa liên tục.';


--
-- TOC entry 4373 (class 0 OID 0)
-- Dependencies: 231
-- Name: COLUMN sanglocbaodongdo.da_nhan_nut_goi_cap_cuu; Type: COMMENT; Schema: public; Owner: -
--

COMMENT ON COLUMN public.sanglocbaodongdo.da_nhan_nut_goi_cap_cuu IS 'Chỉ ghi nhận thao tác yêu cầu mở cuộc gọi; không khẳng định cuộc gọi đã kết nối.';


--
-- TOC entry 230 (class 1259 OID 16506)
-- Name: sanglocbaodongdo_ma_luot_sang_loc_seq; Type: SEQUENCE; Schema: public; Owner: -
--

ALTER TABLE public.sanglocbaodongdo ALTER COLUMN ma_luot_sang_loc ADD GENERATED ALWAYS AS IDENTITY (
    SEQUENCE NAME public.sanglocbaodongdo_ma_luot_sang_loc_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1
);


--
-- TOC entry 234 (class 1259 OID 16547)
-- Name: taikhoan; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.taikhoan (
    ma_tai_khoan bigint NOT NULL,
    ma_nguoi bigint NOT NULL,
    ma_vai_tro bigint NOT NULL,
    ten_dang_nhap character varying(100) NOT NULL,
    mat_khau_ma_hoa text NOT NULL,
    trang_thai_hoat_dong boolean DEFAULT true NOT NULL,
    thoi_diem_tao timestamp with time zone DEFAULT CURRENT_TIMESTAMP NOT NULL,
    thoi_diem_cap_nhat timestamp with time zone DEFAULT CURRENT_TIMESTAMP NOT NULL,
    CONSTRAINT ck_tai_khoan_mat_khau CHECK ((btrim(mat_khau_ma_hoa) <> ''::text)),
    CONSTRAINT ck_tai_khoan_ten CHECK (((btrim((ten_dang_nhap)::text) <> ''::text) AND ((ten_dang_nhap)::text = btrim((ten_dang_nhap)::text)))),
    CONSTRAINT ck_tai_khoan_thoi_gian CHECK ((thoi_diem_cap_nhat >= thoi_diem_tao))
);


--
-- TOC entry 4374 (class 0 OID 0)
-- Dependencies: 234
-- Name: TABLE taikhoan; Type: COMMENT; Schema: public; Owner: -
--

COMMENT ON TABLE public.taikhoan IS 'Tài khoản đăng nhập; mỗi người tối đa một tài khoản.';


--
-- TOC entry 4375 (class 0 OID 0)
-- Dependencies: 234
-- Name: COLUMN taikhoan.mat_khau_ma_hoa; Type: COMMENT; Schema: public; Owner: -
--

COMMENT ON COLUMN public.taikhoan.mat_khau_ma_hoa IS 'Lưu password hash, không lưu mật khẩu rõ.';


--
-- TOC entry 233 (class 1259 OID 16546)
-- Name: taikhoan_ma_tai_khoan_seq; Type: SEQUENCE; Schema: public; Owner: -
--

ALTER TABLE public.taikhoan ALTER COLUMN ma_tai_khoan ADD GENERATED ALWAYS AS IDENTITY (
    SEQUENCE NAME public.taikhoan_ma_tai_khoan_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1
);


--
-- TOC entry 272 (class 1259 OID 17019)
-- Name: tepdinhkem; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.tepdinhkem (
    ma_tep_dinh_kem bigint NOT NULL,
    ma_ho_so bigint NOT NULL,
    ma_tai_khoan bigint,
    ten_tep_goc character varying(255) NOT NULL,
    duong_dan_luu_tru character varying(500) NOT NULL,
    duong_dan_url character varying(500),
    dinh_dang_tep character varying(50),
    loai_phuong_tien character varying(50),
    dung_luong_byte bigint,
    phan_loai_muc_dich character varying(100),
    mo_ta_tep text,
    diem_do_mo numeric(6,2),
    thoi_diem_tao timestamp with time zone DEFAULT CURRENT_TIMESTAMP NOT NULL,
    thoi_diem_cap_nhat timestamp with time zone DEFAULT CURRENT_TIMESTAMP NOT NULL,
    CONSTRAINT ck_tep_dung_luong CHECK ((dung_luong_byte > 0)),
    CONSTRAINT ck_tep_duong_dan CHECK ((btrim((duong_dan_luu_tru)::text) <> ''::text)),
    CONSTRAINT ck_tep_ten_goc CHECK ((btrim((ten_tep_goc)::text) <> ''::text))
);


--
-- TOC entry 4376 (class 0 OID 0)
-- Dependencies: 272
-- Name: TABLE tepdinhkem; Type: COMMENT; Schema: public; Owner: -
--

COMMENT ON TABLE public.tepdinhkem IS 'Tệp đính kèm (ảnh, tài liệu) theo hồ sơ.';


--
-- TOC entry 271 (class 1259 OID 17018)
-- Name: tepdinhkem_ma_tep_dinh_kem_seq; Type: SEQUENCE; Schema: public; Owner: -
--

ALTER TABLE public.tepdinhkem ALTER COLUMN ma_tep_dinh_kem ADD GENERATED ALWAYS AS IDENTITY (
    SEQUENCE NAME public.tepdinhkem_ma_tep_dinh_kem_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1
);


--
-- TOC entry 268 (class 1259 OID 16988)
-- Name: thuoc; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.thuoc (
    ma_thuoc character varying(50) NOT NULL,
    ten_thuoc character varying(255) NOT NULL,
    hoat_chat character varying(255),
    nhom_dieu_tri character varying(100),
    thoi_diem_tao timestamp with time zone DEFAULT CURRENT_TIMESTAMP NOT NULL,
    thoi_diem_cap_nhat timestamp with time zone DEFAULT CURRENT_TIMESTAMP NOT NULL,
    CONSTRAINT ck_thuoc_nhom_dieu_tri CHECK (((nhom_dieu_tri IS NULL) OR ((nhom_dieu_tri)::text = ANY ((ARRAY['Khang histamine H1 TH2'::character varying, 'Sinh hoc/dich'::character varying, 'Uc che mien dich'::character varying, 'Corticosteroid toan than'::character varying, 'Khac'::character varying])::text[])))),
    CONSTRAINT ck_thuoc_ten CHECK ((btrim((ten_thuoc)::text) <> ''::text))
);


--
-- TOC entry 4377 (class 0 OID 0)
-- Dependencies: 268
-- Name: TABLE thuoc; Type: COMMENT; Schema: public; Owner: -
--

COMMENT ON TABLE public.thuoc IS 'Danh mục thuốc điều trị.';


--
-- TOC entry 243 (class 1259 OID 16681)
-- Name: tiensubanthan; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.tiensubanthan (
    ma_tien_su_ban_than bigint NOT NULL,
    ma_ho_so bigint NOT NULL,
    tien_su_co_dia boolean,
    tien_su_co_dia_ghi_ro text,
    tien_su_tuyen_giap boolean,
    tien_su_tuyen_giap_ghi_ro text,
    tien_su_tu_mien boolean,
    tien_su_tu_mien_ghi_ro text,
    tien_su_di_ung boolean,
    tien_su_di_ung_ghi_ro text,
    tien_su_phan_ve boolean,
    tien_su_phan_ve_ghi_ro text,
    tien_su_viem_nhiem_man boolean,
    tien_su_viem_nhiem_man_ghi_ro text,
    tien_su_benh_khac boolean,
    tien_su_benh_khac_ghi_ro text,
    CONSTRAINT ck_detail_tien_su_benh_khac CHECK ((((tien_su_benh_khac IS TRUE) AND (tien_su_benh_khac_ghi_ro IS NOT NULL) AND (btrim(tien_su_benh_khac_ghi_ro) <> ''::text)) OR ((NOT (tien_su_benh_khac IS TRUE)) AND (tien_su_benh_khac_ghi_ro IS NULL)))),
    CONSTRAINT ck_detail_tien_su_co_dia CHECK ((((tien_su_co_dia IS TRUE) AND (tien_su_co_dia_ghi_ro IS NOT NULL) AND (btrim(tien_su_co_dia_ghi_ro) <> ''::text)) OR ((NOT (tien_su_co_dia IS TRUE)) AND (tien_su_co_dia_ghi_ro IS NULL)))),
    CONSTRAINT ck_detail_tien_su_di_ung CHECK ((((tien_su_di_ung IS TRUE) AND (tien_su_di_ung_ghi_ro IS NOT NULL) AND (btrim(tien_su_di_ung_ghi_ro) <> ''::text)) OR ((NOT (tien_su_di_ung IS TRUE)) AND (tien_su_di_ung_ghi_ro IS NULL)))),
    CONSTRAINT ck_detail_tien_su_phan_ve CHECK ((((tien_su_phan_ve IS TRUE) AND (tien_su_phan_ve_ghi_ro IS NOT NULL) AND (btrim(tien_su_phan_ve_ghi_ro) <> ''::text)) OR ((NOT (tien_su_phan_ve IS TRUE)) AND (tien_su_phan_ve_ghi_ro IS NULL)))),
    CONSTRAINT ck_detail_tien_su_tu_mien CHECK ((((tien_su_tu_mien IS TRUE) AND (tien_su_tu_mien_ghi_ro IS NOT NULL) AND (btrim(tien_su_tu_mien_ghi_ro) <> ''::text)) OR ((NOT (tien_su_tu_mien IS TRUE)) AND (tien_su_tu_mien_ghi_ro IS NULL)))),
    CONSTRAINT ck_detail_tien_su_tuyen_giap CHECK ((((tien_su_tuyen_giap IS TRUE) AND (tien_su_tuyen_giap_ghi_ro IS NOT NULL) AND (btrim(tien_su_tuyen_giap_ghi_ro) <> ''::text)) OR ((NOT (tien_su_tuyen_giap IS TRUE)) AND (tien_su_tuyen_giap_ghi_ro IS NULL)))),
    CONSTRAINT ck_detail_tien_su_viem_nhiem_man CHECK ((((tien_su_viem_nhiem_man IS TRUE) AND (tien_su_viem_nhiem_man_ghi_ro IS NOT NULL) AND (btrim(tien_su_viem_nhiem_man_ghi_ro) <> ''::text)) OR ((NOT (tien_su_viem_nhiem_man IS TRUE)) AND (tien_su_viem_nhiem_man_ghi_ro IS NULL)))),
    CONSTRAINT ck_tsbt_benh_khac_ghi_ro CHECK ((btrim(tien_su_benh_khac_ghi_ro) <> ''::text)),
    CONSTRAINT ck_tsbt_co_dia_ghi_ro CHECK ((btrim(tien_su_co_dia_ghi_ro) <> ''::text)),
    CONSTRAINT ck_tsbt_di_ung_ghi_ro CHECK ((btrim(tien_su_di_ung_ghi_ro) <> ''::text)),
    CONSTRAINT ck_tsbt_phan_ve_ghi_ro CHECK ((btrim(tien_su_phan_ve_ghi_ro) <> ''::text)),
    CONSTRAINT ck_tsbt_tu_mien_ghi_ro CHECK ((btrim(tien_su_tu_mien_ghi_ro) <> ''::text)),
    CONSTRAINT ck_tsbt_tuyen_giap_ghi_ro CHECK ((btrim(tien_su_tuyen_giap_ghi_ro) <> ''::text)),
    CONSTRAINT ck_tsbt_viem_nhiem_man_ghi_ro CHECK ((btrim(tien_su_viem_nhiem_man_ghi_ro) <> ''::text))
);


--
-- TOC entry 4378 (class 0 OID 0)
-- Dependencies: 243
-- Name: TABLE tiensubanthan; Type: COMMENT; Schema: public; Owner: -
--

COMMENT ON TABLE public.tiensubanthan IS 'Tiền sử bản thân ghi nhận theo hồ sơ bệnh án.';


--
-- TOC entry 242 (class 1259 OID 16680)
-- Name: tiensubanthan_ma_tien_su_ban_than_seq; Type: SEQUENCE; Schema: public; Owner: -
--

ALTER TABLE public.tiensubanthan ALTER COLUMN ma_tien_su_ban_than ADD GENERATED ALWAYS AS IDENTITY (
    SEQUENCE NAME public.tiensubanthan_ma_tien_su_ban_than_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1
);


--
-- TOC entry 251 (class 1259 OID 16773)
-- Name: tinhtrangnhiemtrung; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.tinhtrangnhiemtrung (
    ma_tinh_trang_nhiem_trung bigint NOT NULL,
    ma_ho_so bigint NOT NULL,
    ho_hap_ho boolean,
    ho_hap_dau_hong boolean,
    ho_hap_hat_hoi boolean,
    ho_hap_so_mui boolean,
    ho_hap_thoi_gian numeric,
    ho_hap_khoang_cach numeric,
    tiet_nieu_tieu_rat boolean,
    tiet_nieu_tieu_buot boolean,
    tiet_nieu_thoi_gian numeric,
    tiet_nieu_khoang_cach numeric,
    da_mun boolean,
    da_nhot boolean,
    da_thoi_gian numeric,
    da_khoang_cach numeric,
    khac_ghi_ro text,
    khac_thoi_gian numeric,
    khac_khoang_cach numeric,
    CONSTRAINT ck_nhiem_trung_da_khoang_cach CHECK (((da_khoang_cach >= (0)::numeric) AND (da_khoang_cach < 'Infinity'::numeric))),
    CONSTRAINT ck_nhiem_trung_da_thoi_gian CHECK (((da_thoi_gian >= (0)::numeric) AND (da_thoi_gian < 'Infinity'::numeric))),
    CONSTRAINT ck_nhiem_trung_ho_hap_khoang_cach CHECK (((ho_hap_khoang_cach >= (0)::numeric) AND (ho_hap_khoang_cach < 'Infinity'::numeric))),
    CONSTRAINT ck_nhiem_trung_ho_hap_thoi_gian CHECK (((ho_hap_thoi_gian >= (0)::numeric) AND (ho_hap_thoi_gian < 'Infinity'::numeric))),
    CONSTRAINT ck_nhiem_trung_khac_ghi_ro CHECK ((btrim(khac_ghi_ro) <> ''::text)),
    CONSTRAINT ck_nhiem_trung_khac_khoang_cach CHECK (((khac_khoang_cach >= (0)::numeric) AND (khac_khoang_cach < 'Infinity'::numeric))),
    CONSTRAINT ck_nhiem_trung_khac_thoi_gian CHECK (((khac_thoi_gian >= (0)::numeric) AND (khac_thoi_gian < 'Infinity'::numeric))),
    CONSTRAINT ck_nhiem_trung_tiet_nieu_khoang_cach CHECK (((tiet_nieu_khoang_cach >= (0)::numeric) AND (tiet_nieu_khoang_cach < 'Infinity'::numeric))),
    CONSTRAINT ck_nhiem_trung_tiet_nieu_thoi_gian CHECK (((tiet_nieu_thoi_gian >= (0)::numeric) AND (tiet_nieu_thoi_gian < 'Infinity'::numeric)))
);


--
-- TOC entry 4379 (class 0 OID 0)
-- Dependencies: 251
-- Name: TABLE tinhtrangnhiemtrung; Type: COMMENT; Schema: public; Owner: -
--

COMMENT ON TABLE public.tinhtrangnhiemtrung IS 'Tình trạng nhiễm trùng ghi nhận trong bệnh án cấp.';


--
-- TOC entry 250 (class 1259 OID 16772)
-- Name: tinhtrangnhiemtrung_ma_tinh_trang_nhiem_trung_seq; Type: SEQUENCE; Schema: public; Owner: -
--

ALTER TABLE public.tinhtrangnhiemtrung ALTER COLUMN ma_tinh_trang_nhiem_trung ADD GENERATED ALWAYS AS IDENTITY (
    SEQUENCE NAME public.tinhtrangnhiemtrung_ma_tinh_trang_nhiem_trung_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1
);


--
-- TOC entry 293 (class 1259 OID 17371)
-- Name: v_chukytheodoiuas7; Type: VIEW; Schema: public; Owner: -
--

CREATE VIEW public.v_chukytheodoiuas7 AS
 SELECT ma_chu_ky,
    ma_benh_nhan,
    ngay_bat_dau,
    ngay_ket_thuc,
    trang_thai_chu_ky,
    thoi_diem_tao,
    thoi_diem_cap_nhat,
    ( SELECT (count(*))::smallint AS count
           FROM public.nhatkyuashangngay n
          WHERE ((n.ma_chu_ky = c.ma_chu_ky) AND ((n.trang_thai_ngay)::text = 'HOP_LE'::text))) AS so_ngay_hop_le
   FROM public.chukytheodoiuas7 c;


--
-- TOC entry 4380 (class 0 OID 0)
-- Dependencies: 293
-- Name: VIEW v_chukytheodoiuas7; Type: COMMENT; Schema: public; Owner: -
--

COMMENT ON VIEW public.v_chukytheodoiuas7 IS 'Đọc chu kỳ kèm số ngày HOP_LE tính trực tiếp từ nhật ký. Không ghi so_ngay_hop_le vào bảng chu kỳ.';


--
-- TOC entry 226 (class 1259 OID 16459)
-- Name: vaitro; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.vaitro (
    ma_vai_tro bigint NOT NULL,
    ten_vai_tro character varying(50) NOT NULL,
    ten_hien_thi character varying(100) NOT NULL,
    mo_ta_vai_tro text,
    thoi_diem_tao timestamp with time zone DEFAULT CURRENT_TIMESTAMP NOT NULL,
    thoi_diem_cap_nhat timestamp with time zone DEFAULT CURRENT_TIMESTAMP NOT NULL,
    CONSTRAINT ck_vai_tro_hien_thi CHECK ((btrim((ten_hien_thi)::text) <> ''::text)),
    CONSTRAINT ck_vai_tro_ten CHECK ((btrim((ten_vai_tro)::text) <> ''::text)),
    CONSTRAINT ck_vai_tro_thoi_gian CHECK ((thoi_diem_cap_nhat >= thoi_diem_tao))
);


--
-- TOC entry 4381 (class 0 OID 0)
-- Dependencies: 226
-- Name: TABLE vaitro; Type: COMMENT; Schema: public; Owner: -
--

COMMENT ON TABLE public.vaitro IS 'Vai trò hệ thống (Admin, Bác sĩ, ...).';


--
-- TOC entry 225 (class 1259 OID 16458)
-- Name: vaitro_ma_vai_tro_seq; Type: SEQUENCE; Schema: public; Owner: -
--

ALTER TABLE public.vaitro ALTER COLUMN ma_vai_tro ADD GENERATED ALWAYS AS IDENTITY (
    SEQUENCE NAME public.vaitro_ma_vai_tro_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1
);


--
-- TOC entry 235 (class 1259 OID 16572)
-- Name: vaitroquyenhan; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.vaitroquyenhan (
    ma_vai_tro bigint NOT NULL,
    ma_quyen_han bigint NOT NULL,
    thoi_diem_gan timestamp with time zone DEFAULT CURRENT_TIMESTAMP NOT NULL,
    ma_nguoi_gan bigint
);


--
-- TOC entry 4382 (class 0 OID 0)
-- Dependencies: 235
-- Name: TABLE vaitroquyenhan; Type: COMMENT; Schema: public; Owner: -
--

COMMENT ON TABLE public.vaitroquyenhan IS 'Thực thể kết hợp N:M giữa VaiTro và QuyenHan.';


--
-- TOC entry 4383 (class 0 OID 0)
-- Dependencies: 235
-- Name: COLUMN vaitroquyenhan.ma_nguoi_gan; Type: COMMENT; Schema: public; Owner: -
--

COMMENT ON COLUMN public.vaitroquyenhan.ma_nguoi_gan IS 'Tham chiếu Nguoi; NULL khi hệ thống khởi tạo.';


--
-- TOC entry 290 (class 1259 OID 17206)
-- Name: vitritonthuong; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.vitritonthuong (
    ma_vi_tri_ton_thuong bigint NOT NULL,
    ma_dot_ton_thuong_da bigint NOT NULL,
    vi_tri_co_the character varying(255),
    thoi_diem_xuat_hien timestamp with time zone,
    ten_thuoc_lien_quan character varying(255),
    thoi_gian_dung_thuoc_truoc_khi_xuat_hien character varying(100),
    hoan_canh_xuat_hien character varying(255),
    hoan_canh_xuat_hien_khac text,
    don_vi_thoi_gian character varying(50),
    thoi_diem_tao timestamp with time zone DEFAULT CURRENT_TIMESTAMP NOT NULL,
    thoi_diem_cap_nhat timestamp with time zone DEFAULT CURRENT_TIMESTAMP NOT NULL,
    CONSTRAINT ck_vitritonthuong_hoancanh CHECK ((((NOT ((hoan_canh_xuat_hien)::text IS DISTINCT FROM 'Khac'::text)) AND (hoan_canh_xuat_hien_khac IS NOT NULL) AND (btrim(hoan_canh_xuat_hien_khac) <> ''::text)) OR ((NOT (NOT ((hoan_canh_xuat_hien)::text IS DISTINCT FROM 'Khac'::text))) AND (hoan_canh_xuat_hien_khac IS NULL))))
);


--
-- TOC entry 4384 (class 0 OID 0)
-- Dependencies: 290
-- Name: TABLE vitritonthuong; Type: COMMENT; Schema: public; Owner: -
--

COMMENT ON TABLE public.vitritonthuong IS 'Vị trí tổn thương trên cơ thể theo đợt.';


--
-- TOC entry 289 (class 1259 OID 17205)
-- Name: vitritonthuong_ma_vi_tri_ton_thuong_seq; Type: SEQUENCE; Schema: public; Owner: -
--

ALTER TABLE public.vitritonthuong ALTER COLUMN ma_vi_tri_ton_thuong ADD GENERATED ALWAYS AS IDENTITY (
    SEQUENCE NAME public.vitritonthuong_ma_vi_tri_ton_thuong_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1
);

--
-- TOC entry 4385 (class 0 OID 0)
-- Dependencies: 291
-- Name: anhchuptonthuong_ma_anh_seq; Type: SEQUENCE SET; Schema: public; Owner: -
--

SELECT pg_catalog.setval('public.anhchuptonthuong_ma_anh_seq', 1, false);


--
-- TOC entry 4386 (class 0 OID 0)
-- Dependencies: 248
-- Name: benhsucacdotbenhtruoc_ma_tien_su_seq; Type: SEQUENCE SET; Schema: public; Owner: -
--

SELECT pg_catalog.setval('public.benhsucacdotbenhtruoc_ma_tien_su_seq', 1, false);


--
-- TOC entry 4387 (class 0 OID 0)
-- Dependencies: 277
-- Name: chidanngungthuoc_ma_chi_dan_ngung_seq; Type: SEQUENCE SET; Schema: public; Owner: -
--

SELECT pg_catalog.setval('public.chidanngungthuoc_ma_chi_dan_ngung_seq', 1, false);


--
-- TOC entry 4388 (class 0 OID 0)
-- Dependencies: 217
-- Name: chinhanh_ma_chi_nhanh_seq; Type: SEQUENCE SET; Schema: public; Owner: -
--

SELECT pg_catalog.setval('public.chinhanh_ma_chi_nhanh_seq', 1, true);


--
-- TOC entry 4389 (class 0 OID 0)
-- Dependencies: 275
-- Name: chitietdonthuoc_ma_chi_tiet_don_thuoc_seq; Type: SEQUENCE SET; Schema: public; Owner: -
--

SELECT pg_catalog.setval('public.chitietdonthuoc_ma_chi_tiet_don_thuoc_seq', 1, false);


--
-- TOC entry 4390 (class 0 OID 0)
-- Dependencies: 266
-- Name: chitietketquanghiemphap_ma_chi_tiet_ket_qua_nghiem_phap_seq; Type: SEQUENCE SET; Schema: public; Owner: -
--

SELECT pg_catalog.setval('public.chitietketquanghiemphap_ma_chi_tiet_ket_qua_nghiem_phap_seq', 1, false);


--
-- TOC entry 4391 (class 0 OID 0)
-- Dependencies: 254
-- Name: chitiettonthuongcaptinh_ma_chi_tiet_ton_thuong_cap_tinh_seq; Type: SEQUENCE SET; Schema: public; Owner: -
--

SELECT pg_catalog.setval('public.chitiettonthuongcaptinh_ma_chi_tiet_ton_thuong_cap_tinh_seq', 1, false);


--
-- TOC entry 4392 (class 0 OID 0)
-- Dependencies: 256
-- Name: chitiettonthuongsanphu_ma_chi_tiet_ton_thuong_seq; Type: SEQUENCE SET; Schema: public; Owner: -
--

SELECT pg_catalog.setval('public.chitiettonthuongsanphu_ma_chi_tiet_ton_thuong_seq', 1, false);


--
-- TOC entry 4393 (class 0 OID 0)
-- Dependencies: 273
-- Name: chukytheodoiuas7_ma_chu_ky_seq; Type: SEQUENCE SET; Schema: public; Owner: -
--

SELECT pg_catalog.setval('public.chukytheodoiuas7_ma_chu_ky_seq', 1, false);


--
-- TOC entry 4394 (class 0 OID 0)
-- Dependencies: 221
-- Name: dacdiemsanphu_ma_dac_diem_san_phu_seq; Type: SEQUENCE SET; Schema: public; Owner: -
--

SELECT pg_catalog.setval('public.dacdiemsanphu_ma_dac_diem_san_phu_seq', 1, false);


--
-- TOC entry 4395 (class 0 OID 0)
-- Dependencies: 281
-- Name: danhgiamucdohoatdongbenh_ma_danh_gia_hoat_dong_seq; Type: SEQUENCE SET; Schema: public; Owner: -
--

SELECT pg_catalog.setval('public.danhgiamucdohoatdongbenh_ma_danh_gia_hoat_dong_seq', 1, false);


--
-- TOC entry 4396 (class 0 OID 0)
-- Dependencies: 252
-- Name: dauhieusinhton_ma_dau_hieu_sinh_ton_seq; Type: SEQUENCE SET; Schema: public; Owner: -
--

SELECT pg_catalog.setval('public.dauhieusinhton_ma_dau_hieu_sinh_ton_seq', 1, false);


--
-- TOC entry 4397 (class 0 OID 0)
-- Dependencies: 269
-- Name: donthuoc_ma_don_thuoc_seq; Type: SEQUENCE SET; Schema: public; Owner: -
--

SELECT pg_catalog.setval('public.donthuoc_ma_don_thuoc_seq', 1, false);


--
-- TOC entry 4398 (class 0 OID 0)
-- Dependencies: 287
-- Name: dottonthuongda_ma_dot_ton_thuong_da_seq; Type: SEQUENCE SET; Schema: public; Owner: -
--

SELECT pg_catalog.setval('public.dottonthuongda_ma_dot_ton_thuong_da_seq', 1, false);


--
-- TOC entry 4399 (class 0 OID 0)
-- Dependencies: 244
-- Name: hoancanhkhoiphatdiung_ma_hoan_canh_khoi_phat_seq; Type: SEQUENCE SET; Schema: public; Owner: -
--

SELECT pg_catalog.setval('public.hoancanhkhoiphatdiung_ma_hoan_canh_khoi_phat_seq', 1, false);


--
-- TOC entry 4400 (class 0 OID 0)
-- Dependencies: 236
-- Name: hosobenhan_ma_ho_so_seq; Type: SEQUENCE SET; Schema: public; Owner: -
--

SELECT pg_catalog.setval('public.hosobenhan_ma_ho_so_seq', 1, false);


--
-- TOC entry 4401 (class 0 OID 0)
-- Dependencies: 260
-- Name: ketquacanlamsang_ma_ket_qua_can_lam_sang_seq; Type: SEQUENCE SET; Schema: public; Owner: -
--

SELECT pg_catalog.setval('public.ketquacanlamsang_ma_ket_qua_can_lam_sang_seq', 1, false);


--
-- TOC entry 4402 (class 0 OID 0)
-- Dependencies: 285
-- Name: ketquaproms_ma_ket_qua_proms_seq; Type: SEQUENCE SET; Schema: public; Owner: -
--

SELECT pg_catalog.setval('public.ketquaproms_ma_ket_qua_proms_seq', 1, false);


--
-- TOC entry 4403 (class 0 OID 0)
-- Dependencies: 294
-- Name: khoaphong_ma_khoa_phong_seq; Type: SEQUENCE SET; Schema: public; Owner: -
--

SELECT pg_catalog.setval('public.khoaphong_ma_khoa_phong_seq', 1, false);


--
-- TOC entry 4404 (class 0 OID 0)
-- Dependencies: 258
-- Name: loainghiemphap_ma_nghiem_phap_seq; Type: SEQUENCE SET; Schema: public; Owner: -
--

SELECT pg_catalog.setval('public.loainghiemphap_ma_nghiem_phap_seq', 9, true);


--
-- TOC entry 4405 (class 0 OID 0)
-- Dependencies: 223
-- Name: nguoi_ma_nguoi_seq; Type: SEQUENCE SET; Schema: public; Owner: -
--

SELECT pg_catalog.setval('public.nguoi_ma_nguoi_seq', 13, true);


--
-- TOC entry 4406 (class 0 OID 0)
-- Dependencies: 283
-- Name: nhatkyaashangngay_ma_nhat_ky_aas_seq; Type: SEQUENCE SET; Schema: public; Owner: -
--

SELECT pg_catalog.setval('public.nhatkyaashangngay_ma_nhat_ky_aas_seq', 1, false);


--
-- TOC entry 4407 (class 0 OID 0)
-- Dependencies: 279
-- Name: nhatkyuashangngay_ma_nhat_ky_uas_seq; Type: SEQUENCE SET; Schema: public; Owner: -
--

SELECT pg_catalog.setval('public.nhatkyuashangngay_ma_nhat_ky_uas_seq', 1, false);


--
-- TOC entry 4408 (class 0 OID 0)
-- Dependencies: 240
-- Name: phienkham_ma_phien_kham_seq; Type: SEQUENCE SET; Schema: public; Owner: -
--

SELECT pg_catalog.setval('public.phienkham_ma_phien_kham_seq', 1, false);


--
-- TOC entry 4409 (class 0 OID 0)
-- Dependencies: 264
-- Name: phiennghiemphapkichthich_ma_phien_nghiem_phap_seq; Type: SEQUENCE SET; Schema: public; Owner: -
--

SELECT pg_catalog.setval('public.phiennghiemphapkichthich_ma_phien_nghiem_phap_seq', 1, false);


--
-- TOC entry 4410 (class 0 OID 0)
-- Dependencies: 219
-- Name: phongkham_ma_phong_kham_seq; Type: SEQUENCE SET; Schema: public; Owner: -
--

SELECT pg_catalog.setval('public.phongkham_ma_phong_kham_seq', 1, false);


--
-- TOC entry 4411 (class 0 OID 0)
-- Dependencies: 227
-- Name: quyenhan_ma_quyen_han_seq; Type: SEQUENCE SET; Schema: public; Owner: -
--

SELECT pg_catalog.setval('public.quyenhan_ma_quyen_han_seq', 2, true);


--
-- TOC entry 4412 (class 0 OID 0)
-- Dependencies: 230
-- Name: sanglocbaodongdo_ma_luot_sang_loc_seq; Type: SEQUENCE SET; Schema: public; Owner: -
--

SELECT pg_catalog.setval('public.sanglocbaodongdo_ma_luot_sang_loc_seq', 1, false);


--
-- TOC entry 4413 (class 0 OID 0)
-- Dependencies: 233
-- Name: taikhoan_ma_tai_khoan_seq; Type: SEQUENCE SET; Schema: public; Owner: -
--

SELECT pg_catalog.setval('public.taikhoan_ma_tai_khoan_seq', 12, true);


--
-- TOC entry 4414 (class 0 OID 0)
-- Dependencies: 271
-- Name: tepdinhkem_ma_tep_dinh_kem_seq; Type: SEQUENCE SET; Schema: public; Owner: -
--

SELECT pg_catalog.setval('public.tepdinhkem_ma_tep_dinh_kem_seq', 1, false);


--
-- TOC entry 4415 (class 0 OID 0)
-- Dependencies: 242
-- Name: tiensubanthan_ma_tien_su_ban_than_seq; Type: SEQUENCE SET; Schema: public; Owner: -
--

SELECT pg_catalog.setval('public.tiensubanthan_ma_tien_su_ban_than_seq', 1, false);


--
-- TOC entry 4416 (class 0 OID 0)
-- Dependencies: 250
-- Name: tinhtrangnhiemtrung_ma_tinh_trang_nhiem_trung_seq; Type: SEQUENCE SET; Schema: public; Owner: -
--

SELECT pg_catalog.setval('public.tinhtrangnhiemtrung_ma_tinh_trang_nhiem_trung_seq', 1, false);


--
-- TOC entry 4417 (class 0 OID 0)
-- Dependencies: 225
-- Name: vaitro_ma_vai_tro_seq; Type: SEQUENCE SET; Schema: public; Owner: -
--

SELECT pg_catalog.setval('public.vaitro_ma_vai_tro_seq', 4, true);


--
-- TOC entry 4418 (class 0 OID 0)
-- Dependencies: 289
-- Name: vitritonthuong_ma_vi_tri_ton_thuong_seq; Type: SEQUENCE SET; Schema: public; Owner: -
--

SELECT pg_catalog.setval('public.vitritonthuong_ma_vi_tri_ton_thuong_seq', 1, false);


--
-- TOC entry 3799 (class 2606 OID 16440)
-- Name: dacdiemsanphu dacdiemsanphu_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.dacdiemsanphu
    ADD CONSTRAINT dacdiemsanphu_pkey PRIMARY KEY (ma_dac_diem_san_phu);


--
-- TOC entry 3801 (class 2606 OID 16442)
-- Name: dacdiemsanphu dacdiemsanphu_ten_dac_diem_key; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.dacdiemsanphu
    ADD CONSTRAINT dacdiemsanphu_ten_dac_diem_key UNIQUE (ten_dac_diem);


--
-- TOC entry 3795 (class 2606 OID 16424)
-- Name: phongkham phongkham_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.phongkham
    ADD CONSTRAINT phongkham_pkey PRIMARY KEY (ma_phong_kham);


--
-- TOC entry 3970 (class 2606 OID 17233)
-- Name: anhchuptonthuong pk_anhchuptonthuong; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.anhchuptonthuong
    ADD CONSTRAINT pk_anhchuptonthuong PRIMARY KEY (ma_anh);


--
-- TOC entry 3813 (class 2606 OID 16498)
-- Name: benhnhan pk_benh_nhan; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.benhnhan
    ADD CONSTRAINT pk_benh_nhan PRIMARY KEY (ma_benh_nhan);


--
-- TOC entry 3845 (class 2606 OID 16630)
-- Name: benhanmaydaycap pk_benhanmaydaycap; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.benhanmaydaycap
    ADD CONSTRAINT pk_benhanmaydaycap PRIMARY KEY (ma_ho_so);


--
-- TOC entry 3847 (class 2606 OID 16646)
-- Name: benhanmaydayman pk_benhanmaydayman; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.benhanmaydayman
    ADD CONSTRAINT pk_benhanmaydayman PRIMARY KEY (ma_ho_so);


--
-- TOC entry 3874 (class 2606 OID 16764)
-- Name: benhsucacdotbenhtruoc pk_benhsucacdotbenhtruoc; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.benhsucacdotbenhtruoc
    ADD CONSTRAINT pk_benhsucacdotbenhtruoc PRIMARY KEY (ma_tien_su);


--
-- TOC entry 3793 (class 2606 OID 16417)
-- Name: chinhanh pk_chi_nhanh; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.chinhanh
    ADD CONSTRAINT pk_chi_nhanh PRIMARY KEY (ma_chi_nhanh);


--
-- TOC entry 3916 (class 2606 OID 16977)
-- Name: chitietketquanghiemphap pk_chi_tiet_kqnp; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.chitietketquanghiemphap
    ADD CONSTRAINT pk_chi_tiet_kqnp PRIMARY KEY (ma_chi_tiet_ket_qua_nghiem_phap);


--
-- TOC entry 3938 (class 2606 OID 17084)
-- Name: chidanngungthuoc pk_chidanngungthuoc; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.chidanngungthuoc
    ADD CONSTRAINT pk_chidanngungthuoc PRIMARY KEY (ma_chi_dan_ngung);


--
-- TOC entry 3935 (class 2606 OID 17064)
-- Name: chitietdonthuoc pk_chitietdonthuoc; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.chitietdonthuoc
    ADD CONSTRAINT pk_chitietdonthuoc PRIMARY KEY (ma_chi_tiet_don_thuoc);


--
-- TOC entry 3887 (class 2606 OID 16836)
-- Name: chitiettonthuongcaptinh pk_chitiettonthuongcaptinh; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.chitiettonthuongcaptinh
    ADD CONSTRAINT pk_chitiettonthuongcaptinh PRIMARY KEY (ma_chi_tiet_ton_thuong_cap_tinh);


--
-- TOC entry 3891 (class 2606 OID 16852)
-- Name: chitiettonthuongsanphu pk_chitiettonthuongsanphu; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.chitiettonthuongsanphu
    ADD CONSTRAINT pk_chitiettonthuongsanphu PRIMARY KEY (ma_chi_tiet_ton_thuong);


--
-- TOC entry 3929 (class 2606 OID 17050)
-- Name: chukytheodoiuas7 pk_chukytheodoiuas7; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.chukytheodoiuas7
    ADD CONSTRAINT pk_chukytheodoiuas7 PRIMARY KEY (ma_chu_ky);


--
-- TOC entry 3948 (class 2606 OID 17137)
-- Name: danhgiamucdohoatdongbenh pk_danhgiamucdohoatdongbenh; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.danhgiamucdohoatdongbenh
    ADD CONSTRAINT pk_danhgiamucdohoatdongbenh PRIMARY KEY (ma_danh_gia_hoat_dong);


--
-- TOC entry 3884 (class 2606 OID 16812)
-- Name: dauhieusinhton pk_dauhieusinhton; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.dauhieusinhton
    ADD CONSTRAINT pk_dauhieusinhton PRIMARY KEY (ma_dau_hieu_sinh_ton);


--
-- TOC entry 3922 (class 2606 OID 17012)
-- Name: donthuoc pk_donthuoc; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.donthuoc
    ADD CONSTRAINT pk_donthuoc PRIMARY KEY (ma_don_thuoc);


--
-- TOC entry 3960 (class 2606 OID 17194)
-- Name: dottonthuongda pk_dottonthuongda; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.dottonthuongda
    ADD CONSTRAINT pk_dottonthuongda PRIMARY KEY (ma_dot_ton_thuong_da);


--
-- TOC entry 3866 (class 2606 OID 16713)
-- Name: hoancanhkhoiphatdiung pk_hoancanhkhoiphatdiung; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.hoancanhkhoiphatdiung
    ADD CONSTRAINT pk_hoancanhkhoiphatdiung PRIMARY KEY (ma_hoan_canh_khoi_phat);


--
-- TOC entry 3839 (class 2606 OID 16609)
-- Name: hosobenhan pk_hosobenhan; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.hosobenhan
    ADD CONSTRAINT pk_hosobenhan PRIMARY KEY (ma_ho_so);


--
-- TOC entry 3956 (class 2606 OID 17179)
-- Name: ketquaproms pk_ketquaproms; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.ketquaproms
    ADD CONSTRAINT pk_ketquaproms PRIMARY KEY (ma_ket_qua_proms);


--
-- TOC entry 3972 (class 2606 OID 17481)
-- Name: khoaphong pk_khoa_phong; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.khoaphong
    ADD CONSTRAINT pk_khoa_phong PRIMARY KEY (ma_khoa_phong);


--
-- TOC entry 3902 (class 2606 OID 16885)
-- Name: ketquacanlamsang pk_kqcls; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.ketquacanlamsang
    ADD CONSTRAINT pk_kqcls PRIMARY KEY (ma_ket_qua_can_lam_sang);


--
-- TOC entry 3906 (class 2606 OID 16907)
-- Name: ketquacanlamsangcap pk_kqcls_cap; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.ketquacanlamsangcap
    ADD CONSTRAINT pk_kqcls_cap PRIMARY KEY (ma_ket_qua_can_lam_sang);


--
-- TOC entry 3908 (class 2606 OID 16935)
-- Name: ketquacanlamsangman pk_kqcls_man; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.ketquacanlamsangman
    ADD CONSTRAINT pk_kqcls_man PRIMARY KEY (ma_ket_qua_can_lam_sang);


--
-- TOC entry 3893 (class 2606 OID 16870)
-- Name: loainghiemphap pk_loai_nghiem_phap; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.loainghiemphap
    ADD CONSTRAINT pk_loai_nghiem_phap PRIMARY KEY (ma_nghiem_phap);


--
-- TOC entry 3803 (class 2606 OID 16457)
-- Name: nguoi pk_nguoi; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.nguoi
    ADD CONSTRAINT pk_nguoi PRIMARY KEY (ma_nguoi);


--
-- TOC entry 3824 (class 2606 OID 16535)
-- Name: nhanvien pk_nhan_vien; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.nhanvien
    ADD CONSTRAINT pk_nhan_vien PRIMARY KEY (ma_nhan_vien);


--
-- TOC entry 3951 (class 2606 OID 17155)
-- Name: nhatkyaashangngay pk_nhatkyaashangngay; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.nhatkyaashangngay
    ADD CONSTRAINT pk_nhatkyaashangngay PRIMARY KEY (ma_nhat_ky_aas);


--
-- TOC entry 3942 (class 2606 OID 17101)
-- Name: nhatkyuashangngay pk_nhatkyuashangngay; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.nhatkyuashangngay
    ADD CONSTRAINT pk_nhatkyuashangngay PRIMARY KEY (ma_nhat_ky_uas);


--
-- TOC entry 3910 (class 2606 OID 16951)
-- Name: phiennghiemphapkichthich pk_phien_nghiem_phap; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.phiennghiemphapkichthich
    ADD CONSTRAINT pk_phien_nghiem_phap PRIMARY KEY (ma_phien_nghiem_phap);


--
-- TOC entry 3854 (class 2606 OID 16665)
-- Name: phienkham pk_phienkham; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.phienkham
    ADD CONSTRAINT pk_phienkham PRIMARY KEY (ma_phien_kham);


--
-- TOC entry 3870 (class 2606 OID 16729)
-- Name: phienkhamcap pk_phienkhamcap; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.phienkhamcap
    ADD CONSTRAINT pk_phienkhamcap PRIMARY KEY (ma_phien_kham);


--
-- TOC entry 3872 (class 2606 OID 16747)
-- Name: phienkhamman pk_phienkhamman; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.phienkhamman
    ADD CONSTRAINT pk_phienkhamman PRIMARY KEY (ma_phien_kham);


--
-- TOC entry 3809 (class 2606 OID 16485)
-- Name: quyenhan pk_quyen_han; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.quyenhan
    ADD CONSTRAINT pk_quyen_han PRIMARY KEY (ma_quyen_han);


--
-- TOC entry 3819 (class 2606 OID 16523)
-- Name: sanglocbaodongdo pk_sanglocbaodongdo; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.sanglocbaodongdo
    ADD CONSTRAINT pk_sanglocbaodongdo PRIMARY KEY (ma_luot_sang_loc);


--
-- TOC entry 3827 (class 2606 OID 16559)
-- Name: taikhoan pk_tai_khoan; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.taikhoan
    ADD CONSTRAINT pk_tai_khoan PRIMARY KEY (ma_tai_khoan);


--
-- TOC entry 3926 (class 2606 OID 17030)
-- Name: tepdinhkem pk_tepdinhkem; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.tepdinhkem
    ADD CONSTRAINT pk_tepdinhkem PRIMARY KEY (ma_tep_dinh_kem);


--
-- TOC entry 3918 (class 2606 OID 16998)
-- Name: thuoc pk_thuoc; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.thuoc
    ADD CONSTRAINT pk_thuoc PRIMARY KEY (ma_thuoc);


--
-- TOC entry 3862 (class 2606 OID 16694)
-- Name: tiensubanthan pk_tiensubanthan; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.tiensubanthan
    ADD CONSTRAINT pk_tiensubanthan PRIMARY KEY (ma_tien_su_ban_than);


--
-- TOC entry 3878 (class 2606 OID 16788)
-- Name: tinhtrangnhiemtrung pk_tinhtrangnhiemtrung; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.tinhtrangnhiemtrung
    ADD CONSTRAINT pk_tinhtrangnhiemtrung PRIMARY KEY (ma_tinh_trang_nhiem_trung);


--
-- TOC entry 3805 (class 2606 OID 16470)
-- Name: vaitro pk_vai_tro; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.vaitro
    ADD CONSTRAINT pk_vai_tro PRIMARY KEY (ma_vai_tro);


--
-- TOC entry 3834 (class 2606 OID 16577)
-- Name: vaitroquyenhan pk_vai_tro_quyen_han; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.vaitroquyenhan
    ADD CONSTRAINT pk_vai_tro_quyen_han PRIMARY KEY (ma_vai_tro, ma_quyen_han);


--
-- TOC entry 3963 (class 2606 OID 17214)
-- Name: vitritonthuong pk_vitritonthuong; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.vitritonthuong
    ADD CONSTRAINT pk_vitritonthuong PRIMARY KEY (ma_vi_tri_ton_thuong);


--
-- TOC entry 3815 (class 2606 OID 16500)
-- Name: benhnhan uq_benh_nhan_ma_his; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.benhnhan
    ADD CONSTRAINT uq_benh_nhan_ma_his UNIQUE (ma_his);


--
-- TOC entry 3876 (class 2606 OID 16766)
-- Name: benhsucacdotbenhtruoc uq_benhsucacdotbenhtruoc_hoso; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.benhsucacdotbenhtruoc
    ADD CONSTRAINT uq_benhsucacdotbenhtruoc_hoso UNIQUE (ma_ho_so);


--
-- TOC entry 3931 (class 2606 OID 17355)
-- Name: chukytheodoiuas7 uq_chuky_benhnhan_ngay; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.chukytheodoiuas7
    ADD CONSTRAINT uq_chuky_benhnhan_ngay UNIQUE (ma_chu_ky, ma_benh_nhan, ngay_bat_dau);


--
-- TOC entry 3868 (class 2606 OID 16715)
-- Name: hoancanhkhoiphatdiung uq_hoancanhkhoiphatdiung_hoso; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.hoancanhkhoiphatdiung
    ADD CONSTRAINT uq_hoancanhkhoiphatdiung_hoso UNIQUE (ma_ho_so);


--
-- TOC entry 3841 (class 2606 OID 17338)
-- Name: hosobenhan uq_hoso_benhnhan; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.hosobenhan
    ADD CONSTRAINT uq_hoso_benhnhan UNIQUE (ma_ho_so, ma_benh_nhan);


--
-- TOC entry 3843 (class 2606 OID 16611)
-- Name: hosobenhan uq_hosobenhan_ma_loai; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.hosobenhan
    ADD CONSTRAINT uq_hosobenhan_ma_loai UNIQUE (ma_ho_so, loai_benh_an);


--
-- TOC entry 3974 (class 2606 OID 17483)
-- Name: khoaphong uq_khoa_phong_chi_nhanh_ten; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.khoaphong
    ADD CONSTRAINT uq_khoa_phong_chi_nhanh_ten UNIQUE (ma_chi_nhanh, ten_khoa_phong);


--
-- TOC entry 3904 (class 2606 OID 16887)
-- Name: ketquacanlamsang uq_kqcls_ma_loai; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.ketquacanlamsang
    ADD CONSTRAINT uq_kqcls_ma_loai UNIQUE (ma_ket_qua_can_lam_sang, loai_ket_qua_can_lam_sang);


--
-- TOC entry 3895 (class 2606 OID 16872)
-- Name: loainghiemphap uq_loai_nghiem_phap_ten; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.loainghiemphap
    ADD CONSTRAINT uq_loai_nghiem_phap_ten UNIQUE (ten_nghiem_phap);


--
-- TOC entry 3897 (class 2606 OID 17446)
-- Name: loainghiemphap uq_nghiemphap_phanloai; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.loainghiemphap
    ADD CONSTRAINT uq_nghiemphap_phanloai UNIQUE (ma_nghiem_phap, la_can_nguyen_khac);


--
-- TOC entry 3953 (class 2606 OID 17157)
-- Name: nhatkyaashangngay uq_nhatkyaas_benhnhan_ngay; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.nhatkyaashangngay
    ADD CONSTRAINT uq_nhatkyaas_benhnhan_ngay UNIQUE (ma_benh_nhan, ngay_theo_doi);


--
-- TOC entry 3944 (class 2606 OID 17103)
-- Name: nhatkyuashangngay uq_nhatkyuas_benhnhan_ngay; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.nhatkyuashangngay
    ADD CONSTRAINT uq_nhatkyuas_benhnhan_ngay UNIQUE (ma_benh_nhan, ngay_cham_diem);


--
-- TOC entry 3856 (class 2606 OID 17384)
-- Name: phienkham uq_phien_hoso; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.phienkham
    ADD CONSTRAINT uq_phien_hoso UNIQUE (ma_phien_kham, ma_ho_so);


--
-- TOC entry 3912 (class 2606 OID 16953)
-- Name: phiennghiemphapkichthich uq_phien_nghiem_phap_phien_kham; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.phiennghiemphapkichthich
    ADD CONSTRAINT uq_phien_nghiem_phap_phien_kham UNIQUE (ma_phien_kham);


--
-- TOC entry 3858 (class 2606 OID 16669)
-- Name: phienkham uq_phienkham_lan_kham; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.phienkham
    ADD CONSTRAINT uq_phienkham_lan_kham UNIQUE (ma_ho_so, lan_kham_thu);


--
-- TOC entry 3860 (class 2606 OID 16667)
-- Name: phienkham uq_phienkham_ma_loai; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.phienkham
    ADD CONSTRAINT uq_phienkham_ma_loai UNIQUE (ma_phien_kham, loai_benh_an);


--
-- TOC entry 3797 (class 2606 OID 17495)
-- Name: phongkham uq_phong_kham_khoa_ten; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.phongkham
    ADD CONSTRAINT uq_phong_kham_khoa_ten UNIQUE (ma_khoa_phong, ten_phong_kham);


--
-- TOC entry 3811 (class 2606 OID 16487)
-- Name: quyenhan uq_quyen_han_ten; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.quyenhan
    ADD CONSTRAINT uq_quyen_han_ten UNIQUE (ten_quyen_han);


--
-- TOC entry 3821 (class 2606 OID 16525)
-- Name: sanglocbaodongdo uq_sanglocbaodongdo_phien; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.sanglocbaodongdo
    ADD CONSTRAINT uq_sanglocbaodongdo_phien UNIQUE (ma_phien_ung_dung);


--
-- TOC entry 3829 (class 2606 OID 16561)
-- Name: taikhoan uq_tai_khoan_nguoi; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.taikhoan
    ADD CONSTRAINT uq_tai_khoan_nguoi UNIQUE (ma_nguoi);


--
-- TOC entry 3864 (class 2606 OID 16696)
-- Name: tiensubanthan uq_tiensubanthan_hoso; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.tiensubanthan
    ADD CONSTRAINT uq_tiensubanthan_hoso UNIQUE (ma_ho_so);


--
-- TOC entry 3880 (class 2606 OID 16790)
-- Name: tinhtrangnhiemtrung uq_tinhtrangnhiemtrung_hoso; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.tinhtrangnhiemtrung
    ADD CONSTRAINT uq_tinhtrangnhiemtrung_hoso UNIQUE (ma_ho_so);


--
-- TOC entry 3807 (class 2606 OID 16472)
-- Name: vaitro uq_vai_tro_ten; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.vaitro
    ADD CONSTRAINT uq_vai_tro_ten UNIQUE (ten_vai_tro);


--
-- TOC entry 3965 (class 2606 OID 17376)
-- Name: vitritonthuong uq_vitri_dot; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.vitritonthuong
    ADD CONSTRAINT uq_vitri_dot UNIQUE (ma_vi_tri_ton_thuong, ma_dot_ton_thuong_da);


--
-- TOC entry 3966 (class 1259 OID 17298)
-- Name: idx_anhchup_dot; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_anhchup_dot ON public.anhchuptonthuong USING btree (ma_dot_ton_thuong_da);


--
-- TOC entry 3967 (class 1259 OID 17297)
-- Name: idx_anhchup_ma_tep; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_anhchup_ma_tep ON public.anhchuptonthuong USING btree (ma_tep_dinh_kem);


--
-- TOC entry 3968 (class 1259 OID 17299)
-- Name: idx_anhchup_vitri; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_anhchup_vitri ON public.anhchuptonthuong USING btree (ma_vi_tri_ton_thuong);


--
-- TOC entry 3913 (class 1259 OID 17302)
-- Name: idx_chi_tiet_kqnp_loai; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_chi_tiet_kqnp_loai ON public.chitietketquanghiemphap USING btree (loai_nghiem_phap);


--
-- TOC entry 3914 (class 1259 OID 17301)
-- Name: idx_chi_tiet_kqnp_phien; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_chi_tiet_kqnp_phien ON public.chitietketquanghiemphap USING btree (ma_phien_nghiem_phap);


--
-- TOC entry 3936 (class 1259 OID 17285)
-- Name: idx_chidanngungthuoc_ma_don_thuoc; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_chidanngungthuoc_ma_don_thuoc ON public.chidanngungthuoc USING btree (ma_don_thuoc);


--
-- TOC entry 3932 (class 1259 OID 17283)
-- Name: idx_chitietdonthuoc_ma_don_thuoc; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_chitietdonthuoc_ma_don_thuoc ON public.chitietdonthuoc USING btree (ma_don_thuoc);


--
-- TOC entry 3933 (class 1259 OID 17284)
-- Name: idx_chitietdonthuoc_ma_thuoc; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_chitietdonthuoc_ma_thuoc ON public.chitietdonthuoc USING btree (ma_thuoc);


--
-- TOC entry 3888 (class 1259 OID 17463)
-- Name: idx_chitiettonthuongsanphu_ma_dac_diem_san_phu; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_chitiettonthuongsanphu_ma_dac_diem_san_phu ON public.chitiettonthuongsanphu USING btree (ma_dac_diem_san_phu);


--
-- TOC entry 3927 (class 1259 OID 17286)
-- Name: idx_chukyuas7_benhnhan; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_chukyuas7_benhnhan ON public.chukytheodoiuas7 USING btree (ma_benh_nhan);


--
-- TOC entry 3945 (class 1259 OID 17290)
-- Name: idx_danhgia_phienkhamman; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_danhgia_phienkhamman ON public.danhgiamucdohoatdongbenh USING btree (ma_phien_kham_man);


--
-- TOC entry 3946 (class 1259 OID 17461)
-- Name: idx_danhgiamucdohoatdongbenh_ma_nguoi_danh_gia; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_danhgiamucdohoatdongbenh_ma_nguoi_danh_gia ON public.danhgiamucdohoatdongbenh USING btree (ma_nguoi_danh_gia);


--
-- TOC entry 3881 (class 1259 OID 17279)
-- Name: idx_dhst_bacsi; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_dhst_bacsi ON public.dauhieusinhton USING btree (ma_bac_si);


--
-- TOC entry 3882 (class 1259 OID 17278)
-- Name: idx_dhst_phien_thoi_diem; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_dhst_phien_thoi_diem ON public.dauhieusinhton USING btree (ma_phien_kham, thoi_diem);


--
-- TOC entry 3919 (class 1259 OID 17282)
-- Name: idx_donthuoc_ma_ho_so; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_donthuoc_ma_ho_so ON public.donthuoc USING btree (ma_ho_so);


--
-- TOC entry 3920 (class 1259 OID 17462)
-- Name: idx_donthuoc_ma_phien_kham; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_donthuoc_ma_phien_kham ON public.donthuoc USING btree (ma_phien_kham);


--
-- TOC entry 3957 (class 1259 OID 17294)
-- Name: idx_dottonthuong_benhnhan; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_dottonthuong_benhnhan ON public.dottonthuongda USING btree (ma_benh_nhan);


--
-- TOC entry 3958 (class 1259 OID 17295)
-- Name: idx_dottonthuong_hoso_man; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_dottonthuong_hoso_man ON public.dottonthuongda USING btree (ma_ho_so_man);


--
-- TOC entry 3835 (class 1259 OID 17274)
-- Name: idx_hosobenhan_benhnhan; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_hosobenhan_benhnhan ON public.hosobenhan USING btree (ma_benh_nhan);


--
-- TOC entry 3836 (class 1259 OID 17464)
-- Name: idx_hosobenhan_subtype_cap; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_hosobenhan_subtype_cap ON public.hosobenhan USING btree (ma_subtype_cap) WHERE (ma_subtype_cap IS NOT NULL);


--
-- TOC entry 3837 (class 1259 OID 17465)
-- Name: idx_hosobenhan_subtype_man; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_hosobenhan_subtype_man ON public.hosobenhan USING btree (ma_subtype_man) WHERE (ma_subtype_man IS NOT NULL);


--
-- TOC entry 3898 (class 1259 OID 17468)
-- Name: idx_ketquacanlamsang_subtype_cap; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_ketquacanlamsang_subtype_cap ON public.ketquacanlamsang USING btree (ma_subtype_cap) WHERE (ma_subtype_cap IS NOT NULL);


--
-- TOC entry 3899 (class 1259 OID 17469)
-- Name: idx_ketquacanlamsang_subtype_man; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_ketquacanlamsang_subtype_man ON public.ketquacanlamsang USING btree (ma_subtype_man) WHERE (ma_subtype_man IS NOT NULL);


--
-- TOC entry 3954 (class 1259 OID 17291)
-- Name: idx_ketquaproms_phienkhamman; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_ketquaproms_phienkhamman ON public.ketquaproms USING btree (ma_phien_kham_man);


--
-- TOC entry 3900 (class 1259 OID 17300)
-- Name: idx_kqcls_phien_kham; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_kqcls_phien_kham ON public.ketquacanlamsang USING btree (ma_phien_kham);


--
-- TOC entry 3822 (class 1259 OID 17269)
-- Name: idx_nhan_vien_chi_nhanh; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_nhan_vien_chi_nhanh ON public.nhanvien USING btree (ma_chi_nhanh);


--
-- TOC entry 3949 (class 1259 OID 17289)
-- Name: idx_nhatkyaas_hoso_man; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_nhatkyaas_hoso_man ON public.nhatkyaashangngay USING btree (ma_ho_so_man);


--
-- TOC entry 3939 (class 1259 OID 17287)
-- Name: idx_nhatkyuas_chuky; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_nhatkyuas_chuky ON public.nhatkyuashangngay USING btree (ma_chu_ky);


--
-- TOC entry 3940 (class 1259 OID 17288)
-- Name: idx_nhatkyuas_hoso_man; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_nhatkyuas_hoso_man ON public.nhatkyuashangngay USING btree (ma_ho_so_man);


--
-- TOC entry 3848 (class 1259 OID 17276)
-- Name: idx_phienkham_bacsi; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_phienkham_bacsi ON public.phienkham USING btree (ma_bac_si);


--
-- TOC entry 3849 (class 1259 OID 17275)
-- Name: idx_phienkham_hoso_ngay; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_phienkham_hoso_ngay ON public.phienkham USING btree (ma_ho_so, ngay_kham);


--
-- TOC entry 3850 (class 1259 OID 17277)
-- Name: idx_phienkham_phong; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_phienkham_phong ON public.phienkham USING btree (ma_phong_kham);


--
-- TOC entry 3851 (class 1259 OID 17466)
-- Name: idx_phienkham_subtype_cap; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_phienkham_subtype_cap ON public.phienkham USING btree (ma_subtype_cap) WHERE (ma_subtype_cap IS NOT NULL);


--
-- TOC entry 3852 (class 1259 OID 17467)
-- Name: idx_phienkham_subtype_man; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_phienkham_subtype_man ON public.phienkham USING btree (ma_subtype_man) WHERE (ma_subtype_man IS NOT NULL);


--
-- TOC entry 3889 (class 1259 OID 17281)
-- Name: idx_san_phu_phien; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_san_phu_phien ON public.chitiettonthuongsanphu USING btree (ma_phien_kham);


--
-- TOC entry 3816 (class 1259 OID 17457)
-- Name: idx_sanglocbaodongdo_benhnhan; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_sanglocbaodongdo_benhnhan ON public.sanglocbaodongdo USING btree (ma_benh_nhan) WHERE (ma_benh_nhan IS NOT NULL);


--
-- TOC entry 3817 (class 1259 OID 17458)
-- Name: idx_sanglocbaodongdo_nguyco_thoigian; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_sanglocbaodongdo_nguyco_thoigian ON public.sanglocbaodongdo USING btree (thoi_diem_hoan_tat DESC) WHERE co_nguy_co_phan_ve;


--
-- TOC entry 3825 (class 1259 OID 17271)
-- Name: idx_tai_khoan_vai_tro; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_tai_khoan_vai_tro ON public.taikhoan USING btree (ma_vai_tro);


--
-- TOC entry 3923 (class 1259 OID 17292)
-- Name: idx_tepdinhkem_ma_ho_so; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_tepdinhkem_ma_ho_so ON public.tepdinhkem USING btree (ma_ho_so);


--
-- TOC entry 3924 (class 1259 OID 17293)
-- Name: idx_tepdinhkem_tai_khoan; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_tepdinhkem_tai_khoan ON public.tepdinhkem USING btree (ma_tai_khoan);


--
-- TOC entry 3885 (class 1259 OID 17280)
-- Name: idx_ton_thuong_cap_phien; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_ton_thuong_cap_phien ON public.chitiettonthuongcaptinh USING btree (ma_phien_kham);


--
-- TOC entry 3961 (class 1259 OID 17296)
-- Name: idx_vitritonthuong_dot; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_vitritonthuong_dot ON public.vitritonthuong USING btree (ma_dot_ton_thuong_da);


--
-- TOC entry 3831 (class 1259 OID 17273)
-- Name: idx_vtqh_nguoi_gan; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_vtqh_nguoi_gan ON public.vaitroquyenhan USING btree (ma_nguoi_gan);


--
-- TOC entry 3832 (class 1259 OID 17272)
-- Name: idx_vtqh_quyen_han; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_vtqh_quyen_han ON public.vaitroquyenhan USING btree (ma_quyen_han);


--
-- TOC entry 3830 (class 1259 OID 17270)
-- Name: uq_tai_khoan_ten_dang_nhap; Type: INDEX; Schema: public; Owner: -
--

CREATE UNIQUE INDEX uq_tai_khoan_ten_dang_nhap ON public.taikhoan USING btree (lower((ten_dang_nhap)::text));


--
-- TOC entry 4064 (class 2620 OID 17315)
-- Name: anhchuptonthuong trg_anhchuptonthuong_cap_nhat; Type: TRIGGER; Schema: public; Owner: -
--

CREATE TRIGGER trg_anhchuptonthuong_cap_nhat BEFORE UPDATE ON public.anhchuptonthuong FOR EACH ROW EXECUTE FUNCTION public.fn_cap_nhat_thoi_gian('protect_tao');


--
-- TOC entry 4048 (class 2620 OID 17454)
-- Name: benhanmaydaycap trg_benhanmaydaycap_cap_nhat; Type: TRIGGER; Schema: public; Owner: -
--

CREATE TRIGGER trg_benhanmaydaycap_cap_nhat BEFORE UPDATE ON public.benhanmaydaycap FOR EACH ROW EXECUTE FUNCTION public.fn_cap_nhat_thoi_gian();


--
-- TOC entry 4058 (class 2620 OID 17316)
-- Name: chukytheodoiuas7 trg_chukyuas7_cap_nhat; Type: TRIGGER; Schema: public; Owner: -
--

CREATE TRIGGER trg_chukyuas7_cap_nhat BEFORE UPDATE ON public.chukytheodoiuas7 FOR EACH ROW EXECUTE FUNCTION public.fn_cap_nhat_thoi_gian('protect_tao');


--
-- TOC entry 4049 (class 2620 OID 17319)
-- Name: dauhieusinhton trg_dauhieusinhton_cap_nhat; Type: TRIGGER; Schema: public; Owner: -
--

CREATE TRIGGER trg_dauhieusinhton_cap_nhat BEFORE UPDATE ON public.dauhieusinhton FOR EACH ROW EXECUTE FUNCTION public.fn_cap_nhat_thoi_gian('protect_tao');


--
-- TOC entry 4056 (class 2620 OID 17311)
-- Name: donthuoc trg_donthuoc_cap_nhat; Type: TRIGGER; Schema: public; Owner: -
--

CREATE TRIGGER trg_donthuoc_cap_nhat BEFORE UPDATE ON public.donthuoc FOR EACH ROW EXECUTE FUNCTION public.fn_cap_nhat_thoi_gian('protect_tao');


--
-- TOC entry 4062 (class 2620 OID 17313)
-- Name: dottonthuongda trg_dottonthuongda_cap_nhat; Type: TRIGGER; Schema: public; Owner: -
--

CREATE TRIGGER trg_dottonthuongda_cap_nhat BEFORE UPDATE ON public.dottonthuongda FOR EACH ROW EXECUTE FUNCTION public.fn_cap_nhat_thoi_gian('protect_tao');


--
-- TOC entry 4061 (class 2620 OID 17460)
-- Name: ketquaproms trg_ketquaproms_cap_nhat; Type: TRIGGER; Schema: public; Owner: -
--

CREATE TRIGGER trg_ketquaproms_cap_nhat BEFORE UPDATE ON public.ketquaproms FOR EACH ROW EXECUTE FUNCTION public.fn_cap_nhat_thoi_gian();


--
-- TOC entry 4052 (class 2620 OID 17320)
-- Name: ketquacanlamsangcap trg_kqcls_cap_cap_nhat_cha; Type: TRIGGER; Schema: public; Owner: -
--

CREATE TRIGGER trg_kqcls_cap_cap_nhat_cha AFTER INSERT OR UPDATE ON public.ketquacanlamsangcap FOR EACH ROW EXECUTE FUNCTION public.fn_cap_nhat_cha_kqcls();


--
-- TOC entry 4051 (class 2620 OID 17317)
-- Name: ketquacanlamsang trg_kqcls_cap_nhat; Type: TRIGGER; Schema: public; Owner: -
--

CREATE TRIGGER trg_kqcls_cap_nhat BEFORE UPDATE ON public.ketquacanlamsang FOR EACH ROW EXECUTE FUNCTION public.fn_cap_nhat_thoi_gian();


--
-- TOC entry 4053 (class 2620 OID 17321)
-- Name: ketquacanlamsangman trg_kqcls_man_cap_nhat_cha; Type: TRIGGER; Schema: public; Owner: -
--

CREATE TRIGGER trg_kqcls_man_cap_nhat_cha AFTER INSERT OR UPDATE ON public.ketquacanlamsangman FOR EACH ROW EXECUTE FUNCTION public.fn_cap_nhat_cha_kqcls();


--
-- TOC entry 4050 (class 2620 OID 17310)
-- Name: loainghiemphap trg_loainghiemphap_cap_nhat; Type: TRIGGER; Schema: public; Owner: -
--

CREATE TRIGGER trg_loainghiemphap_cap_nhat BEFORE UPDATE ON public.loainghiemphap FOR EACH ROW EXECUTE FUNCTION public.fn_cap_nhat_thoi_gian('protect_tao');


--
-- TOC entry 4043 (class 2620 OID 17305)
-- Name: nguoi trg_nguoi_cap_nhat; Type: TRIGGER; Schema: public; Owner: -
--

CREATE TRIGGER trg_nguoi_cap_nhat BEFORE UPDATE ON public.nguoi FOR EACH ROW EXECUTE FUNCTION public.fn_cap_nhat_thoi_gian('protect_tao');


--
-- TOC entry 4060 (class 2620 OID 17459)
-- Name: nhatkyaashangngay trg_nhatkyaashangngay_cap_nhat; Type: TRIGGER; Schema: public; Owner: -
--

CREATE TRIGGER trg_nhatkyaashangngay_cap_nhat BEFORE UPDATE ON public.nhatkyaashangngay FOR EACH ROW EXECUTE FUNCTION public.fn_cap_nhat_thoi_gian();


--
-- TOC entry 4059 (class 2620 OID 17455)
-- Name: nhatkyuashangngay trg_nhatkyuashangngay_cap_nhat; Type: TRIGGER; Schema: public; Owner: -
--

CREATE TRIGGER trg_nhatkyuashangngay_cap_nhat BEFORE UPDATE ON public.nhatkyuashangngay FOR EACH ROW EXECUTE FUNCTION public.fn_cap_nhat_thoi_gian();


--
-- TOC entry 4054 (class 2620 OID 17318)
-- Name: phiennghiemphapkichthich trg_phiennp_cap_nhat; Type: TRIGGER; Schema: public; Owner: -
--

CREATE TRIGGER trg_phiennp_cap_nhat BEFORE UPDATE ON public.phiennghiemphapkichthich FOR EACH ROW EXECUTE FUNCTION public.fn_cap_nhat_thoi_gian();


--
-- TOC entry 4045 (class 2620 OID 17308)
-- Name: quyenhan trg_quyenhan_cap_nhat; Type: TRIGGER; Schema: public; Owner: -
--

CREATE TRIGGER trg_quyenhan_cap_nhat BEFORE UPDATE ON public.quyenhan FOR EACH ROW EXECUTE FUNCTION public.fn_cap_nhat_thoi_gian('protect_tao');


--
-- TOC entry 4046 (class 2620 OID 17456)
-- Name: sanglocbaodongdo trg_sanglocbaodongdo_cap_nhat; Type: TRIGGER; Schema: public; Owner: -
--

CREATE TRIGGER trg_sanglocbaodongdo_cap_nhat BEFORE UPDATE ON public.sanglocbaodongdo FOR EACH ROW EXECUTE FUNCTION public.fn_cap_nhat_thoi_gian();


--
-- TOC entry 4047 (class 2620 OID 17306)
-- Name: taikhoan trg_taikhoan_cap_nhat; Type: TRIGGER; Schema: public; Owner: -
--

CREATE TRIGGER trg_taikhoan_cap_nhat BEFORE UPDATE ON public.taikhoan FOR EACH ROW EXECUTE FUNCTION public.fn_cap_nhat_thoi_gian('protect_tao');


--
-- TOC entry 4057 (class 2620 OID 17312)
-- Name: tepdinhkem trg_tepdinhkem_cap_nhat; Type: TRIGGER; Schema: public; Owner: -
--

CREATE TRIGGER trg_tepdinhkem_cap_nhat BEFORE UPDATE ON public.tepdinhkem FOR EACH ROW EXECUTE FUNCTION public.fn_cap_nhat_thoi_gian('protect_tao');


--
-- TOC entry 4055 (class 2620 OID 17309)
-- Name: thuoc trg_thuoc_cap_nhat; Type: TRIGGER; Schema: public; Owner: -
--

CREATE TRIGGER trg_thuoc_cap_nhat BEFORE UPDATE ON public.thuoc FOR EACH ROW EXECUTE FUNCTION public.fn_cap_nhat_thoi_gian('protect_tao');


--
-- TOC entry 4044 (class 2620 OID 17307)
-- Name: vaitro trg_vaitro_cap_nhat; Type: TRIGGER; Schema: public; Owner: -
--

CREATE TRIGGER trg_vaitro_cap_nhat BEFORE UPDATE ON public.vaitro FOR EACH ROW EXECUTE FUNCTION public.fn_cap_nhat_thoi_gian('protect_tao');


--
-- TOC entry 4063 (class 2620 OID 17314)
-- Name: vitritonthuong trg_vitritonthuong_cap_nhat; Type: TRIGGER; Schema: public; Owner: -
--

CREATE TRIGGER trg_vitritonthuong_cap_nhat BEFORE UPDATE ON public.vitritonthuong FOR EACH ROW EXECUTE FUNCTION public.fn_cap_nhat_thoi_gian('protect_tao');


--
-- TOC entry 4038 (class 2606 OID 17378)
-- Name: anhchuptonthuong fk_anh_vitri_cung_dot; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.anhchuptonthuong
    ADD CONSTRAINT fk_anh_vitri_cung_dot FOREIGN KEY (ma_vi_tri_ton_thuong, ma_dot_ton_thuong_da) REFERENCES public.vitritonthuong(ma_vi_tri_ton_thuong, ma_dot_ton_thuong_da) ON DELETE RESTRICT;


--
-- TOC entry 4039 (class 2606 OID 17239)
-- Name: anhchuptonthuong fk_anhtonthuong_dottonthuongda; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.anhchuptonthuong
    ADD CONSTRAINT fk_anhtonthuong_dottonthuongda FOREIGN KEY (ma_dot_ton_thuong_da) REFERENCES public.dottonthuongda(ma_dot_ton_thuong_da) ON DELETE RESTRICT;


--
-- TOC entry 4040 (class 2606 OID 17234)
-- Name: anhchuptonthuong fk_anhtonthuong_tepdinhkem; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.anhchuptonthuong
    ADD CONSTRAINT fk_anhtonthuong_tepdinhkem FOREIGN KEY (ma_tep_dinh_kem) REFERENCES public.tepdinhkem(ma_tep_dinh_kem) ON DELETE RESTRICT;


--
-- TOC entry 4041 (class 2606 OID 17244)
-- Name: anhchuptonthuong fk_anhtonthuong_vitritonthuong; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.anhchuptonthuong
    ADD CONSTRAINT fk_anhtonthuong_vitritonthuong FOREIGN KEY (ma_vi_tri_ton_thuong) REFERENCES public.vitritonthuong(ma_vi_tri_ton_thuong) ON DELETE RESTRICT;


--
-- TOC entry 3976 (class 2606 OID 16501)
-- Name: benhnhan fk_benh_nhan_nguoi; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.benhnhan
    ADD CONSTRAINT fk_benh_nhan_nguoi FOREIGN KEY (ma_benh_nhan) REFERENCES public.nguoi(ma_nguoi) ON DELETE RESTRICT;


--
-- TOC entry 3988 (class 2606 OID 16631)
-- Name: benhanmaydaycap fk_benhanmaydaycap_hoso; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.benhanmaydaycap
    ADD CONSTRAINT fk_benhanmaydaycap_hoso FOREIGN KEY (ma_ho_so, loai_benh_an) REFERENCES public.hosobenhan(ma_ho_so, loai_benh_an) DEFERRABLE INITIALLY DEFERRED;


--
-- TOC entry 3989 (class 2606 OID 16647)
-- Name: benhanmaydayman fk_benhanmaydayman_hoso; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.benhanmaydayman
    ADD CONSTRAINT fk_benhanmaydayman_hoso FOREIGN KEY (ma_ho_so, loai_benh_an) REFERENCES public.hosobenhan(ma_ho_so, loai_benh_an) DEFERRABLE INITIALLY DEFERRED;


--
-- TOC entry 3999 (class 2606 OID 16767)
-- Name: benhsucacdotbenhtruoc fk_benhsucacdotbenhtruoc_benh_an_man; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.benhsucacdotbenhtruoc
    ADD CONSTRAINT fk_benhsucacdotbenhtruoc_benh_an_man FOREIGN KEY (ma_ho_so) REFERENCES public.benhanmaydayman(ma_ho_so) ON DELETE RESTRICT;


--
-- TOC entry 4012 (class 2606 OID 16983)
-- Name: chitietketquanghiemphap fk_chi_tiet_kqnp_loai; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.chitietketquanghiemphap
    ADD CONSTRAINT fk_chi_tiet_kqnp_loai FOREIGN KEY (loai_nghiem_phap) REFERENCES public.loainghiemphap(ma_nghiem_phap) ON DELETE RESTRICT;


--
-- TOC entry 4013 (class 2606 OID 16978)
-- Name: chitietketquanghiemphap fk_chi_tiet_kqnp_phien; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.chitietketquanghiemphap
    ADD CONSTRAINT fk_chi_tiet_kqnp_phien FOREIGN KEY (ma_phien_nghiem_phap) REFERENCES public.phiennghiemphapkichthich(ma_phien_nghiem_phap) ON DELETE RESTRICT;


--
-- TOC entry 4022 (class 2606 OID 17085)
-- Name: chidanngungthuoc fk_chidanngungthuoc_donthuoc; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.chidanngungthuoc
    ADD CONSTRAINT fk_chidanngungthuoc_donthuoc FOREIGN KEY (ma_don_thuoc) REFERENCES public.donthuoc(ma_don_thuoc) ON DELETE RESTRICT;


--
-- TOC entry 4020 (class 2606 OID 17065)
-- Name: chitietdonthuoc fk_chitietdonthuoc_donthuoc; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.chitietdonthuoc
    ADD CONSTRAINT fk_chitietdonthuoc_donthuoc FOREIGN KEY (ma_don_thuoc) REFERENCES public.donthuoc(ma_don_thuoc) ON DELETE RESTRICT;


--
-- TOC entry 4021 (class 2606 OID 17070)
-- Name: chitietdonthuoc fk_chitietdonthuoc_thuoc; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.chitietdonthuoc
    ADD CONSTRAINT fk_chitietdonthuoc_thuoc FOREIGN KEY (ma_thuoc) REFERENCES public.thuoc(ma_thuoc) ON DELETE RESTRICT;


--
-- TOC entry 4003 (class 2606 OID 16837)
-- Name: chitiettonthuongcaptinh fk_chitiettonthuongcaptinh_phien_cap; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.chitiettonthuongcaptinh
    ADD CONSTRAINT fk_chitiettonthuongcaptinh_phien_cap FOREIGN KEY (ma_phien_kham) REFERENCES public.phienkhamcap(ma_phien_kham) ON DELETE RESTRICT;


--
-- TOC entry 4004 (class 2606 OID 16853)
-- Name: chitiettonthuongsanphu fk_chitiettonthuongsanphu_phien_man; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.chitiettonthuongsanphu
    ADD CONSTRAINT fk_chitiettonthuongsanphu_phien_man FOREIGN KEY (ma_phien_kham) REFERENCES public.phienkhamman(ma_phien_kham) ON DELETE RESTRICT;


--
-- TOC entry 4019 (class 2606 OID 17051)
-- Name: chukytheodoiuas7 fk_chukyuas7_benhnhan; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.chukytheodoiuas7
    ADD CONSTRAINT fk_chukyuas7_benhnhan FOREIGN KEY (ma_benh_nhan) REFERENCES public.benhnhan(ma_benh_nhan) ON DELETE RESTRICT;


--
-- TOC entry 4028 (class 2606 OID 17332)
-- Name: danhgiamucdohoatdongbenh fk_danhgia_nguoi; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.danhgiamucdohoatdongbenh
    ADD CONSTRAINT fk_danhgia_nguoi FOREIGN KEY (ma_nguoi_danh_gia) REFERENCES public.nguoi(ma_nguoi) ON DELETE RESTRICT;


--
-- TOC entry 4029 (class 2606 OID 17138)
-- Name: danhgiamucdohoatdongbenh fk_danhgiahoatdong_phienkhamman; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.danhgiamucdohoatdongbenh
    ADD CONSTRAINT fk_danhgiahoatdong_phienkhamman FOREIGN KEY (ma_phien_kham_man) REFERENCES public.phienkhamman(ma_phien_kham) ON DELETE RESTRICT;


--
-- TOC entry 4001 (class 2606 OID 16818)
-- Name: dauhieusinhton fk_dauhieusinhton_bacsi; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.dauhieusinhton
    ADD CONSTRAINT fk_dauhieusinhton_bacsi FOREIGN KEY (ma_bac_si) REFERENCES public.nhanvien(ma_nhan_vien) ON DELETE RESTRICT;


--
-- TOC entry 4002 (class 2606 OID 16813)
-- Name: dauhieusinhton fk_dauhieusinhton_phienkham; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.dauhieusinhton
    ADD CONSTRAINT fk_dauhieusinhton_phienkham FOREIGN KEY (ma_phien_kham) REFERENCES public.phienkham(ma_phien_kham) ON DELETE RESTRICT;


--
-- TOC entry 4015 (class 2606 OID 17013)
-- Name: donthuoc fk_donthuoc_hosobenhan; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.donthuoc
    ADD CONSTRAINT fk_donthuoc_hosobenhan FOREIGN KEY (ma_ho_so) REFERENCES public.hosobenhan(ma_ho_so) ON DELETE RESTRICT;


--
-- TOC entry 4016 (class 2606 OID 17385)
-- Name: donthuoc fk_donthuoc_phien_hoso; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.donthuoc
    ADD CONSTRAINT fk_donthuoc_phien_hoso FOREIGN KEY (ma_phien_kham, ma_ho_so) REFERENCES public.phienkham(ma_phien_kham, ma_ho_so) ON DELETE RESTRICT;


--
-- TOC entry 4034 (class 2606 OID 17200)
-- Name: dottonthuongda fk_dottonthuongda_benhanman; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.dottonthuongda
    ADD CONSTRAINT fk_dottonthuongda_benhanman FOREIGN KEY (ma_ho_so_man) REFERENCES public.benhanmaydayman(ma_ho_so) ON DELETE RESTRICT;


--
-- TOC entry 4035 (class 2606 OID 17195)
-- Name: dottonthuongda fk_dottonthuongda_benhnhan; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.dottonthuongda
    ADD CONSTRAINT fk_dottonthuongda_benhnhan FOREIGN KEY (ma_benh_nhan) REFERENCES public.benhnhan(ma_benh_nhan) ON DELETE RESTRICT;


--
-- TOC entry 4036 (class 2606 OID 17349)
-- Name: dottonthuongda fk_dottonthuongda_cung_benhnhan; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.dottonthuongda
    ADD CONSTRAINT fk_dottonthuongda_cung_benhnhan FOREIGN KEY (ma_ho_so_man, ma_benh_nhan) REFERENCES public.hosobenhan(ma_ho_so, ma_benh_nhan) ON DELETE RESTRICT;


--
-- TOC entry 3996 (class 2606 OID 16716)
-- Name: hoancanhkhoiphatdiung fk_hoancanhkhoiphatdiung_hoso; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.hoancanhkhoiphatdiung
    ADD CONSTRAINT fk_hoancanhkhoiphatdiung_hoso FOREIGN KEY (ma_ho_so) REFERENCES public.hosobenhan(ma_ho_so) ON DELETE RESTRICT;


--
-- TOC entry 3985 (class 2606 OID 17249)
-- Name: hosobenhan fk_hoso_bat_buoc_cap; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.hosobenhan
    ADD CONSTRAINT fk_hoso_bat_buoc_cap FOREIGN KEY (ma_subtype_cap) REFERENCES public.benhanmaydaycap(ma_ho_so) DEFERRABLE INITIALLY DEFERRED;


--
-- TOC entry 3986 (class 2606 OID 17254)
-- Name: hosobenhan fk_hoso_bat_buoc_man; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.hosobenhan
    ADD CONSTRAINT fk_hoso_bat_buoc_man FOREIGN KEY (ma_subtype_man) REFERENCES public.benhanmaydayman(ma_ho_so) DEFERRABLE INITIALLY DEFERRED;


--
-- TOC entry 3987 (class 2606 OID 16612)
-- Name: hosobenhan fk_hosobenhan_benhnhan; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.hosobenhan
    ADD CONSTRAINT fk_hosobenhan_benhnhan FOREIGN KEY (ma_benh_nhan) REFERENCES public.benhnhan(ma_benh_nhan) ON DELETE RESTRICT;


--
-- TOC entry 4033 (class 2606 OID 17180)
-- Name: ketquaproms fk_ketquaproms_phienkhamman; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.ketquaproms
    ADD CONSTRAINT fk_ketquaproms_phienkhamman FOREIGN KEY (ma_phien_kham_man) REFERENCES public.phienkhamman(ma_phien_kham) ON DELETE RESTRICT;


--
-- TOC entry 4042 (class 2606 OID 17484)
-- Name: khoaphong fk_khoa_phong_chi_nhanh; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.khoaphong
    ADD CONSTRAINT fk_khoa_phong_chi_nhanh FOREIGN KEY (ma_chi_nhanh) REFERENCES public.chinhanh(ma_chi_nhanh) ON DELETE RESTRICT;


--
-- TOC entry 4006 (class 2606 OID 17405)
-- Name: ketquacanlamsang fk_kqcls_bat_buoc_cap; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.ketquacanlamsang
    ADD CONSTRAINT fk_kqcls_bat_buoc_cap FOREIGN KEY (ma_subtype_cap) REFERENCES public.ketquacanlamsangcap(ma_ket_qua_can_lam_sang) DEFERRABLE INITIALLY DEFERRED;


--
-- TOC entry 4007 (class 2606 OID 17419)
-- Name: ketquacanlamsang fk_kqcls_bat_buoc_man; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.ketquacanlamsang
    ADD CONSTRAINT fk_kqcls_bat_buoc_man FOREIGN KEY (ma_subtype_man) REFERENCES public.ketquacanlamsangman(ma_ket_qua_can_lam_sang) DEFERRABLE INITIALLY DEFERRED;


--
-- TOC entry 4009 (class 2606 OID 16908)
-- Name: ketquacanlamsangcap fk_kqcls_cap_cha; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.ketquacanlamsangcap
    ADD CONSTRAINT fk_kqcls_cap_cha FOREIGN KEY (ma_ket_qua_can_lam_sang, loai_ket_qua_can_lam_sang) REFERENCES public.ketquacanlamsang(ma_ket_qua_can_lam_sang, loai_ket_qua_can_lam_sang) ON DELETE CASCADE;


--
-- TOC entry 4010 (class 2606 OID 16936)
-- Name: ketquacanlamsangman fk_kqcls_man_cha; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.ketquacanlamsangman
    ADD CONSTRAINT fk_kqcls_man_cha FOREIGN KEY (ma_ket_qua_can_lam_sang, loai_ket_qua_can_lam_sang) REFERENCES public.ketquacanlamsang(ma_ket_qua_can_lam_sang, loai_ket_qua_can_lam_sang) ON DELETE CASCADE;


--
-- TOC entry 4008 (class 2606 OID 16888)
-- Name: ketquacanlamsang fk_kqcls_phien_kham; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.ketquacanlamsang
    ADD CONSTRAINT fk_kqcls_phien_kham FOREIGN KEY (ma_phien_kham, loai_ket_qua_can_lam_sang) REFERENCES public.phienkham(ma_phien_kham, loai_benh_an) ON DELETE RESTRICT;


--
-- TOC entry 4014 (class 2606 OID 17448)
-- Name: chitietketquanghiemphap fk_kqnp_phanloai; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.chitietketquanghiemphap
    ADD CONSTRAINT fk_kqnp_phanloai FOREIGN KEY (loai_nghiem_phap, la_can_nguyen_khac) REFERENCES public.loainghiemphap(ma_nghiem_phap, la_can_nguyen_khac) ON DELETE RESTRICT;


--
-- TOC entry 3978 (class 2606 OID 16541)
-- Name: nhanvien fk_nhan_vien_chi_nhanh; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.nhanvien
    ADD CONSTRAINT fk_nhan_vien_chi_nhanh FOREIGN KEY (ma_chi_nhanh) REFERENCES public.chinhanh(ma_chi_nhanh) ON DELETE RESTRICT;


--
-- TOC entry 3979 (class 2606 OID 16536)
-- Name: nhanvien fk_nhan_vien_nguoi; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.nhanvien
    ADD CONSTRAINT fk_nhan_vien_nguoi FOREIGN KEY (ma_nhan_vien) REFERENCES public.nguoi(ma_nguoi) ON DELETE RESTRICT;


--
-- TOC entry 4030 (class 2606 OID 17163)
-- Name: nhatkyaashangngay fk_nhatkyaas_benhanman; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.nhatkyaashangngay
    ADD CONSTRAINT fk_nhatkyaas_benhanman FOREIGN KEY (ma_ho_so_man) REFERENCES public.benhanmaydayman(ma_ho_so) ON DELETE RESTRICT;


--
-- TOC entry 4031 (class 2606 OID 17158)
-- Name: nhatkyaashangngay fk_nhatkyaas_benhnhan; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.nhatkyaashangngay
    ADD CONSTRAINT fk_nhatkyaas_benhnhan FOREIGN KEY (ma_benh_nhan) REFERENCES public.benhnhan(ma_benh_nhan) ON DELETE RESTRICT;


--
-- TOC entry 4032 (class 2606 OID 17344)
-- Name: nhatkyaashangngay fk_nhatkyaashangngay_cung_benhnhan; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.nhatkyaashangngay
    ADD CONSTRAINT fk_nhatkyaashangngay_cung_benhnhan FOREIGN KEY (ma_ho_so_man, ma_benh_nhan) REFERENCES public.hosobenhan(ma_ho_so, ma_benh_nhan) ON DELETE RESTRICT;


--
-- TOC entry 4023 (class 2606 OID 17109)
-- Name: nhatkyuashangngay fk_nhatkyuas_benhanman; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.nhatkyuashangngay
    ADD CONSTRAINT fk_nhatkyuas_benhanman FOREIGN KEY (ma_ho_so_man) REFERENCES public.benhanmaydayman(ma_ho_so) ON DELETE RESTRICT;


--
-- TOC entry 4024 (class 2606 OID 17114)
-- Name: nhatkyuashangngay fk_nhatkyuas_benhnhan; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.nhatkyuashangngay
    ADD CONSTRAINT fk_nhatkyuas_benhnhan FOREIGN KEY (ma_benh_nhan) REFERENCES public.benhnhan(ma_benh_nhan) ON DELETE RESTRICT;


--
-- TOC entry 4025 (class 2606 OID 17104)
-- Name: nhatkyuashangngay fk_nhatkyuas_chuky; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.nhatkyuashangngay
    ADD CONSTRAINT fk_nhatkyuas_chuky FOREIGN KEY (ma_chu_ky) REFERENCES public.chukytheodoiuas7(ma_chu_ky) ON DELETE RESTRICT;


--
-- TOC entry 4026 (class 2606 OID 17339)
-- Name: nhatkyuashangngay fk_nhatkyuashangngay_cung_benhnhan; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.nhatkyuashangngay
    ADD CONSTRAINT fk_nhatkyuashangngay_cung_benhnhan FOREIGN KEY (ma_ho_so_man, ma_benh_nhan) REFERENCES public.hosobenhan(ma_ho_so, ma_benh_nhan) ON DELETE RESTRICT;


--
-- TOC entry 3990 (class 2606 OID 17259)
-- Name: phienkham fk_phien_bat_buoc_cap; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.phienkham
    ADD CONSTRAINT fk_phien_bat_buoc_cap FOREIGN KEY (ma_subtype_cap) REFERENCES public.phienkhamcap(ma_phien_kham) DEFERRABLE INITIALLY DEFERRED;


--
-- TOC entry 3991 (class 2606 OID 17264)
-- Name: phienkham fk_phien_bat_buoc_man; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.phienkham
    ADD CONSTRAINT fk_phien_bat_buoc_man FOREIGN KEY (ma_subtype_man) REFERENCES public.phienkhamman(ma_phien_kham) DEFERRABLE INITIALLY DEFERRED;


--
-- TOC entry 4011 (class 2606 OID 16954)
-- Name: phiennghiemphapkichthich fk_phien_np_phien_kham_man; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.phiennghiemphapkichthich
    ADD CONSTRAINT fk_phien_np_phien_kham_man FOREIGN KEY (ma_phien_kham) REFERENCES public.phienkhamman(ma_phien_kham) ON DELETE RESTRICT;


--
-- TOC entry 3992 (class 2606 OID 16675)
-- Name: phienkham fk_phienkham_bacsi; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.phienkham
    ADD CONSTRAINT fk_phienkham_bacsi FOREIGN KEY (ma_bac_si) REFERENCES public.nhanvien(ma_nhan_vien) ON DELETE RESTRICT;


--
-- TOC entry 3993 (class 2606 OID 16670)
-- Name: phienkham fk_phienkham_hoso; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.phienkham
    ADD CONSTRAINT fk_phienkham_hoso FOREIGN KEY (ma_ho_so, loai_benh_an) REFERENCES public.hosobenhan(ma_ho_so, loai_benh_an);


--
-- TOC entry 3994 (class 2606 OID 17322)
-- Name: phienkham fk_phienkham_phong; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.phienkham
    ADD CONSTRAINT fk_phienkham_phong FOREIGN KEY (ma_phong_kham) REFERENCES public.phongkham(ma_phong_kham) ON DELETE RESTRICT;


--
-- TOC entry 3997 (class 2606 OID 16730)
-- Name: phienkhamcap fk_phienkhamcap_phienkham; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.phienkhamcap
    ADD CONSTRAINT fk_phienkhamcap_phienkham FOREIGN KEY (ma_phien_kham, loai_benh_an) REFERENCES public.phienkham(ma_phien_kham, loai_benh_an) DEFERRABLE INITIALLY DEFERRED;


--
-- TOC entry 3998 (class 2606 OID 16748)
-- Name: phienkhamman fk_phienkhamman_phienkham; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.phienkhamman
    ADD CONSTRAINT fk_phienkhamman_phienkham FOREIGN KEY (ma_phien_kham, loai_benh_an) REFERENCES public.phienkham(ma_phien_kham, loai_benh_an) DEFERRABLE INITIALLY DEFERRED;


--
-- TOC entry 3975 (class 2606 OID 17489)
-- Name: phongkham fk_phong_kham_khoa_phong; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.phongkham
    ADD CONSTRAINT fk_phong_kham_khoa_phong FOREIGN KEY (ma_khoa_phong) REFERENCES public.khoaphong(ma_khoa_phong) ON DELETE RESTRICT;


--
-- TOC entry 3977 (class 2606 OID 16526)
-- Name: sanglocbaodongdo fk_sanglocbaodongdo_benhnhan; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.sanglocbaodongdo
    ADD CONSTRAINT fk_sanglocbaodongdo_benhnhan FOREIGN KEY (ma_benh_nhan) REFERENCES public.benhnhan(ma_benh_nhan) ON DELETE RESTRICT;


--
-- TOC entry 4005 (class 2606 OID 17327)
-- Name: chitiettonthuongsanphu fk_sanphu_dacdiem; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.chitiettonthuongsanphu
    ADD CONSTRAINT fk_sanphu_dacdiem FOREIGN KEY (ma_dac_diem_san_phu) REFERENCES public.dacdiemsanphu(ma_dac_diem_san_phu) ON DELETE RESTRICT;


--
-- TOC entry 3980 (class 2606 OID 16562)
-- Name: taikhoan fk_tai_khoan_nguoi; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.taikhoan
    ADD CONSTRAINT fk_tai_khoan_nguoi FOREIGN KEY (ma_nguoi) REFERENCES public.nguoi(ma_nguoi) ON DELETE RESTRICT;


--
-- TOC entry 3981 (class 2606 OID 16567)
-- Name: taikhoan fk_tai_khoan_vai_tro; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.taikhoan
    ADD CONSTRAINT fk_tai_khoan_vai_tro FOREIGN KEY (ma_vai_tro) REFERENCES public.vaitro(ma_vai_tro) ON DELETE RESTRICT;


--
-- TOC entry 4017 (class 2606 OID 17031)
-- Name: tepdinhkem fk_tepdinhkem_hosobenhan; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.tepdinhkem
    ADD CONSTRAINT fk_tepdinhkem_hosobenhan FOREIGN KEY (ma_ho_so) REFERENCES public.hosobenhan(ma_ho_so) ON DELETE RESTRICT;


--
-- TOC entry 4018 (class 2606 OID 17036)
-- Name: tepdinhkem fk_tepdinhkem_taikhoan; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.tepdinhkem
    ADD CONSTRAINT fk_tepdinhkem_taikhoan FOREIGN KEY (ma_tai_khoan) REFERENCES public.taikhoan(ma_tai_khoan) ON DELETE SET NULL;


--
-- TOC entry 3995 (class 2606 OID 16697)
-- Name: tiensubanthan fk_tiensubanthan_hoso; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.tiensubanthan
    ADD CONSTRAINT fk_tiensubanthan_hoso FOREIGN KEY (ma_ho_so) REFERENCES public.hosobenhan(ma_ho_so) ON DELETE RESTRICT;


--
-- TOC entry 4000 (class 2606 OID 16791)
-- Name: tinhtrangnhiemtrung fk_tinhtrangnhiemtrung_benh_an_cap; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.tinhtrangnhiemtrung
    ADD CONSTRAINT fk_tinhtrangnhiemtrung_benh_an_cap FOREIGN KEY (ma_ho_so) REFERENCES public.benhanmaydaycap(ma_ho_so) ON DELETE RESTRICT;


--
-- TOC entry 4027 (class 2606 OID 17365)
-- Name: nhatkyuashangngay fk_uas_chuky_benhnhan_ngay; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.nhatkyuashangngay
    ADD CONSTRAINT fk_uas_chuky_benhnhan_ngay FOREIGN KEY (ma_chu_ky, ma_benh_nhan, ngay_bat_dau_chu_ky) REFERENCES public.chukytheodoiuas7(ma_chu_ky, ma_benh_nhan, ngay_bat_dau) ON DELETE RESTRICT;


--
-- TOC entry 4037 (class 2606 OID 17215)
-- Name: vitritonthuong fk_vitritonthuong_dottonthuongda; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.vitritonthuong
    ADD CONSTRAINT fk_vitritonthuong_dottonthuongda FOREIGN KEY (ma_dot_ton_thuong_da) REFERENCES public.dottonthuongda(ma_dot_ton_thuong_da) ON DELETE RESTRICT;


--
-- TOC entry 3982 (class 2606 OID 16588)
-- Name: vaitroquyenhan fk_vtqh_nguoi_gan; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.vaitroquyenhan
    ADD CONSTRAINT fk_vtqh_nguoi_gan FOREIGN KEY (ma_nguoi_gan) REFERENCES public.nguoi(ma_nguoi) ON DELETE RESTRICT;


--
-- TOC entry 3983 (class 2606 OID 16583)
-- Name: vaitroquyenhan fk_vtqh_quyen_han; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.vaitroquyenhan
    ADD CONSTRAINT fk_vtqh_quyen_han FOREIGN KEY (ma_quyen_han) REFERENCES public.quyenhan(ma_quyen_han) ON DELETE CASCADE;


--
-- TOC entry 3984 (class 2606 OID 16578)
-- Name: vaitroquyenhan fk_vtqh_vai_tro; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.vaitroquyenhan
    ADD CONSTRAINT fk_vtqh_vai_tro FOREIGN KEY (ma_vai_tro) REFERENCES public.vaitro(ma_vai_tro) ON DELETE CASCADE;


-- Completed on 2026-10-21 21:22:31 +07

--
-- PostgreSQL database dump complete
--



