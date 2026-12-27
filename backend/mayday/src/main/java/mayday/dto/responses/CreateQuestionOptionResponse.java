package mayday.dto.responses;

import tools.jackson.databind.PropertyNamingStrategies;
import tools.jackson.databind.annotation.JsonNaming;

@JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
public record CreateQuestionOptionResponse(
        Long id,
        String optionText,
        String optionValue
) {
}
