package mayday.exceptions;

import java.util.LinkedHashMap;
import java.util.Map;

import mayday.dto.responses.ApiResponse;
import mayday.dto.responses.ApiResponseEnum;
import mayday.exceptions.api.ApiException;
import mayday.utils.PersistenceUtils;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

/**
 * Chuyen loi nghiep vu, validation va rang buoc database thanh response JSON thong nhat.
 */
@RestControllerAdvice
public class GlobalExceptionHandler {


    @ExceptionHandler(ApiException.class)
    ResponseEntity<ApiResponse<Void>> handleApiException(ApiException exception) {
        return ResponseEntity
                .status(exception.getStatus())
                .body(exception.getApiResponse().getResponse());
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
        return ResponseEntity.badRequest()
                .body(ApiResponseEnum.INVALID_PARAMETER_TYPE.getResponse());
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    ResponseEntity<ApiResponse<Void>> handleMalformedJson(HttpMessageNotReadableException exception) {
        return ResponseEntity.badRequest()
                .body(ApiResponseEnum.INVALID_PARAMETER_TYPE.getResponse());
    }

    @ExceptionHandler(IllegalArgumentException.class)
    ResponseEntity<ApiResponse<Void>> handleIllegalArgument(IllegalArgumentException exception) {
        return ResponseEntity.badRequest()
                .body(ApiResponseEnum.INVALID_PARAMETER_VALUE.getResponse());
    }

    // Bat loi rang buoc con lai, ke ca khi du lieu bi thay doi boi request dong thoi.
    @ExceptionHandler(DataIntegrityViolationException.class)
    ResponseEntity<ApiResponse<Void>> handleDataIntegrity(DataIntegrityViolationException exception) {
        if (PersistenceUtils.isUniqueConstraintViolation(exception)) {
            return ResponseEntity.status(409)
                    .body(ApiResponseEnum.INVALID_PARAMETER_VALUE.getResponse());
        }
        return ResponseEntity.badRequest()
                .body(ApiResponseEnum.INVALID_PARAMETER_TYPE.getResponse());
    }

    @ExceptionHandler(Exception.class)
    ResponseEntity<ApiResponse<Void>> genericExceptionHandler(Exception exception) {
        return ResponseEntity.internalServerError().body(ApiResponseEnum.UNKNOWN_ERROR.getResponse());
    }
}
