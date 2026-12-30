package mayday.dto.responses;

import mayday.entities.bieumaukham.CauHoi;
import mayday.entities.bieumaukham.DisplayCondition;
import tools.jackson.databind.PropertyNamingStrategies;
import tools.jackson.databind.annotation.JsonNaming;

import java.math.BigDecimal;
import java.util.List;

@JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
public record QuestionDetailDTO(
        Long questionId,
        String questionCode,
        Long sectionId,
        String questionText,
        String typeQuestion,
        String order,
        String isRequired,
        Long parentQuestionId,
        DisplayCondition showIfAnswer,
        String unit,
        BigDecimal minValue,
        BigDecimal maxValue,
        List<QuestionOptionDTO> options
) {
    public QuestionDetailDTO(CauHoi question) {
        this(
                question.getMaCauHoi(),
                question.getMaCode(),
                question.getMaPhan(),
                question.getNoiDung(),
                question.getLoaiCauHoi() != null ? question.getLoaiCauHoi().getStringValue() : null,
                question.getThuTu().toString(),
                question.getBatBuoc() ? "1" : "0",
                question.getMaCauHoiCha(),
                question.getDieuKienHienThi(),
                question.getDonVi(),
                question.getGiaTriNhoNhat(),
                question.getGiaTriLonNhat(),
                question.getDanhSachLuaChon() != null
                        ? question.getDanhSachLuaChon().stream().map(QuestionOptionDTO::new).toList()
                        : List.of()
        );
    }
}
