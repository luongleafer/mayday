package mayday.controllers.hosobenhan;

import jakarta.validation.Valid;
import mayday.dto.requests.CreateSessionRequest;
import mayday.dto.responses.ApiResponse;
import mayday.dto.responses.CreateSessionResponse;
import mayday.services.hosobenhan.SessionService;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import java.util.List;
import java.util.Map;

@RestController
public class SessionController {


    private final SessionService sessionService;

    public SessionController(SessionService sessionService) {
        this.sessionService = sessionService;
    }

    @GetMapping({"/api/v1/medical_records/{id}/session-templates", "/api/medical_records/{id}/session-templates"})
    public ApiResponse<List<Map<String, Object>>> availableTemplates(@PathVariable Long id, Authentication authentication,
            @RequestParam(defaultValue = "1") int page, @RequestParam(defaultValue = "100") int limit) {
        return ApiResponse.ok(sessionService.availableTemplates(id, Long.parseLong(authentication.getName()), page, limit));
    }

    @PostMapping({"/api/medical-records/{id}/session", "/api/v1/medical_records/{id}/sessions", "/api/medical_records/{id}/sessions"})
    public ApiResponse<CreateSessionResponse> createSession(@PathVariable("id") Long medicalRecordId,
                                                            Authentication authentication,
                                                            @Valid @RequestBody CreateSessionRequest request
    ) {
        return ApiResponse.ok(sessionService.createSession(medicalRecordId, request, Long.parseLong(authentication.getName())));


    }
}
