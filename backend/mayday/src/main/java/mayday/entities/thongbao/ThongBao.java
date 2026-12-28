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
import org.hibernate.type.SqlTypes;

import java.time.OffsetDateTime;
import java.util.Map;

@Entity
@Table(name = "thongbao", schema = "public")
@Getter
@Setter
@NoArgsConstructor
public class ThongBao {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "ma_thong_bao", nullable = false)
    private Long maThongBao;

    @Column(name = "ma_tai_khoan", nullable = false)
    private Long maTaiKhoan;

    @Column(name = "ma_loai_thong_bao", nullable = false, length = 30)
    private String maLoaiThongBao;

    @Column(name = "ma_ung_dung", length = 50)
    private String maUngDung;

    @Column(name = "tieu_de", nullable = false, length = 200)
    private String tieuDe;

    @Column(name = "noi_dung", columnDefinition = "text")
    private String noiDung;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "du_lieu", columnDefinition = "jsonb")
    private Map<String, Object> duLieu;

    @CurrentTimestamp(source = SourceType.DB)
    @Column(name = "thoi_diem_tao", nullable = false, updatable = false)
    private OffsetDateTime thoiDiemTao;

    @Column(name = "thoi_diem_doc")
    private OffsetDateTime thoiDiemDoc;

    @Column(name = "thoi_diem_xoa")
    private OffsetDateTime thoiDiemXoa;
}
