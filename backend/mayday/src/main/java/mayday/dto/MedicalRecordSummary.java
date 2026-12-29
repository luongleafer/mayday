package mayday.dto;

import com.fasterxml.jackson.annotation.JsonProperty;

public record MedicalRecordSummary(
        @JsonProperty("medical_record_id") Long maHoSo,
        @JsonProperty("status") String trangThai,
        @JsonProperty("patient_name") String tenBenhNhan,
        @JsonProperty("assigned_doctor_id") Long assignedDoctorId,
        @JsonProperty("assigned_doctor_name") String assignedDoctorName,
        @JsonProperty("created_at") String createdAt
) {
}
