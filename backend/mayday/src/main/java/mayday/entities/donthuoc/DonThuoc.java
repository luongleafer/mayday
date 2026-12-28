package mayday.entities.donthuoc;

import jakarta.persistence.*;
import lombok.*;
import mayday.entities.nguoi.NhanVien;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "donthuoc")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class DonThuoc {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "ma_don_thuoc")
    private Long maDonThuoc;

    @Column(name = "ma_ho_so", nullable = false)
    private Long maHoSo;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "ma_bac_si", nullable = false)
    private NhanVien bacSi;

    @Builder.Default
    @Column(name = "ngay_ke_don", nullable = false)
    private LocalDate ngayKeDon = LocalDate.now();

    @Builder.Default
    @Column(name = "trang_thai_don")
    private String trangThaiDon = "DANG_DIEU_TRI";

    @Column(name = "ghi_chu_dieu_tri", columnDefinition = "text")
    private String ghiChuDieuTri;

    @Builder.Default
    @Column(name = "ngung_thuoc_lan_sau")
    private Boolean ngungThuocLanSau = false;

    @Column(name = "thuoc_can_ngung_truoc_tai_kham")
    private String thuocCanNgungTruocTaiKham;

    @Builder.Default
    @Column(name = "thoi_diem_tao", nullable = false, updatable = false)
    private OffsetDateTime thoiDiemTao = OffsetDateTime.now();

    @Builder.Default
    @Column(name = "thoi_diem_cap_nhat", nullable = false)
    private OffsetDateTime thoiDiemCapNhat = OffsetDateTime.now();

    @Builder.Default
    @OneToMany(mappedBy = "donThuoc", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<ChiTietDonThuoc> danhSachChiTiet = new ArrayList<>();

    public void themChiTiet(ChiTietDonThuoc chiTiet) {
        danhSachChiTiet.add(chiTiet);
        chiTiet.setDonThuoc(this);
    }
}
