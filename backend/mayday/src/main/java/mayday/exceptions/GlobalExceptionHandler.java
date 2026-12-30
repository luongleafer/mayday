package mayday.exceptions;

import java.io.IOException;
import java.util.LinkedHashMap;
import java.util.Map;

import lombok.extern.slf4j.Slf4j;
import mayday.dto.responses.ApiResponse;
import mayday.dto.responses.ApiResponseEnum;
import mayday.exceptions.api.ApiException;
import mayday.utils.PersistenceUtils;
import org.springframework.dao.DataAccessException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.oauth2.jwt.JwtException;
import org.springframework.security.oauth2.server.resource.InvalidBearerTokenException;
import org.springframework.web.HttpMediaTypeException;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.HandlerMethodValidationException;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.servlet.NoHandlerFoundException;
import org.springframework.web.servlet.resource.NoResourceFoundException;

/**
 * Chuyen loi nghiep vu, validation va rang buoc database thanh response JSON thong nhat.
 */
@Slf4j
@RestControllerAdvice
public class GlobalExceptionHandler {

    @ExceptionHandler(ApiException.class)
    ResponseEntity<ApiResponse<Void>> handleApiException(ApiException exception) {
        ApiResponseEnum apiResponse = exception.getApiResponse();
        String message = exception.getMessage();
        if (message == null || message.isBlank()) {
            message = apiResponse.getMessage();
        }
        return ResponseEntity
                .status(exception.getStatus())
                .body(new ApiResponse<>(apiResponse.getCodeAsString(), message, null));
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    ResponseEntity<ApiResponse<Object>> handleValidation(MethodArgumentNotValidException exception) {
        Map<String, String> errors = new LinkedHashMap<>();
        boolean missingRequired = false;
        for (var error : exception.getBindingResult().getFieldErrors()) {
            errors.putIfAbsent(error.getField(), error.getDefaultMessage());
            String code = error.getCode();
            if ("NotBlank".equals(code) || "NotNull".equals(code) || "NotEmpty".equals(code)) {
                missingRequired = true;
            }
        }
        if (missingRequired) {
            return ResponseEntity.badRequest()
                    .body(ApiResponseEnum.NOT_ENOUGH_PARAMETER.withData(errors));
        }
        return ResponseEntity.badRequest()
                .body(ApiResponseEnum.INVALID_PARAMETER_VALUE.withData(errors));
    }

    @ExceptionHandler(MissingServletRequestParameterException.class)
    ResponseEntity<ApiResponse<Void>> handleMissingParameter(MissingServletRequestParameterException exception) {
        return ResponseEntity.badRequest()
                .body(ApiResponseEnum.NOT_ENOUGH_PARAMETER.getResponse());
    }

    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    ResponseEntity<ApiResponse<Void>> handleTypeMismatch(MethodArgumentTypeMismatchException exception) {
        if (String.valueOf(exception.getValue()).matches("^-?\\d+$")) {
            return ResponseEntity.badRequest()
                    .body(ApiResponseEnum.INVALID_PARAMETER_VALUE.getResponse());
        } else return ResponseEntity.badRequest().body(ApiResponseEnum.INVALID_PARAMETER_TYPE.getResponse());
    }

    @ExceptionHandler(HttpMediaTypeException.class)
    ResponseEntity<ApiResponse<Void>> handleMalformedJson(Exception exception) {
        return ResponseEntity.badRequest()
                .body(ApiResponseEnum.INVALID_PARAMETER_TYPE.getResponse());
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    ResponseEntity<ApiResponse<Void>> handleUnreadableHttpMessage(HttpMessageNotReadableException exception) {
        if (exception.getLocalizedMessage().contains("Required request body is missing")) {
            return ResponseEntity.badRequest().body(ApiResponseEnum.NOT_ENOUGH_PARAMETER.getResponse());
        }
        return ResponseEntity.badRequest()
                .body(ApiResponseEnum.INVALID_PARAMETER_TYPE.getResponse());
    }

    @ExceptionHandler({IllegalArgumentException.class, HandlerMethodValidationException.class})
    ResponseEntity<ApiResponse<Void>> handleIllegalArgument() {
        return ResponseEntity.badRequest()
                .body(ApiResponseEnum.INVALID_PARAMETER_VALUE.getResponse());
    }

    @ExceptionHandler(AccessDeniedException.class)
    ResponseEntity<ApiResponse<Void>> handleAccessDenied(AccessDeniedException exception) {
        return ResponseEntity.status(HttpStatus.FORBIDDEN)
                .body(ApiResponseEnum.UNAUTHORIZED.getResponse());
    }

    @ExceptionHandler({NoResourceFoundException.class, NoHandlerFoundException.class})
    ResponseEntity<ApiResponse<Void>> handleNotFound(Exception exception) {
        return ResponseEntity.status(HttpStatus.NOT_FOUND)
                .body(ApiResponseEnum.NOT_FOUND.getResponse());
    }

    @ExceptionHandler(HttpRequestMethodNotSupportedException.class)
    ResponseEntity<ApiResponse<Void>> handleMethodNotSupported(HttpRequestMethodNotSupportedException exception) {
        return ResponseEntity.status(HttpStatus.METHOD_NOT_ALLOWED)
                .body(ApiResponseEnum.INVALID_METHOD.getResponse());
    }

    // Bat loi rang buoc con lai, ke ca khi du lieu bi thay doi boi request dong thoi.
    @ExceptionHandler(DataIntegrityViolationException.class)
    ResponseEntity<ApiResponse<Void>> handleDataIntegrity(DataIntegrityViolationException exception) {
        String message = PersistenceUtils.resolveConstraintOrTriggerMessage(exception);
        if (message == null || message.isBlank()) {
            message = ApiResponseEnum.INVALID_PARAMETER_VALUE.getMessage();
        }
        ApiResponse<Void> body = new ApiResponse<>(
                ApiResponseEnum.INVALID_PARAMETER_VALUE.getCodeAsString(),
                message,
                null
        );
        if (PersistenceUtils.isUniqueConstraintViolation(exception)) {
            return ResponseEntity.status(HttpStatus.CONFLICT).body(body);
        }
        return ResponseEntity.badRequest().body(body);
    }


    @ExceptionHandler(InvalidBearerTokenException.class)
    ResponseEntity<ApiResponse<Void>> handleInvalidJwtExceptions(InvalidBearerTokenException exception) {
        return ResponseEntity.status(401).body(ApiResponseEnum.INVALID_TOKEN.getResponse());
    }

    @ExceptionHandler(DataAccessException.class)
    ResponseEntity<ApiResponse<Void>> handleDataAccessExeption(DataAccessException exception) {
        String message = PersistenceUtils.resolveConstraintOrTriggerMessage(exception);
        if (PersistenceUtils.isInsufficientPrivilegeViolation(exception)) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(new ApiResponse<>(
                    ApiResponseEnum.UNAUTHORIZED.getCodeAsString(),
                    message != null && !message.isBlank() ? message : ApiResponseEnum.UNAUTHORIZED.getMessage(),
                    null
            ));
        }
        return ResponseEntity.badRequest().body(new ApiResponse<>(
                ApiResponseEnum.INVALID_PARAMETER_VALUE.getCodeAsString(),
                message != null && !message.isBlank() ? message : ApiResponseEnum.INVALID_PARAMETER_VALUE.getMessage(),
                null
        ));
    }

    @ExceptionHandler(Exception.class)
    ResponseEntity<ApiResponse<Void>> handleUnexpectedException(Exception exception) {
        log.error("Unhandled exception", exception);
        return ResponseEntity.internalServerError()
                .body(ApiResponseEnum.EXCEPTION.getResponse());
    }
}
