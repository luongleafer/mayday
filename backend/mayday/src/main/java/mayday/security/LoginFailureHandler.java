package mayday.security;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import mayday.dto.responses.ApiResponse;
import mayday.dto.responses.ApiResponseEnum;
import org.jspecify.annotations.NonNull;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.AuthenticationServiceException;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.DisabledException;
import org.springframework.security.authentication.LockedException;
import org.springframework.security.authentication.InternalAuthenticationServiceException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.web.authentication.AuthenticationFailureHandler;

import java.io.IOException;

public class LoginFailureHandler implements AuthenticationFailureHandler {
    @Override
    public void onAuthenticationFailure(@NonNull HttpServletRequest request,
                                        @NonNull HttpServletResponse response,
                                        @NonNull AuthenticationException exception) throws IOException {
        switch (exception) {
            case UsernameNotFoundException _ -> ResponseUtils
                    .writeResponse(response,
                                   HttpStatus.NOT_FOUND,
                                   ApiResponseEnum.NOT_FOUND.getResponse());
            case LockedException _, DisabledException _ -> ResponseUtils
                    .writeResponse(response,
                                   HttpStatus.FORBIDDEN,
                                   new ApiResponse<>(ApiResponseEnum.UNAUTHORIZED.getCodeAsString(),
                                                     "User account is locked",
                                                     null));
            case BadCredentialsException _ -> ResponseUtils
                    .writeResponse(response,
                                   HttpStatus.UNAUTHORIZED,
                                   ApiResponseEnum.USER_NOT_VALIDATED.getResponse());
            case InvalidAuthParamTypeException _ -> ResponseUtils
                    .writeResponse(response,
                                   HttpStatus.BAD_REQUEST,
                                   ApiResponseEnum.INVALID_PARAMETER_TYPE.getResponse());
            case InvalidAuthParamValueException _ -> ResponseUtils
                    .writeResponse(response,
                                   HttpStatus.BAD_REQUEST,
                                   ApiResponseEnum.INVALID_PARAMETER_VALUE.getResponse());
            case MissingAuthParamException _ -> ResponseUtils
                    .writeResponse(response,
                                   HttpStatus.BAD_REQUEST,
                                   ApiResponseEnum.NOT_ENOUGH_PARAMETER.getResponse());
            case AuthenticationServiceException _ ->
                    ResponseUtils.writeResponse(response, HttpStatus.UNAUTHORIZED, ApiResponseEnum.UNAUTHORIZED.getResponse());
            default -> ResponseUtils
                    .writeResponse(response,
                                   HttpStatus.BAD_REQUEST,
                                   ApiResponseEnum.EXCEPTION.getResponse());
        }

    }
}
