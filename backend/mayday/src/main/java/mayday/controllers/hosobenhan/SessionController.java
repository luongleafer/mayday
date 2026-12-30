package mayday.controllers.hosobenhan;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Positive;
import lombok.RequiredArgsConstructor;
import mayday.dto.requests.CreateSessionRequest;
import mayday.dto.requests.FinishSessionRequest;
import mayday.dto.requests.MedicalRecordAnswersRequest;
import mayday.dto.responses.ApiResponse;
import mayday.dto.responses.CreateSessionResponse;
import mayday.dto.responses.FinishSessionResponse;
import mayday.dto.responses.MedicalRecordsAnswersResponse;
import mayday.services.hosobenhan.MedicalRecordManagementService;
import mayday.services.hosobenhan.SessionService;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;
import tools.jackson.databind.JsonNode;

@RestController
@RequiredArgsConstructor
public class SessionController {


    private final SessionService sessionService;

    private final MedicalRecordManagementService medicalRecordManagementService;

    @PostMapping({"/api/medical-records/{id}/session", "/api/v1/medical_records/{id}/sessions"})
    public ApiResponse<CreateSessionResponse> createSession(@PathVariable("id") Long medicalRecordId,
                                                            Authentication authentication,
                                                            @Valid @RequestBody CreateSessionRequest request
    ) {
        return ApiResponse.ok(sessionService.createSession(medicalRecordId, request, Long.parseLong(authentication.getName())));


    }

    @GetMapping("/api/v1/sessions/{id}/answers")
    public ApiResponse<MedicalRecordsAnswersResponse> getAnswers(@PathVariable Long id, Authentication authentication) {
        return ApiResponse.ok(medicalRecordManagementService.getSessionAnswers(id,
                Long.parseLong(authentication.getName())));
    }

    @PutMapping("/api/v1/sessions/{id}/answers")
    public ApiResponse<Integer> updateAnswers(@PathVariable Long id, @RequestBody JsonNode body,
                                              Authentication authentication) {
        return ApiResponse.ok(medicalRecordManagementService.updateSessionAnswers(id,
                MedicalRecordAnswersRequest.from(body), Long.parseLong(authentication.getName())));
    }

    @PostMapping({"/api/sessions/{id}/finish", "/api/v1/sessions/{id}/finish"})
    public ApiResponse<FinishSessionResponse> finishSession(
            @PathVariable("id") @Positive Long sessionId,
            Authentication authentication,
            @RequestBody(required = false) FinishSessionRequest request
    ) {
        return ApiResponse.ok(sessionService.finishSession(sessionId, request, Long.parseLong(authentication.getName())));
    }

    @PutMapping("/api/v1/sessions/{id}/follow-up")
    public ApiResponse<java.util.Map<String, String>> updateFollowUpDate(
            @PathVariable Long id,
            @RequestBody JsonNode body,
            Authentication authentication) {
        String rawDate = body != null && body.hasNonNull("follow_up_date")
                ? body.get("follow_up_date").asString()
                : (body != null && body.hasNonNull("ngay_hen_tai_kham") ? body.get("ngay_hen_tai_kham").asString() : null);
        java.time.LocalDate followUpDate = rawDate == null ? null : java.time.LocalDate.parse(rawDate.strip());
        java.time.LocalDate saved = sessionService.updateFollowUpDate(id, followUpDate, Long.parseLong(authentication.getName()));
        return ApiResponse.ok(java.util.Map.of("follow_up_date", saved.toString()));
    }
}
