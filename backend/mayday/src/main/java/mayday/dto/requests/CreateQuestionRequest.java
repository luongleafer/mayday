package mayday.dto.requests;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.annotation.Nullable;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Positive;
import mayday.entities.bieumaukham.DisplayCondition;
import tools.jackson.databind.PropertyNamingStrategies;
import tools.jackson.databind.annotation.JsonNaming;

import java.math.BigDecimal;
import java.util.List;

@JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
public record CreateQuestionRequest(
        @NotBlank String questionId,
        @NotBlank String questionText,
        @NotBlank String typeQuestion,
        String placeholder,
        String order,
        String isRequired,
        Long parentQuestionId,
        DisplayCondition showIfAnswer,
        String helpText,
        Boolean allowImage,
        String unit,
        BigDecimal minValue,
        BigDecimal maxValue,
        List<@Valid CreateQuestionOptionsRequest> options
) {
}
