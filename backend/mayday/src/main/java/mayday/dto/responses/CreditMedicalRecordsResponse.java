package mayday.dto.responses;

import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.annotation.Nonnull;
import jakarta.persistence.JoinColumn;
import mayday.entities.phienkham.PhienKham;

import java.time.OffsetDateTime;

public record CreditMedicalRecordsResponse(
        @JsonProperty("medical_record_id") Long maHoSo,
        @JsonProperty("status") String trangThai,
        @JsonProperty("patient_id") Long maBenhNhan,
        @JsonProperty("assigned_doctor_id") Long maBacSi,
        @JsonProperty("created_by") Long maNguoiTao,
        @JsonProperty("instructions") String chiDan,
        @JsonProperty("completed_at") String thoiDiemHoanTat
) {
    public CreditMedicalRecordsResponse(@Nonnull PhienKham phienKham) {
        this(phienKham.getHoSoBenhAn().getMaHoSo(),
             phienKham.getHoSoBenhAn().getTrangThai(),
             phienKham.getHoSoBenhAn().getMaBenhNhan(),
             phienKham.getMaBacSi(),
             phienKham.getHoSoBenhAn().getMaNguoiTao(),
             phienKham.getDanDo(),
             OffsetDateTime.now().toString()
        );
    }
}