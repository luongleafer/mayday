package mayday.exceptions.api;

import mayday.dto.responses.ApiResponseEnum;
import org.springframework.http.HttpStatus;

public class UserExistsException extends ApiException {
    public UserExistsException(String message) {
        super(HttpStatus.BAD_REQUEST, ApiResponseEnum.USER_EXISTED, message);
    }

    public UserExistsException() {
        this("User existed");
    }
}
