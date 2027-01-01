# BÁO CÁO TỔNG HỢP LỊCH SỬ THAY ĐỔI CƠ SỞ DỮ LIỆU (DATABASE CHANGELOG)
**Dự án:** Hệ thống Quản lý Khám bệnh & Theo dõi Mề đay (DrMayDay)  
**Tài liệu dành cho:** Nhóm Backend & Nhóm Phụ trách DB Server (Dùng cho Báo cáo & Bảo vệ)  
**Bản gốc CSDL ban đầu (Baseline):** `mayday/mayday slides/mayday_160_191_46_107-2026_10_26_13_46_29-dump.sql` (Gồm 44 bảng)

---

## TỔNG QUAN CÁC BẢN CẬP NHẬT TRÊN LOCAL DATABASE

| Phiên bản | Tệp Migration tương ứng | Mục đích & Nghiệp vụ liên quan | Trạng thái Local DB |
| :--- | :--- | :--- | :--- |
| **V1.0** | `mayday_...-dump.sql` | CSDL ban đầu gồm 44 bảng (Core Entities, Subtypes Cấp/Mạn, Bệnh nhân, Nhân viên,...) | Đã khởi tạo |
| **V1.1** | `V1.1__update_topology_and_staff.sql` | Chuẩn hóa Phân hệ Cơ sở vật chất (`chinhanh`, `khoaphong`, `phongkham`) và Nhân sự (`nhanvien`) theo `SLIDE 4` | **Đã áp dụng** |
| **V1.2** | `V1.2__create_prescriptions_and_labs.sql` | Bổ sung Phân hệ Quản lý Đơn thuốc & Xét nghiệm Cận lâm sàng theo mô hình 2 tầng (Header - Items) theo `SLIDE 7` | **Đã áp dụng** |

---

## CHI TIẾT CÁC THAY ĐỔI SO VỚI BẢN DUMP GỐC

### PHẦN 1: MIGRATION V1.1 – CƠ SỞ VẬT CHẤT & NHÂN SỰ (SLIDE 4)

#### 1. Bảng `public.chinhanh`
* **Vấn đề bản dump cũ:** Thiếu trường thời gian tạo/cập nhật; chưa có ràng buộc chống trùng lặp tên, địa chỉ, số điện thoại chi nhánh.
* **Thay đổi đã áp dụng:**
  * Bổ sung cột: `thoi_diem_tao timestamp with time zone DEFAULT CURRENT_TIMESTAMP NOT NULL`
  * Bổ sung cột: `thoi_diem_cap_nhat timestamp with time zone DEFAULT CURRENT_TIMESTAMP NOT NULL`
  * Bổ sung ràng buộc:
    * `ck_chi_nhanh_thoi_gian CHECK (thoi_diem_cap_nhat >= thoi_diem_tao)`
    * `uq_chi_nhanh_ten UNIQUE (ten_chi_nhanh)`: Chặn tạo trùng tên chi nhánh (Slide 4).
    * `uq_chi_nhanh_dia_chi UNIQUE (dia_chi)`: Chặn 2 chi nhánh khác tên nhưng cùng địa chỉ thực tế.
    * `uq_chi_nhanh_sdt UNIQUE (so_dien_thoai)`: Chặn trùng số điện thoại liên hệ.

#### 2. Bảng `public.khoaphong`
* **Thay đổi đã áp dụng:**
  * Đặt giá trị mặc định cho cột `loai_khoa`: `DEFAULT 'CHUYEN_KHOA'`
  * Bổ sung cột `thoi_diem_tao`, `thoi_diem_cap_nhat` kèm ràng buộc `ck_khoa_phong_thoi_gian`.

#### 3. Bảng `public.phongkham`
* **Vấn đề bản dump cũ:** Cột `ma_khoa_phong` ban đầu là `NOT NULL` và có khóa ngoại `RESTRICT`, dẫn đến việc không thể xử lý yêu cầu nghiệp vụ Slide 4 (Trang 19: Khi xóa Khoa/Phòng, các Phòng khám trực thuộc không bị xóa mà tự động cập nhật về trạng thái chưa gán khoa `department_id = NULL`).
* **Thay đổi đã áp dụng:**
  * Cho phép `ma_khoa_phong` nhận giá trị `NULL` (`ALTER COLUMN ma_khoa_phong DROP NOT NULL`).
  * Sửa khóa ngoại `fk_phong_kham_khoa_phong`: Chuyển sang `ON DELETE SET NULL`.
  * Bổ sung cột `mo_ta text` (Description của phòng khám theo đặc tả API).
  * Bổ sung cột `thoi_diem_tao`, `thoi_diem_cap_nhat` kèm ràng buộc kiểm tra thời gian.

