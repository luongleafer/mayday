package mayday.entities.bieumaukham;

import jakarta.persistence.*;
import org.hibernate.annotations.CurrentTimestamp;
import org.hibernate.annotations.SourceType;

import java.time.OffsetDateTime;

/**
 * Biểu diễn một biểu mẫu trong hệ thống
 * Ứng với bảng `maubieu`
 */
@Entity
@Table(name = "maubieu",
        uniqueConstraints = {
                @UniqueConstraint(columnNames = "loaiMau"),
                @UniqueConstraint(columnNames = {"maCode", "phienBan"})
        }
)
public class MauBieu {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long maMau;

    @Column(length = 50)
    private String maCode;

    private Integer phienBan;

    @Column(length = 30, updatable = false, insertable = false)
    private String loaiMau;

    @ManyToOne(optional = false)
    @JoinColumn(name = "loaiMau", referencedColumnName = "maLoaiMau")
    private DanhMucLoaiMau loaiMauTheoDanhMuc;

    @Column(length = 200)
    private String tenMau;

    private String moTa;

    @Enumerated(EnumType.STRING)
    private TrangThaiMauType trangThai;

    private Long maNguoiTao;

    @CurrentTimestamp(source = SourceType.DB)
    @Column(updatable = false)
    private OffsetDateTime thoiDiemTao;

    @CurrentTimestamp(source = SourceType.DB)
    private OffsetDateTime thoiDiemCapNhat;

    @CurrentTimestamp(source = SourceType.DB)
    private OffsetDateTime thoiDiemPhatHanh;

    @Enumerated(EnumType.STRING)
    private PhamViChiaSeType phamViChiaSe;
}
