package mayday.dto.responses;

import mayday.entities.bieumaukham.MauBieu;
import tools.jackson.databind.PropertyNamingStrategies;
import tools.jackson.databind.annotation.JsonNaming;

@JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
public record CreateTemplateResponse(
        Long id,
        String codeTemplate,
        String name,
        String description,
        String version,
        String isActive,
        String createdAt,
        String updatedAt
) {

    public CreateTemplateResponse(MauBieu template) {
        this(
                template.getMaMau(),
                template.getMaCode(),
                template.getTenMau(),
                template.getMoTa(),
                template.getPhienBan().toString(),
                switch (template.getTrangThai()) {
                    case NHAP, DANG_DUNG -> "1";
                    case NGUNG_DUNG -> "0";
                },
                template.getThoiDiemTao().toString(),
                template.getThoiDiemCapNhat().toString()
        );
    }
}
