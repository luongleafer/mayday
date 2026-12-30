package mayday.dto.requests;

import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.Min;
import tools.jackson.databind.PropertyNamingStrategies;
import tools.jackson.databind.annotation.JsonNaming;

@JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
public record EditTemplateRequest(
        String name,

        String description,

        @Min(1)
        Integer version,

        String isActive,

        String codeTemplate,

        @JsonProperty("pham_vi_chia_se")
        String phamViChiaSe
) {
    public EditTemplateRequest(String name, String description, Integer version, String isActive) {
        this(name, description, version, isActive, null, null);
    }

    public EditTemplateRequest(String name, String description, Integer version, String isActive, String codeTemplate) {
        this(name, description, version, isActive, codeTemplate, null);
    }
}
