package mayday.exceptions.api;

import org.springframework.http.HttpStatus;

public class ActionDoneException extends ApiException {
    public ActionDoneException() {
        super("1010", HttpStatus.BAD_REQUEST, "Action has been done previously");
    }
}
