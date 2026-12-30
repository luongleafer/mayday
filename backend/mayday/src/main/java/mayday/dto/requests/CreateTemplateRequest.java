package mayday.dto.requests;

import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.NotBlank;
import mayday.entities.bieumaukham.TrangThaiMauType;
import org.hibernate.validator.constraints.Length;
import tools.jackson.databind.PropertyNamingStrategies;
import tools.jackson.databind.annotation.JsonNaming;

@JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
public record CreateTemplateRequest(
        @NotBlank @Length(max = 50) String codeTemplate,
        @NotBlank @Length(max = 200) String name,
        String description,
        String version,
        String isActive,
        TrangThaiMauType status,
        @JsonProperty("pham_vi_chia_se") String phamViChiaSe
) {
    public CreateTemplateRequest(
            String codeTemplate,
            String name,
            String description,
            String version,
            String isActive
    ) {
        this(codeTemplate, name, description, version, isActive, null, null);
    }

    public CreateTemplateRequest(
            String codeTemplate,
            String name,
            String description,
            String version,
            String isActive,
            TrangThaiMauType status
    ) {
        this(codeTemplate, name, description, version, isActive, status, null);
    }
}
