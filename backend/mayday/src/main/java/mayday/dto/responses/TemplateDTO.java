package mayday.dto.responses;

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
        String createdAt
) {

    public TemplateDTO(MauBieu template) {
        this(template.getMaMau(),
             template.getMaCode(),
             template.getTenMau(),
             Optional.ofNullable(template.getMoTa()).orElse(""),
             template.getPhienBan().toString(),
             template.getTrangThai().toString(),
             template.getThoiDiemTao().toString()
        );
    }

}
