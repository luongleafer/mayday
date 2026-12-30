package mayday.dto;

import com.fasterxml.jackson.annotation.JsonProperty;

public record MedicalRecord(
        @JsonProperty("medical_record_id") Long maHoSo,
        @JsonProperty("patient_id") Long maBenhNhan,
        @JsonProperty("patient_name") String patientName,
        @JsonProperty("status") String trangThai,
        @JsonProperty("assigned_doctor_id") Long assignedDoctorId,
        @JsonProperty("assigned_doctor_name") String assignedDoctorName,
        @JsonProperty("template_id") String templateId,
        @JsonProperty("created_at") String createdAt,
        @JsonProperty("instructions") String danDo
) {
}
