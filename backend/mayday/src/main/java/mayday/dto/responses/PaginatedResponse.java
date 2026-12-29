package mayday.dto.responses;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.util.List;

/** Adds pagination metadata while preserving the existing data array. */
public class PaginatedResponse<T> extends ApiResponse<List<T>> {
    private final long totalRecords;

    public PaginatedResponse(List<T> data, long totalRecords) {
        super(ApiResponse.<List<T>>ok(data).getCode(), ApiResponse.<List<T>>ok(data).getMessage(), data);
        this.totalRecords = totalRecords;
    }

    @JsonProperty("total_records")
    public long getTotalRecords() {
        return totalRecords;
    }
}
