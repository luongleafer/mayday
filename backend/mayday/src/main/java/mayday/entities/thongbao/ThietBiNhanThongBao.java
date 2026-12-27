package mayday.entities.thongbao;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.CurrentTimestamp;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.annotations.SourceType;
import org.hibernate.annotations.UpdateTimestamp;
import org.hibernate.type.SqlTypes;

import java.time.OffsetDateTime;
import java.util.Map;

@Entity
@Table(name = "thietbinhanthongbao", schema = "public")
@Getter
@Setter
@NoArgsConstructor
public class ThietBiNhanThongBao {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "ma_thiet_bi", nullable = false)
    private Long maThietBi;

    @Column(name = "ma_tai_khoan", nullable = false)
    private Long maTaiKhoan;

    @Column(name = "ma_phien_dang_nhap")
    private Long maPhienDangNhap;

    @Column(name = "ma_ung_dung", nullable = false, length = 50)
    private String maUngDung;

    @Column(name = "nha_cung_cap", nullable = false, length = 10)
    private String nhaCungCap;

    @Column(name = "nen_tang", length = 10)
    private String nenTang;

    @Column(name = "token", nullable = false, columnDefinition = "text")
    private String token;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "du_lieu_bo_sung", columnDefinition = "jsonb")
    private Map<String, Object> duLieuBoSung;

    @CurrentTimestamp(source = SourceType.DB)
    @Column(name = "thoi_diem_tao", nullable = false, updatable = false)
    private OffsetDateTime thoiDiemTao;

    @UpdateTimestamp(source = SourceType.DB)
    @Column(name = "thoi_diem_cap_nhat", nullable = false)
    private OffsetDateTime thoiDiemCapNhat;

    @Column(name = "thoi_diem_vo_hieu")
    private OffsetDateTime thoiDiemVoHieu;

    @Column(name = "ly_do_vo_hieu")
    private String lyDoVoHieu;
}
