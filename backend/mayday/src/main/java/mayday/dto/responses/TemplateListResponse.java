package mayday.dto.responses;

import tools.jackson.databind.PropertyNamingStrategies;
import tools.jackson.databind.annotation.JsonNaming;

import java.util.List;

@JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
public record TemplateListResponse(
        List<TemplateDTO> items,
        long totalRecords
) {
}
