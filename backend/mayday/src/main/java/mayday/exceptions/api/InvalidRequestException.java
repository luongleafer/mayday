package mayday.exceptions.api;

import mayday.dto.responses.ApiResponseEnum;
import org.springframework.http.HttpStatus;

/**
 * Bao du lieu dau vao khong hop le: HTTP 400 va ma nghiep vu 1004.
 */
public class InvalidRequestException extends ApiException {
    public InvalidRequestException(String message) {
        super(HttpStatus.BAD_REQUEST, ApiResponseEnum.INVALID_PARAMETER_VALUE, message);
    }
}
