package mayday.dto.requests;

import tools.jackson.databind.PropertyNamingStrategies;
import tools.jackson.databind.annotation.JsonNaming;

import java.time.LocalDate;

@JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
public record FinishSessionRequest(
        LocalDate nextDate,
        String summary,
        String planned,
        String instruction
) {
}
