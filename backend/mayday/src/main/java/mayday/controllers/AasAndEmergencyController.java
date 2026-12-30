package mayday.controllers;

import lombok.RequiredArgsConstructor;
import mayday.dto.responses.ApiResponse;
import mayday.services.AasAndEmergencyService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.Map;

@RestController
@RequestMapping({"/api/v1", "/api"})
@RequiredArgsConstructor
public class AasAndEmergencyController {

    private final AasAndEmergencyService service;

    @PostMapping("/aas-diary")
    public ResponseEntity<ApiResponse<Map<String, Object>>> recordAasDiary(
            @RequestBody Map<String, Object> body,
            Authentication authentication
    ) {
        Long patientId = Long.parseLong(authentication.getName());
        Long recordId = toLong(body.get("medical_record_id"));
        LocalDate trackingDate = body.get("tracking_date") == null
                ? null : LocalDate.parse(String.valueOf(body.get("tracking_date")).strip());
        boolean hasSwelling = Boolean.TRUE.equals(body.get("has_swelling_episode"));
        String onsetTime = body.get("onset_time") == null ? null : String.valueOf(body.get("onset_time"));
        Short discomfort = toShort(body.get("discomfort_score"));
        Short activityLimit = toShort(body.get("activity_limit_score"));
        Short appearanceImpact = toShort(body.get("appearance_impact_score"));
        Short overallSeverity = toShort(body.get("overall_severity_score"));

        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.ok(
                service.recordAasDiary(patientId, recordId, trackingDate, hasSwelling, onsetTime,
                        discomfort, activityLimit, appearanceImpact, overallSeverity)
        ));
    }

    @PostMapping("/emergency/red-flag-screening")
    public ResponseEntity<ApiResponse<Map<String, Object>>> recordRedFlagScreening(
            @RequestBody Map<String, Object> body,
            Authentication authentication
    ) {
        Long patientId = null;
        if (authentication != null && authentication.getName() != null) {
            try {
                patientId = Long.parseLong(authentication.getName());
            } catch (NumberFormatException ignored) {
            }
        }
        if (patientId == null) {
            patientId = toLong(body.get("patient_id"));
        }

        boolean dyspnea = Boolean.TRUE.equals(body.get("dyspnea_or_throat_tightness"));
        boolean dizziness = Boolean.TRUE.equals(body.get("dizziness_chest_pain_syncope"));
        boolean swelling = Boolean.TRUE.equals(body.get("lip_tongue_throat_swelling"));
        boolean abdominal = Boolean.TRUE.equals(body.get("abdominal_pain_persistent_vomiting"));
        Boolean confirmCall = body.get("confirm_emergency_call") == null
                ? null : Boolean.valueOf(String.valueOf(body.get("confirm_emergency_call")));
        boolean pressedCall = Boolean.TRUE.equals(body.get("pressed_emergency_call"));
        String phone = body.get("emergency_phone") == null ? null : String.valueOf(body.get("emergency_phone"));

        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.ok(
                service.recordRedFlagScreening(patientId, dyspnea, dizziness, swelling, abdominal,
                        confirmCall, pressedCall, phone)
        ));
    }

    private Long toLong(Object val) {
        if (val == null) return null;
        String s = String.valueOf(val).strip();
        return s.isEmpty() ? null : Long.parseLong(s);
    }

    private Short toShort(Object val) {
        if (val == null) return null;
        String s = String.valueOf(val).strip();
        return s.isEmpty() ? null : Short.parseShort(s);
    }
}
