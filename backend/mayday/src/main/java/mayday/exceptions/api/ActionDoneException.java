package mayday.exceptions.api;

import mayday.dto.responses.ApiResponseEnum;
import org.springframework.http.HttpStatus;

public class ActionDoneException extends ApiException {
    public ActionDoneException() {
        super(HttpStatus.BAD_REQUEST, ApiResponseEnum.ACTION_DONE, "");
    }
}
