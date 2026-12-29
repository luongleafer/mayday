package mayday.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import mayday.dto.responses.PatientVisitResponse;

import java.util.List;

public record MedicalRecordDetail(
        @JsonProperty("medical_record_id") Long medicalRecordId,
        @JsonProperty("patient_id") Long patientId,
        @JsonProperty("patient_name") String patientName,
        @JsonProperty("status") String status,
        @JsonProperty("assigned_doctor_id") Long assignedDoctorId,
        @JsonProperty("assigned_doctor_name") String assignedDoctorName,
        @JsonProperty("created_by") Long createdBy,
        @JsonProperty("template_id") String templateId,
        @JsonProperty("instructions") String instructions,
        @JsonProperty("completed_at") String completedAt,
        @JsonProperty("created_at") String createdAt,
        @JsonProperty("updated_at") String updatedAt,
        @JsonProperty("sessions") List<PatientVisitResponse> sessions
) {
}
