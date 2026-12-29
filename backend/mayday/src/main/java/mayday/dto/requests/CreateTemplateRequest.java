package mayday.dto.requests;

import jakarta.validation.constraints.NotBlank;
import mayday.entities.bieumaukham.TrangThaiMauType;
import org.hibernate.validator.constraints.Length;
import tools.jackson.databind.PropertyNamingStrategies;
import tools.jackson.databind.annotation.JsonNaming;

@JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
public record CreateTemplateRequest(
        @NotBlank @Length(max = 50) String codeTemplate,
        @NotBlank @Length(max = 200) String name,
        String description,
        String version,
        String isActive,
        TrangThaiMauType status
) {
}
