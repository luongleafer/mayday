package mayday.dto.responses;

import tools.jackson.databind.PropertyNamingStrategies;
import tools.jackson.databind.annotation.JsonNaming;

import java.time.LocalDate;

@JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
public record PatientVisitResponse(
        Long medicalSessionId,
        Long medicalRecordId,
        Long patientId,
        Long doctorId,
        String doctorName,
        String recordType,
        LocalDate visitDate,
        Integer visitNumber,
        String summary,
        String instructions,
        LocalDate followUpDate
) {
}
