package mayday.dto.responses;

import mayday.entities.bieumaukham.PhanMau;
import tools.jackson.databind.PropertyNamingStrategies;
import tools.jackson.databind.annotation.JsonNaming;

@JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
public record CreateSectionResponse(
        Long sectionId,
        Long templateId,
        String title,
        Integer order,
        String isRequired,
        String filledBy
) {

    public CreateSectionResponse(PhanMau section) {
        this(section.getMaPhan(),
             section.getTemplate().getMaMau(),
             section.getTieuDe(),
             section.getThuTu(),
             (section.getBatBuoc() ? "1" : "0"),
             section.getNguoiTraLoi().getStringValue()
        );
    }
}
