package mayday.dto.requests;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Positive;
import mayday.entities.bieumaukham.DisplayCondition;
import tools.jackson.databind.PropertyNamingStrategies;
import tools.jackson.databind.annotation.JsonNaming;

import java.util.List;

@JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
public record EditQuestionRequest(
        String questionText,
        String typeQuestion,
        String placeholder,
        @Positive Integer order,
        Boolean isRequired,
        Long parentQuestionId,
        DisplayCondition showIfAnswer,
        String helpText,
        Boolean allowImage,
        List<@Valid CreateQuestionOptionsRequest> options
) {
}
