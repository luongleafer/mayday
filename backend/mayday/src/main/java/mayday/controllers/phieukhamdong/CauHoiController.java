package mayday.controllers.phieukhamdong;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Positive;
import mayday.dto.requests.CreateQuestionRequest;
import mayday.dto.requests.EditQuestionRequest;
import mayday.dto.responses.ApiResponse;
import mayday.dto.responses.CreateQuestionResponse;
import mayday.services.phieukhamdong.CauHoiService;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping({"/api/templates", "/api/v1/templates"})
public class CauHoiController {

    private final CauHoiService cauHoiService;

    public CauHoiController(CauHoiService cauHoiService) {
        this.cauHoiService = cauHoiService;
    }

    @PostMapping("/sections/{sectionId}/questions")
    public ApiResponse<CreateQuestionResponse> createQuestion(
            @PathVariable @Positive Long sectionId,
            @Valid @RequestBody CreateQuestionRequest request,
            Authentication authentication
    ) {
        Long doctorId = Long.parseLong(authentication.getName());
        return ApiResponse.ok(cauHoiService.createQuestion(sectionId, request, doctorId));
    }

    @PutMapping("/questions/{questionId}")
    public ApiResponse<CreateQuestionResponse> editQuestion(
            @PathVariable @Positive Long questionId,
            @Valid @RequestBody EditQuestionRequest request,
            Authentication authentication
    ) {
        Long doctorId = Long.parseLong(authentication.getName());
        return ApiResponse.ok(cauHoiService.editQuestion(questionId, request, doctorId));
    }

    @DeleteMapping("/questions/{questionId}")
    public ApiResponse<Void> deleteQuestion(
            @PathVariable @Positive Long questionId,
            Authentication authentication
    ) {
        Long doctorId = Long.parseLong(authentication.getName());
        cauHoiService.deleteQuestion(questionId, doctorId);
        return ApiResponse.ok(null);
    }
}
