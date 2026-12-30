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
import java.util.Locale;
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
    @Setter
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
    @Setter
    private PhamViChiaSeType phamViChiaSe;

    public String effectiveShareScopeName() {
        if (phamViChiaSe != null) {
            return phamViChiaSe.name();
        }
        return "BENH_AN".equals(loaiMau)
                ? PhamViChiaSeType.RIENG_TU.name()
                : PhamViChiaSeType.CONG_KHAI.name();
    }

    public static MauBieu fromRequest(CreateTemplateRequest request, Long doctorId) {
        return fromRequest(request, doctorId, PhamViChiaSeType.RIENG_TU);
    }

    public static MauBieu fromRequest(
            CreateTemplateRequest request,
            Long doctorId,
            PhamViChiaSeType defaultShareScope
    ) {
        MauBieu newTemplate = new MauBieu();
        newTemplate.maCode = request.codeTemplate().trim().toUpperCase(Locale.ROOT);
        newTemplate.tenMau = request.name().trim();
        newTemplate.moTa = request.description();
        newTemplate.maNguoiTao = doctorId;
        if (request.phamViChiaSe() == null || request.phamViChiaSe().isBlank()) {
            newTemplate.phamViChiaSe = defaultShareScope != null ? defaultShareScope : PhamViChiaSeType.RIENG_TU;
        } else {
            try {
                newTemplate.phamViChiaSe = PhamViChiaSeType.valueOf(
                        request.phamViChiaSe().trim().toUpperCase(Locale.ROOT)
                );
            } catch (IllegalArgumentException _) {
                throw new InvalidParameterValueException("Chế độ chia sẻ mẫu chỉ nhận RIENG_TU hoặc CONG_KHAI.");
            }
        }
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
                } else throw new InvalidParameterValueException(
                        "Trạng thái khởi tạo mẫu chỉ nhận '1' (Bản nháp) hoặc '0' (Ngừng dùng)."
                );
            }
        } catch (IllegalArgumentException _) {
            throw new InvalidParameterValueException("Phiên bản hoặc trạng thái mẫu không hợp lệ.");
        }
        return newTemplate;
    }

    @OneToMany(mappedBy = "template")
    @OrderBy("thuTu ASC")
    private List<PhanMau> sections;

    public static MauBieu newVersionFrom(
            MauBieu source,
            int version,
            String description,
            PhamViChiaSeType shareScope,
            Long authorId
    ) {
        MauBieu copy = new MauBieu();
        copy.maCode = source.getMaCode();
        copy.tenMau = source.getTenMau();
        copy.moTa = description;
        copy.phienBan = version;
        copy.trangThai = TrangThaiMauType.NHAP;
        copy.maNguoiTao = authorId;
        copy.phamViChiaSe = shareScope;
        copy.loaiMauTheoDanhMuc = source.getLoaiMauTheoDanhMuc();
        return copy;
    }
}
