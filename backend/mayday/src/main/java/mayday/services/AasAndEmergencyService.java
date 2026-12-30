package mayday.services;

import lombok.RequiredArgsConstructor;
import mayday.dto.responses.ApiResponseEnum;
import mayday.exceptions.api.ApiException;
import mayday.services.notifications.BusinessNotificationService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class AasAndEmergencyService {

    private static final ZoneId CLINIC_ZONE = ZoneId.of("Asia/Ho_Chi_Minh");

    private final JdbcTemplate jdbcTemplate;

    @Autowired(required = false)
    private BusinessNotificationService businessNotificationService;

    // 4.4.6: Bệnh nhân ghi nhận nhật ký AAS hằng ngày (bao gồm đợt sưng phù mạch)
    @Transactional
    @PreAuthorize("hasRole('patient')")
    public Map<String, Object> recordAasDiary(
            Long patientId,
            Long medicalRecordId,
            LocalDate trackingDate,
            boolean hasSwellingEpisode,
            String onsetTime,
            Short discomfortScore,
            Short activityLimitScore,
            Short appearanceImpactScore,
            Short overallSeverityScore
    ) {
        LocalDate effectiveDate = trackingDate != null ? trackingDate : LocalDate.now(CLINIC_ZONE);
        if (hasSwellingEpisode && (discomfortScore == null || activityLimitScore == null
                || appearanceImpactScore == null || overallSeverityScore == null)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, ApiResponseEnum.NOT_ENOUGH_PARAMETER,
                    "Khi có đợt sưng phù mạch cần nhập đủ 4 chỉ số điểm AAS.");
        }
        if (!hasSwellingEpisode) {
            discomfortScore = null;
            activityLimitScore = null;
            appearanceImpactScore = null;
            overallSeverityScore = null;
        }

        Long id = jdbcTemplate.queryForObject("""
                INSERT INTO public.nhatkyaashangngay
                    (ma_benh_nhan, ma_ho_so_man, ngay_theo_doi, co_dot_sung_phu, thoi_diem_xuat_hien,
                     muc_kho_chiu, han_che_hoat_dong, anh_huong_ngoai_hinh, do_nang_tong_the)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)
                RETURNING ma_nhat_ky_aas
                """, Long.class,
                patientId, medicalRecordId, effectiveDate, hasSwellingEpisode, onsetTime,
                discomfortScore, activityLimitScore, appearanceImpactScore, overallSeverityScore);

        int dailyScore = hasSwellingEpisode
                ? discomfortScore + activityLimitScore + appearanceImpactScore + overallSeverityScore
                : 0;

        if (hasSwellingEpisode && businessNotificationService != null) {
            businessNotificationService.onAasSwellingRecorded(patientId, medicalRecordId, effectiveDate, dailyScore);
        }

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("aas_diary_id", id);
        result.put("patient_id", patientId);
        result.put("tracking_date", effectiveDate.toString());
        result.put("has_swelling_episode", hasSwellingEpisode);
        result.put("daily_score", dailyScore);
        return result;
    }

    // 4.4.7: Bệnh nhân sàng lọc báo động đỏ có nguy cơ phản vệ hoặc nhấn nút gọi cấp cứu
    @Transactional
    public Map<String, Object> recordRedFlagScreening(
            Long patientId,
            boolean dyspneaOrThroatTightness,
            boolean dizzinessChestPainSyncope,
            boolean lipTongueThroatSwelling,
            boolean abdominalPainPersistentVomiting,
            Boolean confirmEmergencyCall,
            boolean pressedEmergencyCall,
            String emergencyPhone
    ) {
        boolean anaphylaxisRisk = dyspneaOrThroatTightness
                || dizzinessChestPainSyncope
                || lipTongueThroatSwelling
                || abdominalPainPersistentVomiting;

        if (anaphylaxisRisk && confirmEmergencyCall == null) {
            confirmEmergencyCall = pressedEmergencyCall;
        }
        if (!anaphylaxisRisk) {
            confirmEmergencyCall = null;
            pressedEmergencyCall = false;
            emergencyPhone = null;
        } else if (pressedEmergencyCall) {
            confirmEmergencyCall = Boolean.TRUE;
            if (emergencyPhone == null || emergencyPhone.isBlank()) {
                emergencyPhone = "115";
            }
        } else {
            emergencyPhone = null;
        }

        UUID sessionUuid = UUID.randomUUID();
        OffsetDateTime callTime = pressedEmergencyCall ? OffsetDateTime.now() : null;

        Long screeningId = jdbcTemplate.queryForObject("""
                INSERT INTO public.sanglocbaodongdo
                    (ma_phien_ung_dung, ma_benh_nhan, co_kho_tho_kho_khe_nghen_hong,
                     co_chong_mat_tuc_nguc_sap_ngat, co_sung_moi_luoi_co_hong,
                     co_dau_bung_non_lien_tuc, xac_nhan_muon_goi_cap_cuu,
                     da_nhan_nut_goi_cap_cuu, so_dien_thoai_cap_cuu, thoi_diem_nhan_nut_goi)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                RETURNING ma_luot_sang_loc
                """, Long.class,
                sessionUuid, patientId, dyspneaOrThroatTightness,
                dizzinessChestPainSyncope, lipTongueThroatSwelling,
                abdominalPainPersistentVomiting, confirmEmergencyCall,
                pressedEmergencyCall, emergencyPhone, callTime);

        if ((anaphylaxisRisk || pressedEmergencyCall) && businessNotificationService != null) {
            businessNotificationService.onRedFlagEmergency(patientId, screeningId, pressedEmergencyCall);
        }

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("screening_id", screeningId);
        result.put("anaphylaxis_risk", anaphylaxisRisk);
        result.put("pressed_emergency_call", pressedEmergencyCall);
        result.put("navigation", anaphylaxisRisk ? "NGUY_CO_PHAN_VE" : "CHUYEN_BUOC_1");
        return result;
    }
}
