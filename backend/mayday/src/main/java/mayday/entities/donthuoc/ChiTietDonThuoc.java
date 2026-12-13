package mayday.entities.donthuoc;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.*;
import lombok.*;
import mayday.entities.thuoc.Thuoc;

import java.time.OffsetDateTime;

@Entity
@Table(name = "chitietdonthuoc")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ChiTietDonThuoc {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "ma_chi_tiet_don_thuoc")
    private Long maChiTietDonThuoc;

    @JsonIgnore
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "ma_don_thuoc", nullable = false)
    private DonThuoc donThuoc;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "ma_thuoc")
    private Thuoc thuoc;

    @Column(name = "ten_thuoc_bo_sung")
    private String tenThuocBoSung;

    @Column(name = "lieu_dung", nullable = false)
    private String lieuDung;

    @Column(name = "thoi_gian_dung", nullable = false)
    private String thoiGianDung;

    @Column(name = "ma_ke_hoach_dieu_tri")
    private String maKeHoachDieuTri;

    @Builder.Default
    @Column(name = "thoi_diem_tao", nullable = false, updatable = false)
    private OffsetDateTime thoiDiemTao = OffsetDateTime.now();
}
