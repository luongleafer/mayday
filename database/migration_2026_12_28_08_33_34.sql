BEGIN;

ALTER TABLE public.tepdinhkem
    ALTER COLUMN ma_ho_so DROP NOT NULL,
    ADD COLUMN ma_cau_hoi BIGINT,
    ADD CONSTRAINT fk_tepdinhkem_cauhoi FOREIGN KEY (ma_cau_hoi)
        REFERENCES public.cauhoi (ma_cau_hoi) ON DELETE SET NULL;

CREATE TABLE public.answer_images (
    id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    ma_cau_tra_loi BIGINT NOT NULL,
    ma_tep_dinh_kem BIGINT NOT NULL,
    option_value VARCHAR(100),
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_answer_images_cautraloi FOREIGN KEY (ma_cau_tra_loi)
        REFERENCES public.cautraloi (ma_cau_tra_loi) ON DELETE CASCADE,
    CONSTRAINT fk_answer_images_tepdinhkem FOREIGN KEY (ma_tep_dinh_kem)
        REFERENCES public.tepdinhkem (ma_tep_dinh_kem) ON DELETE CASCADE,
    CONSTRAINT uq_answer_images_answer_attachment UNIQUE (ma_cau_tra_loi, ma_tep_dinh_kem)
);

COMMIT;
