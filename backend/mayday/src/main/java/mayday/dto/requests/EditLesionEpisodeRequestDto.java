package mayday.dto.requests;

import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * Partial update body for lesion03. Null fields are left unchanged.
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class EditLesionEpisodeRequestDto {

    @Size(max = 255)
    private String name;

    @JsonProperty("occurred_at")
    private String occurredAt;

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

    private String description;
}
