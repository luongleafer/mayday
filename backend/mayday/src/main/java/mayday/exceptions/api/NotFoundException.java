package mayday.exceptions.api;

import mayday.dto.responses.ApiResponseEnum;
import org.springframework.http.HttpStatus;

/**
 * Bao tai nguyen hoac khoa ngoai khong ton tai: HTTP 404 va ma 2003 theo tab 3. response code & Slide 4.
 */
public class NotFoundException extends ApiException {
    public NotFoundException(String resource, Long id) {
        super(HttpStatus.NOT_FOUND, ApiResponseEnum.NOT_FOUND, "");
    }
}