#### 4. Bảng `public.nhanvien`
* **Vấn đề bản dump cũ:** Nhân viên chỉ gắn với `ma_chi_nhanh`, chưa có thông tin khoa phòng và phòng khám đang trực tiếp công tác. Không thể kiểm tra chặn xóa phòng khám khi đang có nhân viên trực (Slide 4 Trang 27).
* **Thay đổi đã áp dụng:**
  * Bổ sung cột `ma_khoa_phong bigint` (`REFERENCES khoaphong(ma_khoa_phong) ON DELETE SET NULL`).
  * Bổ sung cột `ma_phong_kham bigint` (`REFERENCES phongkham(ma_phong_kham) ON DELETE RESTRICT`).
  * Tạo 2 Index B-Tree: `idx_nhan_vien_khoa_phong` và `idx_nhan_vien_phong_kham`.

---

### PHẦN 2: MIGRATION V1.2 – ĐƠN THUỐC & CẬN LÂM SÀNG (SLIDE 7)

* **Lý do kỹ thuật & Nghiệp vụ:**
  * Schema chung (`ngminhan/mayday-database`) đã có sẵn `thuoc`, `donthuoc`, `chitietdonthuoc`. Migration V1.2 **không tạo lại** các bảng này, chỉ bổ sung cột còn thiếu và tạo các bảng xét nghiệm mới.
  * Bổ sung 3 bảng cho luồng Phiếu yêu cầu xét nghiệm theo mô hình Header - Items - Kết quả: `phieuyeucauxetnghiem`, `chitietphieuxetnghiem`, `ketquaxetnghiem`.
  * Tuân thủ quy ước tên bảng/cột tiếng Việt không dấu (snake_case): `donthuoc`, `chitietdonthuoc`, `phieuyeucauxetnghiem`, `chitietphieuxetnghiem`, `ketquaxetnghiem`.

#### 1. Bảng `public.donthuoc` (Header Đơn thuốc)

Bảng đã tồn tại trong schema chung. V1.2 chỉ bổ sung bác sĩ kê đơn:

```sql
ALTER TABLE public.donthuoc
    ADD COLUMN IF NOT EXISTS ma_bac_si BIGINT;

ALTER TABLE public.donthuoc
    ADD CONSTRAINT fk_donthuoc_bacsi
    FOREIGN KEY (ma_bac_si) REFERENCES public.nhanvien (ma_nhan_vien)
    ON DELETE RESTRICT;
```

* `ma_bac_si` tham chiếu `nhanvien(ma_nhan_vien)` (không tham chiếu `nguoi`) để đảm bảo đúng vai trò bác sĩ.
* Nếu bảng còn cột `ma_phien_kham`, migration backfill `ma_bac_si` từ `phienkham` trước khi đặt `NOT NULL`.
* Các cột nghiệp vụ sẵn có như `ngay_ke_don`, `trang_thai_don`, `ghi_chu_dieu_tri`, `ngung_thuoc_lan_sau`, `thuoc_can_ngung_truoc_tai_kham` được giữ nguyên.

#### 2. Bảng `public.chitietdonthuoc` (Chi tiết các dòng thuốc)

Bảng đã tồn tại trong schema chung; **không thêm cột mới**. Các cột được dùng:

```sql
-- Các cột sẵn có:
-- ma_chi_tiet_don_thuoc BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY
-- ma_don_thuoc          BIGINT NOT NULL REFERENCES public.donthuoc(ma_don_thuoc)
-- ma_thuoc              VARCHAR(50) REFERENCES public.thuoc(ma_thuoc)
-- ten_thuoc_bo_sung     VARCHAR(255)
-- lieu_dung             VARCHAR(100) NOT NULL
-- thoi_gian_dung        VARCHAR(100) NOT NULL
-- ma_ke_hoach_dieu_tri  VARCHAR(50)
-- thoi_diem_tao         TIMESTAMPTZ NOT NULL
```

* `medicine_name` trong request được tra trong bảng `thuoc` để gán `ma_thuoc`; không tìm thấy thì trả lỗi `1004`.
* Không thêm `tan_suat` / `huong_dan_su_dung`: tần suất được gộp vào `lieu_dung`, chỉ dẫn được ghi vào `donthuoc.ghi_chu_dieu_tri` theo thống nhất với nhóm DB.

#### 3. Bảng `public.phieuyeucauxetnghiem` (Header Phiếu yêu cầu xét nghiệm)

