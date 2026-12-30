package mayday.dto.responses;

import com.fasterxml.jackson.annotation.JsonProperty;
import mayday.entities.bieumaukham.MauBieu;
import tools.jackson.databind.PropertyNamingStrategies;
import tools.jackson.databind.annotation.JsonNaming;

import java.util.Optional;

@JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
public record TemplateDTO(
        Long id,
        String codeTemplate,
        String name,
        String description,
        String version,
        String isActive,
        @JsonProperty("loai_mau") String loaiMau,
        @JsonProperty("pham_vi_chia_se") String phamViChiaSe,
        @JsonProperty("ma_nguoi_tao") Long maNguoiTao,
        String createdAt
) {

    public TemplateDTO(MauBieu template) {
        this(template.getMaMau(),
             template.getMaCode(),
             template.getTenMau(),
             Optional.ofNullable(template.getMoTa()).orElse(""),
             template.getPhienBan().toString(),
             template.getTrangThai().toString(),
             template.getLoaiMau(),
             template.effectiveShareScopeName(),
             template.getMaNguoiTao(),
             template.getThoiDiemTao().toString()
        );
    }

}
