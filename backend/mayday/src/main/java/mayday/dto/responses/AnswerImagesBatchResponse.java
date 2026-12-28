package mayday.dto.responses;

import com.fasterxml.jackson.annotation.JsonProperty;

import java.util.List;

public record AnswerImagesBatchResponse(
        @JsonProperty("total") String total,
        @JsonProperty("data") List<DataItem> data
) {
    public record DataItem(
            @JsonProperty("id") String id,
            @JsonProperty("answer_id") String answerId,
            @JsonProperty("attachment_id") String attachmentId
    ) {
    }
}
