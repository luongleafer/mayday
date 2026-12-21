package mayday.controllers;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Positive;
import mayday.dto.requests.CreateSectionRequest;
import mayday.dto.responses.ApiResponse;
import mayday.dto.responses.CreateSectionResponse;
import mayday.services.PhanMauService;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

@RestController
@ResponseBody
public class PhanMauController {

    private final PhanMauService phanMauService;

    public PhanMauController(PhanMauService phanMauService) {
        this.phanMauService = phanMauService;
    }

    @PostMapping("/api/templates/{templateId}/sections")
    public ApiResponse<CreateSectionResponse> setTemplateSection(
            @PathVariable @Positive Long templateId,
            @RequestBody @Valid CreateSectionRequest data,
            Authentication authentication
    ) {
        Long doctorId = Long.parseLong(authentication.getName());
        return ApiResponse.ok(phanMauService.createSection(doctorId, templateId, data));
    }

    @PutMapping("/api/templates/sections/{sectionId}")
    public ApiResponse<CreateSectionResponse> editSection(
            @PathVariable Long sectionId,
            @RequestBody CreateSectionRequest data,
            Authentication authentication
    ) {
        Long doctorId = Long.parseLong(authentication.getName());
        return ApiResponse.ok(phanMauService.editSection(doctorId, sectionId, data));
    }

    @DeleteMapping("/api/templates/sections/{sectionId}")
    public ApiResponse<Void> deleteSection(
            @PathVariable Long sectionId,
            Authentication authentication
    ) {
        Long doctorId = Long.parseLong(authentication.getName());
        phanMauService.deleteSection(doctorId, sectionId);
        return ApiResponse.ok(null);
    }
}
