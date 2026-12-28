package mayday.dto.requests;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import tools.jackson.databind.PropertyNamingStrategies;
import tools.jackson.databind.annotation.JsonNaming;

import java.time.LocalDate;

@JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
public record CreateSessionRequest(
        Long assignedDoctorId, // Mã bác sĩ phụ trách phiên khám, nếu trống mặc định là mã bác sĩ tạo hồ sơ bệnh án
        Long roomId, // Mã phòng, nếu có
        LocalDate date, // Ngày khám, để trống sẽ là ngày tạo
        @NotNull @Positive Long templateId, // Mã mẫu phiếu khám động cho phiên khám,
        String sessionType // Loại phiên khám, nếu trống sẽ là loại của bệnh án CAP hoặc MAN
) {
}
