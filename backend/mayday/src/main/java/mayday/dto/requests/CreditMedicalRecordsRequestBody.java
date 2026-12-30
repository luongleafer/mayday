package mayday.dto.requests;

import com.fasterxml.jackson.annotation.JsonProperty;

import java.time.LocalDate;

public record CreditMedicalRecordsRequestBody(
        @JsonProperty("status")
        String trangThai,

        @JsonProperty("instructions")
        String danDo,

        @JsonProperty("follow_up_date")
        LocalDate ngayHenTaiKham
) {
    public CreditMedicalRecordsRequestBody(String trangThai, String danDo) {
        this(trangThai, danDo, null);
    }
}
