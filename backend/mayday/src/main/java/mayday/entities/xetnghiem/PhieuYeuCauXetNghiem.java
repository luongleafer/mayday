package mayday.entities.xetnghiem;

import jakarta.persistence.*;
import lombok.*;
import mayday.entities.nguoi.NhanVien;

import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "phieuyeucauxetnghiem")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class PhieuYeuCauXetNghiem {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "ma_phieu_xet_nghiem")
    private Long maPhieuXetNghiem;

    @Column(name = "ma_ho_so", nullable = false)
    private Long maHoSo;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "ma_bac_si", nullable = false)
    private NhanVien bacSi;

    @Builder.Default
    @Column(name = "trang_thai", nullable = false)
    private String trangThai = "PENDING";

    @Column(name = "ghi_chu", columnDefinition = "text")
    private String ghiChu;

    @Builder.Default
    @Column(name = "thoi_diem_tao", nullable = false, updatable = false)
    private OffsetDateTime thoiDiemTao = OffsetDateTime.now();

    @Builder.Default
    @Column(name = "thoi_diem_cap_nhat", nullable = false)
    private OffsetDateTime thoiDiemCapNhat = OffsetDateTime.now();

    @Builder.Default
    @OneToMany(mappedBy = "phieuYeuCauXetNghiem", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<ChiTietPhieuXetNghiem> danhSachChiTiet = new ArrayList<>();

    public void themChiTiet(ChiTietPhieuXetNghiem chiTiet) {
        danhSachChiTiet.add(chiTiet);
        chiTiet.setPhieuYeuCauXetNghiem(this);
    }
}
