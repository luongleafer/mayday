package mayday.exceptions.api;

import mayday.dto.responses.ApiResponseEnum;
import org.springframework.http.HttpStatus;

public class MissingParameterException extends ApiException {
    public MissingParameterException() {
        super(HttpStatus.BAD_REQUEST, ApiResponseEnum.NOT_ENOUGH_PARAMETER, "");
    }
}
