package mayday.dto.responses;

import tools.jackson.databind.PropertyNamingStrategies;
import tools.jackson.databind.annotation.JsonNaming;

import java.time.LocalDate;
import java.time.OffsetDateTime;

@JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
public record FinishSessionResponse(
        Long sessionId,
        Long medicalRecordId,
        LocalDate nextDate,
        String summary,
        String planned,
        String instruction,
        Integer submittedFormsCount,
        OffsetDateTime finishedAt
) {
}
