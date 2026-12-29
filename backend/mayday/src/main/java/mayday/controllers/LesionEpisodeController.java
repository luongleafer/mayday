package mayday.controllers;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import mayday.dto.requests.CreateLesionEpisodeRequestDto;
import mayday.dto.requests.EditLesionEpisodeRequestDto;
import mayday.dto.responses.ApiResponse;
import mayday.dto.responses.CreateLesionEpisodeResponseDto;
import mayday.dto.responses.LesionEligibleRecordDto;
import mayday.dto.responses.LesionEpisodeItemDto;
import mayday.services.LesionEpisodeService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping({"/api/v1/lesion-episodes", "/api/lesion-episodes"})
@RequiredArgsConstructor
public class LesionEpisodeController {

    private final LesionEpisodeService lesionEpisodeService;

    @PostMapping
    public ResponseEntity<ApiResponse<CreateLesionEpisodeResponseDto>> createLesionEpisode(
            @Valid @RequestBody CreateLesionEpisodeRequestDto request,
            Authentication authentication
    ) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(lesionEpisodeService.createLesionEpisode(request, authentication));
    }

    @GetMapping("/my")
    public ResponseEntity<ApiResponse<List<LesionEpisodeItemDto>>> getMyLesionEpisodes(
            @RequestParam(name = "medical_record_id", required = false) String medicalRecordId,
            Authentication authentication
    ) {
        return ResponseEntity.ok(lesionEpisodeService.getMyLesionEpisodes(medicalRecordId, authentication));
    }

    @GetMapping("/eligible-records")
    public ApiResponse<List<LesionEligibleRecordDto>> getEligibleRecords(Authentication authentication) {
        return lesionEpisodeService.getEligibleRecords(authentication);
    }

    @GetMapping("/records/{recordId}")
    public ApiResponse<List<LesionEpisodeItemDto>> getRecordLesionEpisodes(
            @PathVariable("recordId") String recordId, Authentication authentication
    ) {
        return lesionEpisodeService.getRecordLesionEpisodes(recordId, authentication);
    }

    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<LesionEpisodeItemDto>> getLesionEpisode(
            @PathVariable("id") String episodeId,
            Authentication authentication
    ) {
        return ResponseEntity.ok(lesionEpisodeService.getLesionEpisode(episodeId, authentication));
    }

    @PatchMapping("/{id}")
    public ResponseEntity<ApiResponse<LesionEpisodeItemDto>> editLesionEpisode(
            @PathVariable("id") String episodeId,
            @Valid @RequestBody EditLesionEpisodeRequestDto request,
            Authentication authentication
    ) {
        return ResponseEntity.ok(
                lesionEpisodeService.editLesionEpisode(episodeId, request, authentication));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<ApiResponse<Map<String, Object>>> deleteLesionEpisode(
            @PathVariable("id") String episodeId,
            Authentication authentication
    ) {
        return ResponseEntity.ok(lesionEpisodeService.deleteLesionEpisode(episodeId, authentication));
    }
}
