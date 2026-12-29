package mayday.dto.requests;

import mayday.dto.responses.ApiResponseEnum;
import mayday.exceptions.api.ApiException;
import mayday.exceptions.api.MissingParameterException;
import org.springframework.http.HttpStatus;
import tools.jackson.databind.JsonNode;

import java.util.List;

public record MedicalRecordAnswersRequest(Long templateId, List<Input> answers) {
    public static MedicalRecordAnswersRequest from(JsonNode body) {
        if (body == null || body.isNull()) {
            throw new MissingParameterException("answers is required");
        }
        JsonNode items = body.isArray() ? body : body.get("answers");
        if (items == null || items.isNull() || items.isArray() && items.isEmpty()) {
            throw new MissingParameterException("answers is required");
        }
        if (!items.isArray()) {
            throw invalidType("answers must be an array");
        }
        JsonNode template = body.isObject() ? body.get("template_id") : null;
        if (template != null && !template.isNull() && (!template.isIntegralNumber() || !template.canConvertToLong())) {
            throw invalidType("template_id must be an integer");
        }
        return new MedicalRecordAnswersRequest(template == null || template.isNull() ? null : template.asLong(),
                items.values().stream().map(MedicalRecordAnswersRequest::readAnswer).toList());
    }

    private static Input readAnswer(JsonNode item) {
        JsonNode id = item.get("question_id");
        if (id == null || id.isNull() || id.isString() && id.asString().isBlank()) {
            throw new MissingParameterException("question_id is required");
        }
        if (!id.isString() && !id.isIntegralNumber()) {
            throw invalidType("question_id must be a code or an integer");
        }
        JsonNode value = item.get("answer_value");
        if (value == null || value.isNull()) {
            value = item.get("answer_text");
        }
        return new Input(id.isString() ? id.asString() : id.toString(), value);
    }

    private static ApiException invalidType(String message) {
        return new ApiException(HttpStatus.BAD_REQUEST, ApiResponseEnum.INVALID_PARAMETER_TYPE, message);
    }

    public record Input(String questionId, JsonNode value) {
    }
}
