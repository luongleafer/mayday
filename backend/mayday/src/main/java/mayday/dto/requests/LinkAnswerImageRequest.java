package mayday.dto.requests;

import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record LinkAnswerImageRequest(
        @JsonProperty("answer_id") @NotNull Long answerId,
        @JsonProperty("attachment_id") @NotNull Long attachmentId,
        @JsonProperty("option_value") @Size(max = 100) String optionValue
) {
}
