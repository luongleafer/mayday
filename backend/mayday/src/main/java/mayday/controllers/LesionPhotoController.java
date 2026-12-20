package mayday.controllers;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import mayday.dto.requests.CreateLesionPhotoRequestDto;
import mayday.dto.responses.ApiResponse;
import mayday.dto.responses.CreateLesionPhotoResponseDto;
import mayday.services.LesionPhotoService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/lesion-photos")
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
}
