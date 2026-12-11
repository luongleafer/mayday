package mayday.security;


import org.springframework.security.core.AuthenticationException;

public class InvalidAuthParamValueException extends AuthenticationException {
    public InvalidAuthParamValueException(String message) {
        super(message);
    }
}
