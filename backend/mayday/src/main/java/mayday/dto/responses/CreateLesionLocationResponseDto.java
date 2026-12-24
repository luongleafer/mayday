package mayday.dto.responses;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * Data payload for the loc01 response. ApiResponse<T> supplies the envelope.
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CreateLesionLocationResponseDto {

    @JsonProperty("lesion_location_id")
    private String lesionLocationId;

    @JsonProperty("episode_id")
    private String episodeId;

    @JsonProperty("body_part")
    private String bodyPart;

    @JsonProperty("occurred_at")
    private String occurredAt;

    @JsonProperty("context_tags")
    private String contextTags;

    @JsonProperty("context_other")
    private String contextOther;

    @JsonProperty("medication_name")
    private String medicationName;

    @JsonProperty("medication_taken_ago")
    private String medicationTakenAgo;

    @JsonProperty("medication_unit")
    private String medicationUnit;

    @JsonProperty("created_at")
    private String createdAt;

    @JsonProperty("updated_at")
    private String updatedAt;
}
