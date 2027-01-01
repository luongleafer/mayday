package mayday.controllers;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import mayday.dto.requests.CreateLesionPhotoRequestDto;
import mayday.dto.requests.EditLesionPhotoMilestoneRequestDto;
import mayday.dto.requests.VoidLesionPhotoRequestDto;
import mayday.dto.responses.ApiResponse;
import mayday.dto.responses.CreateLesionPhotoResponseDto;
import mayday.dto.responses.LesionPhotoItemDto;
import mayday.services.LesionPhotoService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.bind.annotation.RequestParam;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping({"/api/v1/lesion-photos", "/api/lesion-photos"})
@RequiredArgsConstructor
public class LesionPhotoController {

    private final LesionPhotoService lesionPhotoService;

    @PostMapping
    public ResponseEntity<ApiResponse<CreateLesionPhotoResponseDto>> createLesionPhoto(
            @Valid @RequestBody CreateLesionPhotoRequestDto request,
            Authentication authentication
    ) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(lesionPhotoService.createLesionPhoto(request, authentication));
    }

    @GetMapping("/location/{location_id}")
    public ResponseEntity<ApiResponse<List<LesionPhotoItemDto>>> getLesionPhotosByLocation(
            @PathVariable("location_id") String locationId,
            Authentication authentication
    ) {
        return ResponseEntity.ok(lesionPhotoService.getLesionPhotosByLocation(locationId, authentication));
    }

    @PatchMapping("/{id}/milestone")
    public ResponseEntity<ApiResponse<CreateLesionPhotoResponseDto>> editLesionPhotoMilestone(
            @PathVariable("id") String photoId,
            @Valid @RequestBody EditLesionPhotoMilestoneRequestDto request,
            Authentication authentication
    ) {
        return ResponseEntity.ok(
                lesionPhotoService.editLesionPhotoMilestone(photoId, request, authentication));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<ApiResponse<Map<String, Object>>> deleteLesionPhoto(
            @PathVariable("id") String photoId,
            @RequestParam(value = "reason", required = false) String reason,
            Authentication authentication
    ) {
        return ResponseEntity.ok(lesionPhotoService.deleteLesionPhoto(photoId, reason, authentication));
    }

    @PostMapping("/{id}/void")
    public ResponseEntity<ApiResponse<Map<String, Object>>> voidLesionPhoto(
            @PathVariable("id") String photoId,
            @RequestBody(required = false) VoidLesionPhotoRequestDto request,
            Authentication authentication
    ) {
        return ResponseEntity.ok(lesionPhotoService.voidLesionPhoto(photoId, request, authentication));
    }
}
