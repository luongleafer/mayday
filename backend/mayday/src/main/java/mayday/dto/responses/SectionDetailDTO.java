package mayday.dto.responses;

import mayday.entities.bieumaukham.PhanMau;
import tools.jackson.databind.PropertyNamingStrategies;
import tools.jackson.databind.annotation.JsonNaming;

import java.util.List;

@JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
public record SectionDetailDTO(
        Long sectionId,
        Long templateId,
        String title,
        Integer order,
        String isRequired,
        String filledBy,
        List<QuestionDetailDTO> questions
) {
    public SectionDetailDTO(PhanMau section) {
        this(
                section.getMaPhan(),
                section.getMaMau(),
                section.getTieuDe(),
                section.getThuTu(),
                section.getBatBuoc() ? "1" : "0",
                section.getNguoiTraLoi() != null ? section.getNguoiTraLoi().getStringValue() : null,
                section.getQuestions() != null
                        ? section.getQuestions().stream().map(QuestionDetailDTO::new).toList()
                        : List.of()
        );
    }
}
