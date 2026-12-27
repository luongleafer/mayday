package mayday.dto.responses;

import mayday.entities.bieumaukham.MauBieu;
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
        String createdAt,
        String updatedAt,
        List<SectionDetailDTO> sections
) {
    public TemplateDetailResponse(MauBieu template) {
        this(
                template.getMaMau(),
                template.getMaCode(),
                template.getTenMau(),
                Optional.ofNullable(template.getMoTa()).orElse(""),
                template.getPhienBan().toString(),
                template.getTrangThai().toString(),
                template.getThoiDiemTao() != null ? template.getThoiDiemTao().toString() : null,
                template.getThoiDiemCapNhat() != null ? template.getThoiDiemCapNhat().toString() : null,
                template.getSections() != null
                        ? template.getSections().stream().map(SectionDetailDTO::new).toList()
                        : List.of()
        );
    }
}
