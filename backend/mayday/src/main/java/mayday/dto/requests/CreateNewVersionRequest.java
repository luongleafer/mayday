package mayday.dto.requests;

import tools.jackson.databind.PropertyNamingStrategies;
import tools.jackson.databind.annotation.JsonNaming;

@JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
public record CreateNewVersionRequest(
        String description,
        String version,
        String phamViChiaSe
) {
}
