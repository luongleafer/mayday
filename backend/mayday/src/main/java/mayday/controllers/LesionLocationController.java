package mayday.controllers;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import mayday.dto.requests.CreateLesionLocationRequestDto;
import mayday.dto.requests.EditLesionLocationRequestDto;
import mayday.dto.responses.ApiResponse;
import mayday.dto.responses.CreateLesionLocationResponseDto;
import mayday.dto.responses.LesionLocationItemDto;
import mayday.services.LesionLocationService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping({"/api/v1/lesion-locations", "/api/lesion-locations"})
@RequiredArgsConstructor
public class LesionLocationController {

    private final LesionLocationService lesionLocationService;

    @PostMapping
    public ResponseEntity<ApiResponse<CreateLesionLocationResponseDto>> createLesionLocation(
            @Valid @RequestBody CreateLesionLocationRequestDto request,
            Authentication authentication
    ) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(lesionLocationService.createLesionLocation(request, authentication));
    }

    @GetMapping("/episode/{episode_id}")
    public ResponseEntity<ApiResponse<List<LesionLocationItemDto>>> getLesionLocationsByEpisode(
            @PathVariable("episode_id") String episodeId,
            Authentication authentication
    ) {
        return ResponseEntity.ok(
                lesionLocationService.getLesionLocationsByEpisode(episodeId, authentication));
    }

    @PatchMapping("/{id}")
    public ResponseEntity<ApiResponse<LesionLocationItemDto>> editLesionLocation(
            @PathVariable("id") String locationId,
            @Valid @RequestBody EditLesionLocationRequestDto request,
            Authentication authentication
    ) {
        return ResponseEntity.ok(lesionLocationService.editLesionLocation(
                locationId, request, authentication));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<ApiResponse<Map<String, Object>>> deleteLesionLocation(
            @PathVariable("id") String locationId,
            Authentication authentication
    ) {
        return ResponseEntity.ok(lesionLocationService.deleteLesionLocation(
                locationId, authentication));
    }
}
