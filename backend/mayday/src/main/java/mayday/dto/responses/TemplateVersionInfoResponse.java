package mayday.dto.responses;

import tools.jackson.databind.PropertyNamingStrategies;
import tools.jackson.databind.annotation.JsonNaming;

@JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
public record TemplateVersionInfoResponse(
        int sourceVersion,
        int targetVersion,
        boolean targetVersionExists,
        int latestVersion,
        int nextVersion
) {
}
