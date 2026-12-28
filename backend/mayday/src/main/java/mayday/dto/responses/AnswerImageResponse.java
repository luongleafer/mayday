package mayday.dto.responses;

import com.fasterxml.jackson.annotation.JsonProperty;

public record AnswerImageResponse(
        @JsonProperty("answer_image_id") String answerImageId,
        @JsonProperty("answer_id") String answerId,
        @JsonProperty("attachment_id") String attachmentId,
        @JsonProperty("option_value") String optionValue,
        @JsonProperty("attachment") ImageAttachmentResponse attachment,
        @JsonProperty("created_at") String createdAt
) {
}
