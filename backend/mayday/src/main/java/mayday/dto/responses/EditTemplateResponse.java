package mayday.dto.responses;

import mayday.dto.requests.EditTemplateRequest;
import mayday.entities.bieumaukham.MauBieu;
import mayday.entities.bieumaukham.TrangThaiMauType;
import tools.jackson.databind.PropertyNamingStrategies;
import tools.jackson.databind.annotation.JsonNaming;

@JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
public record EditTemplateResponse(
        String codeTemplate,
        String name,
        String version,
        String isActive
) {

    public EditTemplateResponse(MauBieu template) {
        this(template.getMaCode(),
             template.getTenMau(),
             template.getPhienBan().toString(),
             template.getTrangThai() == TrangThaiMauType.NGUNG_DUNG ? "0" : "1"
        );
    }

}
