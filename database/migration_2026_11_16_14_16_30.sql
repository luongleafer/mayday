alter table chinhanh add column thoi_diem_tao timestamptz;
alter table chinhanh add column thoi_diem_cap_nhat timestamptz;

alter table khoaphong add column thoi_diem_tao timestamptz;
alter table khoaphong add column thoi_diem_cap_nhat timestamptz;

alter table phongkham add column thoi_diem_tao timestamptz;
alter table phongkham add column thoi_diem_cap_nhat timestamptz;

alter table phongkham add column mo_ta text;

alter table nhanvien add column ma_khoa_phong bigint references khoaphong(ma_khoa_phong);
alter table nhanvien add column ma_phong_kham bigint references phongkham(ma_phong_kham);