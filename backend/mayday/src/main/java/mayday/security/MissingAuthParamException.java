package mayday.security;


import org.springframework.security.core.AuthenticationException;

public class MissingAuthParamException extends AuthenticationException {
    public MissingAuthParamException(String message) {
        super(message);
    }
}