```sql
CREATE TABLE IF NOT EXISTS public.phieuyeucauxetnghiem (
    ma_phieu_xet_nghiem  BIGINT GENERATED ALWAYS AS IDENTITY,
    ma_ho_so             BIGINT NOT NULL REFERENCES public.hosobenhan(ma_ho_so) ON DELETE RESTRICT,
    ma_bac_si            BIGINT NOT NULL REFERENCES public.nhanvien(ma_nhan_vien) ON DELETE RESTRICT,
    trang_thai           VARCHAR(50) NOT NULL DEFAULT 'PENDING',
    ghi_chu              TEXT,
    thoi_diem_tao        TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    thoi_diem_cap_nhat   TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT pk_phieuyeucauxetnghiem PRIMARY KEY (ma_phieu_xet_nghiem),
    CONSTRAINT ck_phieuyeucauxn_trangthai CHECK (
        trang_thai IN ('PENDING', 'DANG_XU_LY', 'HOAN_THANH', 'HUY')
    )
);
CREATE INDEX IF NOT EXISTS idx_phieuyeucauxn_ma_ho_so
    ON public.phieuyeucauxetnghiem(ma_ho_so);
CREATE INDEX IF NOT EXISTS idx_phieuyeucauxn_ma_bac_si
    ON public.phieuyeucauxetnghiem(ma_bac_si);
```

#### 4. Bảng `public.chitietphieuxetnghiem` (Danh sách các mục xét nghiệm trong phiếu)

```sql
CREATE TABLE IF NOT EXISTS public.chitietphieuxetnghiem (
    ma_chi_tiet_xn       BIGINT GENERATED ALWAYS AS IDENTITY,
    ma_phieu_xet_nghiem  BIGINT NOT NULL REFERENCES public.phieuyeucauxetnghiem(ma_phieu_xet_nghiem) ON DELETE CASCADE,
    ten_xet_nghiem       VARCHAR(255) NOT NULL,
    mo_ta_yeu_cau        TEXT,
    thoi_diem_tao        TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT pk_chitietphieuxetnghiem PRIMARY KEY (ma_chi_tiet_xn),
    CONSTRAINT ck_chitietphieuxn_ten CHECK (btrim(ten_xet_nghiem) <> '')
);
CREATE INDEX IF NOT EXISTS idx_chitietphieuxn_ma_phieu
    ON public.chitietphieuxetnghiem(ma_phieu_xet_nghiem);
```

#### 5. Bảng `public.ketquaxetnghiem` (Kết quả xét nghiệm trả về)

```sql
CREATE TABLE IF NOT EXISTS public.ketquaxetnghiem (
    ma_ket_qua_xn        BIGINT GENERATED ALWAYS AS IDENTITY,
    ma_chi_tiet_xn       BIGINT NOT NULL REFERENCES public.chitietphieuxetnghiem(ma_chi_tiet_xn) ON DELETE CASCADE,
    gia_tri_ket_qua      TEXT,
    bac_si_ket_luan      BIGINT REFERENCES public.nhanvien(ma_nhan_vien) ON DELETE SET NULL,
    ghi_chu_ket_qua      TEXT,
    thoi_diem_tao        TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    thoi_diem_cap_nhat   TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT pk_ketquaxetnghiem PRIMARY KEY (ma_ket_qua_xn),
    CONSTRAINT uq_ketquaxn_chi_tiet UNIQUE (ma_chi_tiet_xn)
);
CREATE INDEX IF NOT EXISTS idx_ketquaxn_ma_chi_tiet
    ON public.ketquaxetnghiem(ma_chi_tiet_xn);
```

---

## 3. ĐIỂM CẦN BẢO VỆ VỚI HỘI ĐỒNG / NHÓM DATABASE

1. **Ràng buộc toàn vẹn dữ liệu (Referential Integrity & Constraints):**
   - `donthuoc.ma_bac_si` tham chiếu `nhanvien(ma_nhan_vien)`, đảm bảo chỉ nhân viên mới được ghi nhận là bác sĩ kê đơn.
   - `chitietdonthuoc.ma_thuoc` tham chiếu `thuoc(ma_thuoc)`; tên thuốc tự do chỉ dùng `ten_thuoc_bo_sung` khi có nhu cầu.
   - `ON DELETE CASCADE` cho cấu trúc cha-con: xóa phiếu xét nghiệm sẽ dọn chi tiết và kết quả; `ON DELETE RESTRICT` cho hồ sơ bệnh án.
   - `CHECK CONSTRAINT` kiểm soát trạng thái phiếu xét nghiệm (`PENDING`, `DANG_XU_LY`, `HOAN_THANH`, `HUY`) và chặn tên xét nghiệm rỗng.

