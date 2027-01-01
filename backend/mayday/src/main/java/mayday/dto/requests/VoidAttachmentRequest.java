package mayday.dto.requests;

import com.fasterxml.jackson.annotation.JsonProperty;

public record VoidAttachmentRequest(@JsonProperty("reason") String reason) {
}
