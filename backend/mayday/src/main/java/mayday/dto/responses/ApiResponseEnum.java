package mayday.dto.responses;

import lombok.Getter;

@Getter
public enum ApiResponseEnum {
    OK(1000, "OK"),
    NOT_FOUND(9992, "Object is not existed."),
    CODE_VERIFY_INCORRECT(9993, "Code verify is incorrect."),
    NO_DATA(9994, "No data or end of list data."),
    USER_NOT_VALIDATED(9995, "User is not validated."),
    USER_EXISTED(9996, "User existed."),
    INVALID_METHOD(9997, "Method is invalid."),
    INVALID_TOKEN(9998, "Token is invalid."),
    EXCEPTION(9999, "Exception error."),
    DATABASE_CONNECTION_ERROR(1001, "Can not connect to DB."),
    NOT_ENOUGH_PARAMETER(1002, "Parameter is not enough."),
    INVALID_PARAMETER_TYPE(1003, "Parameter type is invalid."),
    INVALID_PARAMETER_VALUE(1004, "Parameter value is invalid."),
    UNKNOWN_ERROR(1005, "Unknown error."),
    FILE_TOO_BIG(1006, "File size is too big."),
    FILE_UPLOAD_FAILED(1007, "Upload file failed."),
    IMAGES_NUMBER_EXCEEDED(1008, "Maximum number of images."),
    UNAUTHORIZED(1009, "Not access."),
    ACTION_DONE(1010, "Action has been done previously by this user.");

    final int code;
    final String message;

    ApiResponseEnum(int code, String message) {
        this.code = code;
        this.message = message;
    }

    public <T> ApiResponse<T> withData(T data) {
        return new ApiResponse<>(String.valueOf(code), message, data);
    }

    public ApiResponse<Void> getResponse() {
        return withData(null);
    }

    public String getCodeAsString() {
        return String.valueOf(code);
    }

}