2. **Tối ưu hóa hiệu năng truy vấn (Indexing):**
   - Đã tạo chỉ mục B-Tree trên các khóa ngoại thường dùng để JOIN/lọc: `donthuoc.ma_ho_so`, `donthuoc.ma_bac_si`, `phieuyeucauxetnghiem.ma_ho_so`, `phieuyeucauxetnghiem.ma_bac_si`, `chitietphieuxetnghiem.ma_phieu_xet_nghiem`, `ketquaxetnghiem.ma_chi_tiet_xn`.
   - API `lab02` JOIN 3 bảng `phieuyeucauxetnghiem` + `chitietphieuxetnghiem` + `ketquaxetnghiem`, đúng mô hình 3 bảng theo Slide 7.

3. **Tính độc lập & Khả năng mở rộng (Scalability):**
   - Không làm xáo trộn các bảng lịch sử lâm sàng cũ; chỉ bổ sung cột/bảng phục vụ Slide 7.
   - Script migration idempotent (`IF NOT EXISTS`), có thể chạy lại an toàn.

---

## PHẦN 3: MIGRATION SLIDE 8 – ẢNH ĐÍNH KÈM VÀ ẢNH CÂU TRẢ LỜI

Migration thủ công mới: `database/migration_2026_12_28_08_33_34.sql`.
Chạy trên schema hiện tại của `origin/main`, sau khi đã có
`tepdinhkem`, `cautraloi` và `phieutraloi`; không chạy lại như một schema
được Hibernate quản lý. Backend tiếp tục dùng `ddl-auto=validate`.

* `tepdinhkem.ma_ho_so` được phép NULL để lưu ảnh không gắn hồ sơ; `ma_cau_hoi`
  là ngữ cảnh tùy chọn khi tải ảnh lên, có FK tới `cauhoi.ma_cau_hoi` với
  `ON DELETE SET NULL` để xóa câu hỏi không xóa tệp đính kèm.
* `tepdinhkem.duong_dan_luu_tru` giữ khóa object riêng tư của GCS, không lưu
  signed URL. Tài khoản tải lên được lưu ở `ma_tai_khoan`; metadata được giữ
  trong các cột tệp hiện có.
* `answer_images` liên kết `ma_cau_tra_loi` tới `cautraloi.ma_cau_tra_loi`
  và `ma_tep_dinh_kem` tới `tepdinhkem.ma_tep_dinh_kem`. Hai FK cascade khi
  xóa bản ghi cha; unique trên cặp ID ngăn tạo liên kết trùng. Cột
  `option_value VARCHAR(100) NULL` lưu giá trị tùy chọn của ảnh câu trả lời.
* Không đổi FK `anhchuptonthuong.ma_tep_dinh_kem` hiện có
  (`ON DELETE RESTRICT`). API phải từ chối xóa tệp đang được ảnh tổn thương
  sử dụng; xóa một dòng `answer_images` chỉ gỡ liên kết và không xóa tệp GCS.


---

## PHẦN 4: VOID ẢNH LÂM SÀNG (`tepdinhkem`)

Migration thủ công mới: `database/migration_2026_12_30_23_30_00_void_clinical_images.sql` (idempotent, chạy tay trên PostgreSQL đã deploy; backend tiếp tục `ddl-auto=validate`; test dùng schema Hibernate/H2 tạo từ entity). Cùng các cột/ràng buộc đã được thêm vào `database/base_migration.sql` cho cài mới.

* `trang_thai_anh VARCHAR(20) NOT NULL DEFAULT 'ACTIVE'`, CHECK IN (`ACTIVE`, `VOIDED`).
* `ly_do_huy_anh TEXT`, `ma_nguoi_huy_anh BIGINT` (person ID `ma_nguoi` của bệnh nhân chủ ảnh hủy), `thoi_diem_huy_anh TIMESTAMPTZ`. Bệnh nhân chủ ảnh tự hủy ảnh của mình với lý do bắt buộc; bác sĩ chỉ đọc, không hủy.
* CHECK `ck_tep_huy_anh`: `VOIDED` bắt buộc lý do không rỗng + người hủy + thời điểm hủy; `ACTIVE` bắt buộc cả ba NULL. Void giữ nguyên dòng `tepdinhkem` và object GCS; ảnh voided bị ẩn khỏi thư viện/ảnh câu trả lời/ảnh tổn thương và không gắn được vào câu trả lời hay ảnh tổn thương mới.
