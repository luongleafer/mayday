package mayday.dto.requests;

import jakarta.validation.constraints.Positive;
import tools.jackson.databind.PropertyNamingStrategies;
import tools.jackson.databind.annotation.JsonNaming;

import java.time.LocalDate;

@JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
public record CreateSessionRequest(
        @Positive Long assignedDoctorId, // Nếu cung cấp, phải là bác sĩ đang đăng nhập
        @Positive Long roomId, // Mã phòng, nếu có
        LocalDate date, // Ngày khám, để trống sẽ là ngày tạo
        @Positive Long templateId, // Mã mẫu cho phiên khám tùy chỉnh
        String sessionType, // Loại phiên khám, nếu trống sẽ là loại của bệnh án CAP hoặc MAN
        LocalDate followUpDate // Ngày hẹn tái khám, nếu đặt ngay khi tạo phiên
) {
    public CreateSessionRequest(Long assignedDoctorId, Long roomId, LocalDate date, Long templateId, String sessionType) {
        this(assignedDoctorId, roomId, date, templateId, sessionType, null);
    }
}
