package mayday.services.hosobenhan;

import mayday.dto.requests.ClassifyRecordRequestDto.AnswerItem;
import mayday.dto.responses.ApiResponseEnum;
import mayday.entities.bieumaukham.CauHoi;
import mayday.exceptions.api.ApiException;
import mayday.exceptions.api.InvalidRequestException;
import mayday.exceptions.api.MissingParameterException;
import org.springframework.http.HttpStatus;
import tools.jackson.databind.JsonNode;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

final class ClassificationAnswers {
    private ClassificationAnswers() {
    }

    static Map<String, JsonNode> validate(List<CauHoi> questions, List<AnswerItem> items) {
        var questionsByCode = questions.stream()
                .collect(Collectors.toMap(CauHoi::getMaCode, Function.identity()));
        Map<String, JsonNode> answers = new LinkedHashMap<>();
        for (AnswerItem item : items) {
            if (item == null || item.getQuestionId() == null || item.getQuestionId().isBlank()
                    || item.getOptionValue() == null || item.getOptionValue().isNull()) {
                throw new MissingParameterException("Each answer requires question_id and option_value");
            }
            CauHoi question = questionsByCode.get(item.getQuestionId());
            if (question == null) {
                throw new InvalidRequestException("Question " + item.getQuestionId() + " does not belong to this template");
            }
            if (answers.putIfAbsent(question.getMaCode(), item.getOptionValue()) != null) {
                throw new InvalidRequestException("Duplicate answer for " + question.getMaCode());
            }
            validateValue(question, item.getOptionValue());
        }
        for (CauHoi question : questions) {
            boolean answered = answers.containsKey(question.getMaCode());
            boolean visible = isVisible(question, answers, new HashSet<>());
            if (visible && Boolean.TRUE.equals(question.getBatBuoc()) && !answered) {
                throw new MissingParameterException("Answer required for " + question.getMaCode());
            }
            if (!visible && answered) {
                throw new InvalidRequestException("Question " + question.getMaCode() + " is not visible");
            }
        }
        return answers;
    }

    private static void validateValue(CauHoi question, JsonNode value) {
        boolean correctType = switch (question.getLoaiCauHoi()) {
            case CHU, NGAY, CHON_MOT -> value.isString();
            case SO -> value.isNumber();
            case CO_KHONG -> value.isBoolean();
            case CHON_NHIEU -> value.isArray() && value.values().stream().allMatch(JsonNode::isString);
        };
        if (!correctType) {
            throw new ApiException(HttpStatus.BAD_REQUEST, ApiResponseEnum.INVALID_PARAMETER_TYPE,
                    "Incorrect answer type for " + question.getMaCode());
        }
        boolean valid = switch (question.getLoaiCauHoi()) {
            case CHU -> !value.asString().isBlank();
            case NGAY -> validDate(value.asString());
            case SO -> inRange(value.decimalValue(), question.getGiaTriNhoNhat(), question.getGiaTriLonNhat());
            case CO_KHONG -> true;
            case CHON_MOT -> matchesOption(question, value.asString());
            case CHON_NHIEU -> !value.isEmpty() && value.values().stream().allMatch(
                    option -> matchesOption(question, option.asString()));
        };
        if (!valid) {
            throw new InvalidRequestException("Invalid answer for " + question.getMaCode());
        }
    }

    private static boolean validDate(String value) {
        try {
            return LocalDate.parse(value).getYear() >= 1;
        } catch (DateTimeParseException exception) {
            return false;
        }
    }

    private static boolean matchesOption(CauHoi question, String code) {
        return question.getDanhSachLuaChon().stream().anyMatch(option -> option.getMaCode().equals(code));
    }

    private static boolean inRange(BigDecimal value, BigDecimal min, BigDecimal max) {
        return (min == null || value.compareTo(min) >= 0) && (max == null || value.compareTo(max) <= 0);
    }

    private static boolean isVisible(CauHoi question, Map<String, JsonNode> answers, Set<String> visited) {
        CauHoi parent = question.getCauHoiCha();
        if (parent == null) {
            return true;
        }
        if (!visited.add(question.getMaCode())) {
            throw new IllegalStateException("Circular condition in classification template at " + question.getMaCode());
        }
        JsonNode parentAnswer = answers.get(parent.getMaCode());
        if (parentAnswer == null || !isVisible(parent, answers, visited)) {
            return false;
        }
        var condition = question.getDieuKienHienThi();
        if (condition == null) {
            return true;
        }
        if (condition.getMinimumValue() != null || condition.getMaximumValue() != null) {
            return parentAnswer.isNumber() &&
                    inRange(parentAnswer.decimalValue(), condition.getMinimumValue(), condition.getMaximumValue());
        }
        List<String> expected = condition.getAnswerMatch() == null
                ? condition.getAnyAnswersMatch()
                : List.of(condition.getAnswerMatch());
        return expected == null || (parentAnswer.isArray()
                ? parentAnswer.values().stream().anyMatch(value -> expected.contains(value.asString()))
                : expected.contains(parentAnswer.asString()));
    }
}
