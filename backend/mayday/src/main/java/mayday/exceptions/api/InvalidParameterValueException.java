package mayday.exceptions.api;

import org.springframework.http.HttpStatus;

public class InvalidParameterValueException extends ApiException {
    public InvalidParameterValueException() {
        super("1004", HttpStatus.BAD_REQUEST, "Parameter value is invalid");
    }
}
