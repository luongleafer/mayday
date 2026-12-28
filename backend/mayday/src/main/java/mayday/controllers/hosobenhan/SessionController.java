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

@RestController
public class SessionController {


    private final SessionService sessionService;

    public SessionController(SessionService sessionService) {
        this.sessionService = sessionService;
    }

    @PostMapping("/api/medical-records/{id}/session")
    public ApiResponse<CreateSessionResponse> createSession(@PathVariable("id") Long medicalRecordId,
                                                            Authentication authentication,
                                                            @Valid @RequestBody CreateSessionRequest request
    ) {
        return ApiResponse.ok(sessionService.createSession(medicalRecordId, request, Long.parseLong(authentication.getName())));


    }
}
