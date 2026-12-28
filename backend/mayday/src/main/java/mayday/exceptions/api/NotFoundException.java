package mayday.exceptions.api;

import mayday.dto.responses.ApiResponseEnum;
import org.springframework.http.HttpStatus;

/**
 * Bao tai nguyen hoac khoa ngoai khong ton tai: HTTP 404 va ma 9992.
 */
public class NotFoundException extends ApiException {
    public NotFoundException(String resource, Object id) {
        super(HttpStatus.NOT_FOUND, ApiResponseEnum.NOT_FOUND,
              resource + " with id " + id + " was not found");
    }
}
