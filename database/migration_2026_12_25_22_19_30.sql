alter table phanmau
    add column if not exists bat_buoc bool default true;

alter table phanmau
    add column if not exists nguoi_tra_loi varchar(30) not null default 'BAC_SI';

alter table phanmau
    add constraint ck_phan_mau_nguoi_tra_loi
        check ( btrim(nguoi_tra_loi) = any (array [
            'BAC_SI'::text,
            'BENH_NHAN'::text,
            'BAC_SI_HOAC_BENH_NHAN'::text
            ]
            )
            )