package mayday.dto.requests;

import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

public record CreateCustomMedicalRecordRequestDto(
        @JsonProperty("patient_id")
        @NotNull(message = "patient_id is required")
        @Positive(message = "patient_id must be positive")
        Long patientId,

        @JsonProperty("template_id")
        @NotNull(message = "template_id is required")
        @Positive(message = "template_id must be positive")
        Long templateId
) {
}
