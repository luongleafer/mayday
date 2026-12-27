package mayday.exceptions.api;

import mayday.dto.responses.ApiResponseEnum;
import org.springframework.http.HttpStatus;

public class NotAccessException extends ApiException {
    public NotAccessException(String message) {
        super(HttpStatus.BAD_REQUEST, ApiResponseEnum.UNAUTHORIZED, message);
    }
}
