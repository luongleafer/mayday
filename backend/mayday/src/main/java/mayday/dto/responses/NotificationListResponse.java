package mayday.dto.responses;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.util.List;

public record NotificationListResponse(
        String code,
        String message,
        List<NotificationItemResponse> data,
        @JsonProperty("total_records") long totalRecords,
        @JsonProperty("unread_count") long unreadCount
) {
    public static NotificationListResponse ok(
            List<NotificationItemResponse> data,
            long totalRecords,
            long unreadCount
    ) {
        return new NotificationListResponse(
                ApiResponseEnum.OK.getCodeAsString(),
                ApiResponseEnum.OK.getMessage(),
                data,
                totalRecords,
                unreadCount
        );
    }
}
