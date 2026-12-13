package mayday.exceptions;

import mayday.dto.responses.ApiResponseEnum;
import mayday.exceptions.api.ApiException;
import org.springframework.http.HttpStatus;

/**
 * Loi nghiep vu ho so benh an, dung chung ma phan hoi voi ApiResponseEnum.
 */
public class MedicalRecordException extends ApiException {
    private MedicalRecordException(HttpStatus status, ApiResponseEnum apiResponse, String message) {
        super(status, apiResponse, message);
    }

    public static MedicalRecordException notFound() {
        return new MedicalRecordException(HttpStatus.NOT_FOUND,
                                          ApiResponseEnum.NOT_FOUND,
                                          "Medical record not found");
    }

    public static MedicalRecordException forbidden() {
        return new MedicalRecordException(HttpStatus.FORBIDDEN,
                                          ApiResponseEnum.UNAUTHORIZED,
                                          "Cannot access another user's data");
    }

    public static MedicalRecordException invalid(String message) {
        return new MedicalRecordException(HttpStatus.BAD_REQUEST,
                                          ApiResponseEnum.INVALID_PARAMETER_VALUE,
                                          message);
    }
}
