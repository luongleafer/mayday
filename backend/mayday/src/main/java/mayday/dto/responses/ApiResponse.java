package mayday.dto.responses;

import lombok.Getter;
import lombok.Setter;
import mayday.exceptions.api.ApiException;

/**
 * Dinh dang response chung: code la ma nghiep vu, message la thong bao, data la ket qua.
 */
@Getter
public class ApiResponse<T> {

    String code;
    String message;

    @Setter
    T data;

    public ApiResponse(String code, String message, T data) {
        this.code = code;
        this.message = message;
        this.data = data;
    }

    public ApiResponse(int code, String message) {
        this(String.valueOf(code), message, null);
    }

    public static <T> ApiResponse<T> ok(T data) {
        return new ApiResponse<>("1000", "OK", data);
    }

    public static <T> ApiResponse<T> created(T data) {
        return new ApiResponse<>("1000", "Created successfully", data);
    }
}
