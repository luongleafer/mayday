package mayday.dto.requests;

import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

// UAS7CreateRequestDto.java
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class UAS7CreateRequestDto {
    @JsonProperty("medical_record_id")
    @NotBlank(message = "medical_record_id is required")
    private String medicalRecordId;

    @JsonProperty("score_date")
    @NotBlank(message = "score_date is required")
    private String scoreDate;

    @JsonProperty("iss7")
    @NotBlank(message = "iss7 is required")
    private String iss7;

    @JsonProperty("hss7")
    @NotBlank(message = "hss7 is required")
    private String hss7;

    @JsonProperty("note")
    private String note;
}
