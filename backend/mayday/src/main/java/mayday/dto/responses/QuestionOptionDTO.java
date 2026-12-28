package mayday.dto.responses;

import mayday.entities.bieumaukham.LuaChon;
import tools.jackson.databind.PropertyNamingStrategies;
import tools.jackson.databind.annotation.JsonNaming;

@JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
public record QuestionOptionDTO(
        Long id,
        String optionText,
        String optionValue,
        Integer order
) {
    public QuestionOptionDTO(LuaChon option) {
        this(
                option.getMaLuaChon(),
                option.getNoiDung(),
                option.getMaCode(),
                option.getThuTu()
        );
    }
}
