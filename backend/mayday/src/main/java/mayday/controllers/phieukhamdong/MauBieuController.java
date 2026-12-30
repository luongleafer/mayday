package mayday.controllers.phieukhamdong;

import com.google.protobuf.Api;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Positive;
import mayday.dto.requests.CreateNewVersionRequest;
import mayday.dto.requests.CreateTemplateRequest;
import mayday.dto.requests.EditTemplateRequest;
import mayday.dto.responses.ApiResponse;
import mayday.dto.responses.CreateTemplateResponse;
import mayday.dto.responses.EditTemplateResponse;
import mayday.dto.responses.TemplateDetailResponse;
import mayday.dto.responses.TemplateListResponse;
import mayday.dto.responses.TemplateVersionInfoResponse;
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
        return ApiResponse.ok(mauBieuService.createTemplate(request, doctorId, hasAdminRole(authentication)));
    }

    @GetMapping("/all")
    public ApiResponse<TemplateListResponse> getAllTemplates(
            @RequestParam(name = "page", defaultValue = "0") int page,
            @RequestParam(name = "limit", defaultValue = "20") int limit,
            @RequestParam(name = "is_active", required = false) String isActive,
            @RequestParam(name = "pham_vi_chia_se", required = false) String phamViChiaSe,
            @RequestParam(name = "usable_only", required = false, defaultValue = "false") boolean usableOnly,
            Authentication authentication
    ) {
        Long viewerId = null;
        if (authentication != null) {
            try {
                viewerId = Long.parseLong(authentication.getName());
            } catch (NumberFormatException ignored) {
                viewerId = null;
            }
        }
        return ApiResponse.ok(
                mauBieuService.getAllTemplates(
                        PageRequest.of(page, limit),
                        isActive,
                        phamViChiaSe,
                        usableOnly,
                        viewerId,
                        hasAdminRole(authentication)
                )
        );
    }

    @PostMapping("/{id}/new-version")
    public ApiResponse<CreateTemplateResponse> createNewVersion(
            @PathVariable @Positive Long id,
            @RequestBody(required = false) CreateNewVersionRequest request,
            Authentication authentication) {
        Long doctorId = Long.parseLong(authentication.getName());
        return ApiResponse.ok(mauBieuService.createNewVersion(id, request, doctorId, hasAdminRole(authentication)));
    }

    @GetMapping("/{id}/next-version")
    public ApiResponse<TemplateVersionInfoResponse> getNextVersionInfo(@PathVariable @Positive Long id,
                                                                        Authentication authentication) {
        Long doctorId = Long.parseLong(authentication.getName());
        return ApiResponse.ok(mauBieuService.getNextVersionInfo(id, doctorId));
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
                mauBieuService.editTemplate(id, request, doctorId, hasAdminRole(authentication))
        );
    }

    private boolean hasAdminRole(Authentication authentication) {
        return authentication != null && authentication.getAuthorities().stream()
                .anyMatch(authority -> "ROLE_ADMIN".equalsIgnoreCase(authority.getAuthority()));
    }

    @DeleteMapping("/{id}")
    public ApiResponse<Void> deleteTemplate(@PathVariable @Positive Long id, Authentication authentication) {
        Long doctorId = Long.parseLong(authentication.getName());
        mauBieuService.deleteTemplate(id, doctorId, hasAdminRole(authentication));
        return ApiResponse.ok(null);
    }

    @PostMapping("/{id}/publish")
    public ApiResponse<Void> publishTemplate(@PathVariable @Positive Long id, Authentication authentication) {
        mauBieuService.publishTemplate(id, Long.parseLong(authentication.getName()), hasAdminRole(authentication));
        return ApiResponse.ok(null);
    }


}
