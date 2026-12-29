package mayday.dto.responses;

import com.fasterxml.jackson.annotation.JsonProperty;
import mayday.entities.hosobenhan.HoSoBenhAn;

public record SetAcceptMedicalRecordsResponse(
        @JsonProperty("medical_record_id") Long maHoSo,
        @JsonProperty("status") String trangThai,
        @JsonProperty("assigned_doctor_id") Long maBacSi,
        @JsonProperty("session_id") Long sessionId
) {
    public SetAcceptMedicalRecordsResponse(HoSoBenhAn hoSoBenhAn, Long maBacSi, Long sessionId) {
        this(hoSoBenhAn.getMaHoSo(), hoSoBenhAn.getTrangThai(), maBacSi, sessionId);
    }
}
