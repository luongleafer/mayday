package mayday.dto.requests;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class CreateMedicalRecordRequestDto {
    @JsonProperty("classification_form_id")
    private Long classificationFormId;

    @JsonProperty("patient_id")
    private Long patientId;
}
