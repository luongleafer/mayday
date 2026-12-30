package mayday.dto;

import com.fasterxml.jackson.annotation.JsonProperty;

public record MedicalRecordListItem(
        @JsonProperty("medical_record_id") Long medicalRecordId,
        @JsonProperty("patient_id") Long patientId,
        @JsonProperty("patient_name") String patientName,
        @JsonProperty("status") String status,
        @JsonProperty("assigned_doctor_id") Long assignedDoctorId,
        @JsonProperty("assigned_doctor_name") String assignedDoctorName,
        @JsonProperty("template_id") String templateId,
        @JsonProperty("created_at") String createdAt
) {
}
