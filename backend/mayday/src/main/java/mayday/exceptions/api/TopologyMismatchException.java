package mayday.exceptions.api;

import mayday.dto.responses.ApiResponseEnum;
import org.springframework.http.HttpStatus;

public class TopologyMismatchException extends ApiException {
    public TopologyMismatchException(String message) {
        super(HttpStatus.BAD_REQUEST, ApiResponseEnum.INVALID_PARAMETER_VALUE, message);
    }
}
