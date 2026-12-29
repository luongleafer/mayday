package mayday.dto.requests;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Positive;
import tools.jackson.databind.PropertyNamingStrategies;
import tools.jackson.databind.annotation.JsonNaming;

import java.time.LocalDate;

@JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
public record EditProfileRequest(
        String fullName,
        String gender,
        @Positive
        @Min(1900)
        Integer yearOfBirth,
        LocalDate dateOfBirth,
        String career,
        String ethnic,
        String hamletAddress,
        String communeAddress,
        String cityAddress,
        String workPlace,
        String healthInsuranceNumber,
        String healthInsuranceValidate,
        String nextOfKinName,
        String nextOfKinPhone
) {
}
