package mayday.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.*;
import mayday.entities.bieumaukham.CauHoi;
import mayday.entities.bieumaukham.DisplayCondition;
import mayday.entities.bieumaukham.LuaChon;

import java.math.BigDecimal;
import java.util.List;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ClassifyQuestionDto {

    @JsonProperty("question_id")
    private String questionId;

    @JsonProperty("question_text")
    private String questionText;

    @JsonProperty("type_question")
    private String typeQuestion; // radio, checkbox, number...

    @JsonProperty("section_id")
    private Long sectionId;

    @JsonProperty("is_required")
    private Boolean required;

    @JsonProperty("unit")
    private String unit;

    @JsonProperty("min_value")
    private BigDecimal minValue;

    @JsonProperty("max_value")
    private BigDecimal maxValue;

    @JsonProperty("parent_question_id")
    private String parentQuestionId;

    @JsonProperty("show_if_answer")
    private DisplayCondition showIfAnswer;

    @JsonProperty("options")
    private List<OptionItem> options;

    public static ClassifyQuestionDto from(CauHoi question) {
        return ClassifyQuestionDto.builder()
                .questionId(question.getMaCode())
                .questionText(question.getNoiDung())
                .typeQuestion(question.getLoaiCauHoi().getStringValue())
                .sectionId(question.getMaPhan())
                .required(question.getBatBuoc())
                .unit(question.getDonVi())
                .minValue(question.getGiaTriNhoNhat())
                .maxValue(question.getGiaTriLonNhat())
                .parentQuestionId(question.getCauHoiCha() == null ? null : question.getCauHoiCha().getMaCode())
                .showIfAnswer(question.getDieuKienHienThi())
                .options(question.getDanhSachLuaChon().stream().map(OptionItem::from).toList())
                .build();
    }

    @Getter
    @Setter
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class OptionItem {
        @JsonProperty("id")
        private Long id;

        @JsonProperty("option_text")
        private String optionText;

        @JsonProperty("option_value")
        private String optionValue;

        private static OptionItem from(LuaChon option) {
            return new OptionItem(option.getMaLuaChon(), option.getNoiDung(), option.getMaCode());
        }
    }
}
