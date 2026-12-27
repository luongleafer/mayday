package mayday.controllers;

import jakarta.validation.Valid;
import mayday.dto.requests.CreateQuestionRequest;
import mayday.dto.responses.ApiResponse;
import mayday.dto.responses.CreateQuestionResponse;
import mayday.services.phieukhamdong.CauHoiService;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class CauHoiController {

    private final CauHoiService cauHoiService;

    public CauHoiController(CauHoiService cauHoiService) {
        this.cauHoiService = cauHoiService;
    }

    @PostMapping("/api/templates/sections/{sectionId}/questions")
    public ApiResponse<CreateQuestionResponse> createQuestion(
            @PathVariable Long sectionId,
            @Valid @RequestBody CreateQuestionRequest request,
            Authentication authentication
    ) {
        Long doctorId = Long.parseLong(authentication.getName());
        return ApiResponse.ok(cauHoiService.createQuestion(sectionId, request, doctorId));
    }
}
