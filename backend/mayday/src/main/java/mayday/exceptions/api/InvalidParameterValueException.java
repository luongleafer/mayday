package mayday.exceptions.api;

import mayday.dto.responses.ApiResponseEnum;
import org.springframework.http.HttpStatus;

public class InvalidParameterValueException extends ApiException {
    public InvalidParameterValueException() {
        this("");
    }

    public InvalidParameterValueException(String message) {
        super(HttpStatus.BAD_REQUEST, ApiResponseEnum.INVALID_PARAMETER_VALUE, message);
    }
}
