package mayday.dto.requests;

import jakarta.validation.constraints.Min;
import tools.jackson.databind.PropertyNamingStrategies;
import tools.jackson.databind.annotation.JsonNaming;

@JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
public record EditTemplateRequest(
        String name,

        String description,

        @Min(1)
        Integer version,

        String isActive
) {
}
