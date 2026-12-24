package mayday.dto.responses;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class LesionPhotoItemDto {

    @JsonProperty("photo_id")
    private String photoId;

    @JsonProperty("episode_id")
    private String episodeId;

    @JsonProperty("location_id")
    private String locationId;

    @JsonProperty("attachment_id")
    private String attachmentId;

    @JsonProperty("taken_at")
    private String takenAt;

    private String milestone;

    @JsonProperty("itch_score")
    private String itchScore;

    @JsonProperty("pain_score")
    private String painScore;

    @JsonProperty("burn_score")
    private String burnScore;

    @JsonProperty("hives_count")
    private String hivesCount;

    @JsonProperty("local_auas")
    private String localAuas;

    @JsonProperty("annotated_url")
    private String annotatedUrl;

    @JsonProperty("created_at")
    private String createdAt;

    @JsonProperty("updated_at")
    private String updatedAt;

    private AttachmentItemDto attachment;

    @Getter
    @Setter
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class AttachmentItemDto {

        @JsonProperty("attachment_id")
        private String attachmentId;

        @JsonProperty("file_url")
        private String fileUrl;
    }
}
