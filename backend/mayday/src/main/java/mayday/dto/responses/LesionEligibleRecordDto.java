package mayday.dto.responses;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.time.OffsetDateTime;

public record LesionEligibleRecordDto(
        @JsonProperty("medical_record_id") String medicalRecordId,
        @JsonProperty("status") String status,
        @JsonProperty("first_visit_at") OffsetDateTime firstVisitAt
) {
}
