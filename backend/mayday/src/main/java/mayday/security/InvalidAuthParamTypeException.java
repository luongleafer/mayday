package mayday.security;

import org.springframework.security.core.AuthenticationException;


public class InvalidAuthParamTypeException extends AuthenticationException {
    public InvalidAuthParamTypeException() {
        super("");
    }
}
