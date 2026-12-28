package mayday.controllers.phieukhamdong;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Positive;
import mayday.dto.requests.CreateSectionRequest;
import mayday.dto.responses.ApiResponse;
import mayday.dto.responses.CreateSectionResponse;
import mayday.services.phieukhamdong.PhanMauService;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

@RestController
@ResponseBody
@RequestMapping({"/api/templates", "/api/v1/templates"})
public class PhanMauController {

    private final PhanMauService phanMauService;

    public PhanMauController(PhanMauService phanMauService) {
        this.phanMauService = phanMauService;
    }

    @PostMapping("/{templateId}/sections")
    public ApiResponse<CreateSectionResponse> setTemplateSection(
            @PathVariable @Positive Long templateId,
            @RequestBody @Valid CreateSectionRequest data,
            Authentication authentication
    ) {
        Long doctorId = Long.parseLong(authentication.getName());
        return ApiResponse.ok(phanMauService.createSection(templateId, data, doctorId));
    }

    @PutMapping("/sections/{sectionId}")
    public ApiResponse<CreateSectionResponse> editSection(
            @PathVariable Long sectionId,
            @RequestBody CreateSectionRequest data,
            Authentication authentication
    ) {
        Long doctorId = Long.parseLong(authentication.getName());
        return ApiResponse.ok(phanMauService.editSection(sectionId, data, doctorId));
    }

    @DeleteMapping("/sections/{sectionId}")
    public ApiResponse<Void> deleteSection(
            @PathVariable Long sectionId,
            Authentication authentication
    ) {
        Long doctorId = Long.parseLong(authentication.getName());
        phanMauService.deleteSection(sectionId, doctorId);
        return ApiResponse.ok(null);
    }
}
