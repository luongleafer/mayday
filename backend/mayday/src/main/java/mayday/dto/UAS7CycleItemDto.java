package mayday.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.NotNull;
import lombok.Builder;

@Builder
@JsonInclude(JsonInclude.Include.NON_NULL)
public record UAS7CycleItemDto(
        @JsonProperty("cycle_id") @NotNull String cycleId,
        @JsonProperty("patient_id") @NotNull String patientId,
        @JsonProperty("start_date") @NotNull String startDate,
        @JsonProperty("end_date") @NotNull String endDate,
        @JsonProperty("status") @NotNull String status,
        @JsonProperty("valid_days") Integer validDays,
        @JsonProperty("total_score") Integer totalScore,
        @JsonProperty("created_at") String createdAt,
        @JsonProperty("updated_at") String updatedAt
) {}
