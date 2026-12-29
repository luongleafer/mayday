package mayday.dto.requests;

import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

import java.util.List;

public record LinkAnswerImagesBatchRequest(
        @JsonProperty("answer_id") @NotNull @Positive Long answerId,
        @JsonProperty("attachments") @NotEmpty List<@Valid AttachmentReference> attachments
) {
    public record AttachmentReference(
            @JsonProperty("attachment_id") @NotNull @Positive Long attachmentId
    ) {
    }
}
