package mayday.security;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.jspecify.annotations.NonNull;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.web.authentication.AuthenticationFailureHandler;

import java.io.IOException;

public class LoginFailureHandler implements AuthenticationFailureHandler {
    @Override
    public void onAuthenticationFailure(@NonNull HttpServletRequest request, @NonNull HttpServletResponse response, @NonNull AuthenticationException exception) throws IOException {
        switch (exception) {
            case UsernameNotFoundException usernameNotFoundException ->
                    ResponseUtils.writeResponse(response, HttpStatus.NOT_FOUND, "9992", "Username not found", null);
            case BadCredentialsException badCredentialsException ->
                    ResponseUtils.writeResponse(response, HttpStatus.UNAUTHORIZED, "9995", "User is not validated", null);
            case InvalidAuthParamTypeException invalidAuthParamTypeException ->
                    ResponseUtils.writeResponse(response, HttpStatus.NOT_FOUND, "1003", "Invalid parameter type", null);
            case InvalidAuthParamValueException invalidAuthParamValueException ->
                    ResponseUtils.writeResponse(response, HttpStatus.BAD_REQUEST, "1004", "Invalid parameter value", null);
            case MissingAuthParamException _ ->
                    ResponseUtils.writeResponse(response, HttpStatus.BAD_REQUEST, "1002", "Missing parameter", null);
            default -> ResponseUtils.writeResponse(response, HttpStatus.BAD_REQUEST, "9999", "Exception error", null);
        }

    }
}
