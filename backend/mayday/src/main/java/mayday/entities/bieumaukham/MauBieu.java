package mayday.entities.bieumaukham;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
import mayday.dto.requests.CreateTemplateRequest;
import mayday.exceptions.api.InvalidParameterValueException;
import org.hibernate.annotations.CurrentTimestamp;
import org.hibernate.annotations.SourceType;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;

/**
 * Biểu diễn một biểu mẫu trong hệ thống
 * Ứng với bảng `maubieu`
 */
@Entity
@Table(name = "maubieu",
        uniqueConstraints = {
                @UniqueConstraint(columnNames = {"maMau", "loaiMau"}),
                @UniqueConstraint(columnNames = {"maCode", "phienBan"})
        }
)
@Getter
public class MauBieu {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long maMau;

    @Column(length = 50)
    private String maCode;

    @Setter
    private Integer phienBan;

    @Column(length = 30, updatable = false, insertable = false)
    private String loaiMau;

    @ManyToOne(optional = false)
    @JoinColumn(name = "loaiMau", referencedColumnName = "maLoaiMau")
    @Setter
    private DanhMucLoaiMau loaiMauTheoDanhMuc;

    @Column(length = 200)
    @Setter
    private String tenMau;

    @Setter
    private String moTa;

    @Enumerated(EnumType.STRING)
    @Setter
    private TrangThaiMauType trangThai;

    private Long maNguoiTao;

    @CurrentTimestamp(source = SourceType.DB)
    @Column(updatable = false)
    private OffsetDateTime thoiDiemTao;

    @CurrentTimestamp(source = SourceType.DB)
    private OffsetDateTime thoiDiemCapNhat;

    private OffsetDateTime thoiDiemPhatHanh;

    @Enumerated(EnumType.STRING)
    private PhamViChiaSeType phamViChiaSe;

    public static MauBieu fromRequest(CreateTemplateRequest request, Long doctorId) {
        MauBieu newTemplate = new MauBieu();
        newTemplate.maCode = request.codeTemplate().trim();
        newTemplate.tenMau = request.name().trim();
        newTemplate.moTa = request.description();
        newTemplate.maNguoiTao = doctorId;
        newTemplate.phamViChiaSe = PhamViChiaSeType.RIENG_TU;
        try {
            if (request.version() == null || request.version().isBlank()) {
                newTemplate.phienBan = 1;
            } else {
                newTemplate.phienBan = Integer.parseInt(request.version().trim());
            }

            if (request.isActive() == null || request.isActive().isBlank()) {
                newTemplate.trangThai = TrangThaiMauType.NHAP;
            } else {
                if (request.isActive().equals("0")) {
                    newTemplate.trangThai = TrangThaiMauType.NGUNG_DUNG;
                } else if (request.isActive().equals("1")) {
                    newTemplate.trangThai = TrangThaiMauType.NHAP;
                } else throw new InvalidParameterValueException();
            }
        } catch (IllegalArgumentException _) {
            throw new InvalidParameterValueException();
        }
        return newTemplate;
    }

    @OneToMany(mappedBy = "template")
    @OrderBy("thuTu ASC")
    private List<PhanMau> sections;
}
