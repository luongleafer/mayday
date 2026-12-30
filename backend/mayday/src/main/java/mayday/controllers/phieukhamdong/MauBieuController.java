package mayday.controllers.phieukhamdong;

import com.google.protobuf.Api;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Positive;
import mayday.dto.requests.CreateTemplateRequest;
import mayday.dto.requests.EditTemplateRequest;
import mayday.dto.responses.ApiResponse;
import mayday.dto.responses.CreateTemplateResponse;
import mayday.dto.responses.EditTemplateResponse;
import mayday.dto.responses.TemplateDetailResponse;
import mayday.dto.responses.TemplateListResponse;
import mayday.services.phieukhamdong.MauBieuService;
import org.springframework.data.domain.PageRequest;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

@RestController
@ResponseBody
@RequestMapping({"/api/templates", "/api/v1/templates"})
public class MauBieuController {

    private final MauBieuService mauBieuService;

    public MauBieuController(MauBieuService mauBieuService) {
        this.mauBieuService = mauBieuService;
    }

    @PostMapping
    public ApiResponse<CreateTemplateResponse> createTemplate(
            @Valid @RequestBody CreateTemplateRequest request,
            Authentication authentication) {
        Long doctorId = Long.parseLong(authentication.getName());
        return ApiResponse.ok(mauBieuService.createTemplate(request, doctorId));
    }

    @GetMapping("/all")
    public ApiResponse<TemplateListResponse> getAllTemplates(
            @RequestParam(name = "page", defaultValue = "0") int page,
            @RequestParam(name = "limit", defaultValue = "20") int limit,
            @RequestParam(name = "is_active", required = false) String isActive
    ) {
        return ApiResponse.ok(
                mauBieuService.getAllTemplates(
                        PageRequest.of(page, limit),
                        isActive
                )
        );
    }

    @GetMapping("/{id}")
    public ApiResponse<TemplateDetailResponse> getTemplateDetail(@PathVariable @Positive Long id,
                                                                 Authentication authentication) {
        return ApiResponse.ok(mauBieuService.getTemplateDetail(id, authentication));
    }

    @PutMapping("/{id}")
    public ApiResponse<EditTemplateResponse> editTemplate(
            @PathVariable @Positive Long id,
            Authentication authentication,
            @Valid @RequestBody EditTemplateRequest request
    ) {
        Long doctorId = Long.parseLong(authentication.getName());
        return ApiResponse.ok(
                mauBieuService.editTemplate(id, request, doctorId)
        );
    }

    @DeleteMapping("/{id}")
    public ApiResponse<Void> deleteTemplate(@PathVariable @Positive Long id, Authentication authentication) {
        Long doctorId = Long.parseLong(authentication.getName());
        mauBieuService.deleteTemplate(id, doctorId);
        return ApiResponse.ok(null);
    }

    @PostMapping("/{id}/publish")
    public ApiResponse<Void> publishTemplate(@PathVariable @Positive Long id, Authentication authentication) {
        mauBieuService.publishTemplate(id, Long.parseLong(authentication.getName()));
        return ApiResponse.ok(null);
    }


}
