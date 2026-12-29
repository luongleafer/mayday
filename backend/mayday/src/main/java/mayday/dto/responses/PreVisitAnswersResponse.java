package mayday.dto.responses;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.PropertyNamingStrategies;
import tools.jackson.databind.annotation.JsonNaming;

import java.util.List;

@JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
public record PreVisitAnswersResponse(Long templateId, Long formId, boolean editable, List<Item> answers) {
    @JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
    public record Item(
            Long questionId,
            String questionCode,
            String questionText,
            String typeQuestion,
            boolean isRequired,
            List<QuestionOptionDTO> options,
            JsonNode answerValue
    ) {
    }
}
