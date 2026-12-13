package mayday.exceptions.api;

import lombok.Getter;
import mayday.dto.responses.ApiResponseEnum;
import org.springframework.http.HttpStatus;

/**
 * Loi nghiep vu co kem ma phan hoi va HTTP status de exception handler xu ly thong nhat.
 */
@Getter
public class ApiException extends RuntimeException {
    private final HttpStatus status;
    private final ApiResponseEnum apiResponse;

    public ApiException(HttpStatus status, ApiResponseEnum apiResponse, String message) {
        super(message);
        this.status = status;
        this.apiResponse = apiResponse;
    }

}
