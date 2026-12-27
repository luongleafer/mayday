package mayday.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.*;
import mayday.entities.bieumaukham.DisplayCondition;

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

    @JsonProperty("section_title")
    private String sectionTitle;

    @JsonProperty("section_description")
    private String sectionDescription;

    @JsonProperty("question_order")
    private Integer questionOrder;

    @JsonProperty("required")
    private Boolean required;

    @JsonProperty("unit")
    private String unit;

    @JsonProperty("minimum_value")
    private java.math.BigDecimal minimumValue;

    @JsonProperty("maximum_value")
    private java.math.BigDecimal maximumValue;

    @JsonProperty("parent_question_id")
    private String parentQuestionId;

    @JsonProperty("display_condition")
    private DisplayCondition displayCondition;

    @JsonProperty("options")
    private List<OptionItem> options;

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

        @JsonProperty("order")
        private Integer order;
    }
}
