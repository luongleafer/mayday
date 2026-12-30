package mayday.dto.responses;

import com.fasterxml.jackson.annotation.JsonProperty;
import mayday.entities.bieumaukham.MauBieu;
import mayday.entities.bieumaukham.NguoiTraLoiType;
import mayday.entities.bieumaukham.TrangThaiMauType;
import tools.jackson.databind.PropertyNamingStrategies;
import tools.jackson.databind.annotation.JsonNaming;

import java.util.List;
import java.util.Optional;

@JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
public record TemplateDetailResponse(
        Long id,
        String codeTemplate,
        String name,
        String description,
        String version,
        String isActive,
        String status,
        @JsonProperty("loai_mau") String loaiMau,
        @JsonProperty("pham_vi_chia_se") String phamViChiaSe,
        @JsonProperty("ma_nguoi_tao") Long maNguoiTao,
        String createdAt,
        String updatedAt,
        List<SectionDetailDTO> sections
) {
    public TemplateDetailResponse(MauBieu template) {
        this(template, false);
    }

    public TemplateDetailResponse(MauBieu template, boolean patientOnly) {
        this(
                template.getMaMau(),
                template.getMaCode(),
                template.getTenMau(),
                Optional.ofNullable(template.getMoTa()).orElse(""),
                template.getPhienBan().toString(),
                template.getTrangThai() == TrangThaiMauType.NGUNG_DUNG ? "0" : "1",
                template.getTrangThai().toString(),
                template.getLoaiMau(),
                template.effectiveShareScopeName(),
                template.getMaNguoiTao(),
                template.getThoiDiemTao() != null ? template.getThoiDiemTao().toString() : null,
                template.getThoiDiemCapNhat() != null ? template.getThoiDiemCapNhat().toString() : null,
                template.getSections() != null
                        ? template.getSections().stream()
                        .filter(section -> !patientOnly
                                || section.getNguoiTraLoi() == NguoiTraLoiType.BENH_NHAN
                                || section.getNguoiTraLoi() == NguoiTraLoiType.BAC_SI_HOAC_BENH_NHAN)
                        .map(SectionDetailDTO::new).toList()
                        : List.of()
        );
    }
}
