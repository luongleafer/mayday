package mayday.exceptions.api;

import mayday.dto.responses.ApiResponseEnum;
import org.springframework.http.HttpStatus;

/**
 * Bao loi trung du lieu hoac du lieu dang duoc su dung: HTTP 409 va ma 2003 theo tab 3. response code & Slide 4.
 */
public class ConflictException extends ApiException {
    private ConflictException(String message) {
        super(HttpStatus.CONFLICT, ApiResponseEnum.INVALID_PARAMETER_VALUE, message);
    }

    public static ConflictException duplicate(String message) {
        return new ConflictException("Conflict: " + message);
    }

    public static ConflictException inUse(String message) {
        return new ConflictException("In use: " + message);
    }
}
