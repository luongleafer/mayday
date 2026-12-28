package mayday.dto.responses;

import tools.jackson.databind.PropertyNamingStrategies;
import tools.jackson.databind.annotation.JsonNaming;

import java.time.LocalDate;

@JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
public record CreateSessionResponse(
        Long medicalRecordId,
        Long sessionId,
        Long roomId,
        LocalDate date,
        Long templateId,
        String sessionType
) {
}
