package mayday.dto.requests;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Positive;
import tools.jackson.databind.PropertyNamingStrategies;
import tools.jackson.databind.annotation.JsonNaming;

@JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
public record CreateQuestionOptionsRequest(

        @NotBlank String optionText,
        @NotBlank String optionValue,
        @Positive Integer order,
        Boolean triggerImageUpload
) {
}
