package mayday.entities.xetnghiem;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.*;
import lombok.*;
import mayday.entities.nguoi.NhanVien;

import java.time.OffsetDateTime;

@Entity
@Table(name = "ketquaxetnghiem")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class KetQuaXetNghiem {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "ma_ket_qua_xn")
    private Long maKetQuaXn;

    @JsonIgnore
    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "ma_chi_tiet_xn", nullable = false)
    private ChiTietPhieuXetNghiem chiTietPhieuXetNghiem;

    @Column(name = "gia_tri_ket_qua", columnDefinition = "text")
    private String giaTriKetQua;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "bac_si_ket_luan")
    private NhanVien bacSiKetLuan;

    @Column(name = "ghi_chu_ket_qua", columnDefinition = "text")
    private String ghiChuKetQua;

    @Builder.Default
    @Column(name = "thoi_diem_tao", nullable = false, updatable = false)
    private OffsetDateTime thoiDiemTao = OffsetDateTime.now();

    @Builder.Default
    @Column(name = "thoi_diem_cap_nhat", nullable = false)
    private OffsetDateTime thoiDiemCapNhat = OffsetDateTime.now();
}
