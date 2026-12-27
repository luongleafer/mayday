package mayday.dto.requests;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.util.List;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class ClassifyRecordRequestDto {

    @JsonProperty("patient_id")
    private Long patientId;

    @JsonProperty("answers")
    private List<AnswerItem> answers;

    public ClassifyRecordRequestDto(List<AnswerItem> answers) {
        this.answers = answers;
    }

    @Getter
    @Setter
    @NoArgsConstructor
    @AllArgsConstructor
    public static class AnswerItem {
        @JsonProperty("question_id")
        private String questionId;

        @JsonProperty("option_value")
        private String optionValue;

        // Supports non-choice question types and CHON_NHIEU values from the schema.
        @JsonProperty("answer_value")
        private Object answerValue;

        public AnswerItem(String questionId, String optionValue) {
            this.questionId = questionId;
            this.optionValue = optionValue;
        }
    }
}
