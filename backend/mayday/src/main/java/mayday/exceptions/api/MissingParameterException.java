package mayday.exceptions.api;

import org.springframework.http.HttpStatus;

public class MissingParameterException extends ApiException {
    public MissingParameterException() {
        super("1002", HttpStatus.BAD_REQUEST, "Missing parameter");
    }
}
