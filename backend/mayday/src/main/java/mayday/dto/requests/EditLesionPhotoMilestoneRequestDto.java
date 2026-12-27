package mayday.dto.requests;

import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * Partial update body for lphoto03.
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class EditLesionPhotoMilestoneRequestDto {

    @Pattern(regexp = "(?i)^(start|peak|normal)$")
    @Size(max = 50)
    private String milestone;

    @JsonProperty("itch_score")
    @Pattern(regexp = "(?:[0-9]|10)")
    private String itchScore;

    @JsonProperty("pain_score")
    @Pattern(regexp = "(?:[0-9]|10)")
    private String painScore;

    @JsonProperty("burn_score")
    @Pattern(regexp = "(?:[0-9]|10)")
    private String burnScore;

    @JsonProperty("hives_count")
    @Pattern(regexp = "\\d+")
    private String hivesCount;

    @JsonProperty("local_auas")
    @Pattern(regexp = "\\d{1,3}(?:\\.\\d{1,2})?")
    private String localAuas;

    @JsonProperty("annotated_url")
    @Size(max = 500)
    private String annotatedUrl;
}
