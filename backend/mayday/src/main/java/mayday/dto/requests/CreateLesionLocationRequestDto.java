package mayday.dto.requests;

import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * Request body for creating a lesion location (loc01).
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CreateLesionLocationRequestDto {

    @JsonProperty("episode_id")
    @NotBlank
    private String episodeId;

    @JsonProperty("body_part")
    @NotBlank
    @Size(max = 255)
    private String bodyPart;

    @JsonProperty("occurred_at")
    private String occurredAt;

    /**
     * JSON-encoded context tag data, as specified by the loc01 API contract.
     */
    @JsonProperty("context_tags")
    @Size(max = 255)
    private String contextTags;

    @JsonProperty("context_other")
    private String contextOther;

    @JsonProperty("medication_name")
    @Size(max = 255)
    private String medicationName;

    @JsonProperty("medication_taken_ago")
    @Size(max = 100)
    private String medicationTakenAgo;

    @JsonProperty("medication_unit")
    @Size(max = 50)
    private String medicationUnit;
}
