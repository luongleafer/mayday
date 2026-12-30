package mayday.dto.requests;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Positive;
import mayday.entities.bieumaukham.DisplayCondition;
import tools.jackson.databind.PropertyNamingStrategies;
import tools.jackson.databind.annotation.JsonNaming;

import java.math.BigDecimal;
import java.util.List;

@JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
public record EditQuestionRequest(
        String questionText,
        String typeQuestion,
        String placeholder,
        @Positive Integer order,
        Boolean isRequired,
        Long parentQuestionId,
        Boolean clearParent,
        DisplayCondition showIfAnswer,
        Boolean clearShowIfAnswer,
        String helpText,
        Boolean allowImage,
        String unit,
        BigDecimal minValue,
        BigDecimal maxValue,
        List<@Valid CreateQuestionOptionsRequest> options
) {
}
