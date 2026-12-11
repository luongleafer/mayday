package mayday.entities.xetnghiem;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.*;
import lombok.*;

import java.time.OffsetDateTime;

@Entity
@Table(name = "chitietphieuxetnghiem")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ChiTietPhieuXetNghiem {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "ma_chi_tiet_xn")
    private Long maChiTietXn;

    @JsonIgnore
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "ma_phieu_xet_nghiem", nullable = false)
    private PhieuYeuCauXetNghiem phieuYeuCauXetNghiem;

    @Column(name = "ten_xet_nghiem", nullable = false)
    private String tenXetNghiem;

    @Column(name = "mo_ta_yeu_cau", columnDefinition = "text")
    private String moTaYeuCau;

    @Builder.Default
    @Column(name = "thoi_diem_tao", nullable = false, updatable = false)
    private OffsetDateTime thoiDiemTao = OffsetDateTime.now();

    @OneToOne(mappedBy = "chiTietPhieuXetNghiem", cascade = CascadeType.ALL, fetch = FetchType.LAZY)
    private KetQuaXetNghiem ketQua;
}
