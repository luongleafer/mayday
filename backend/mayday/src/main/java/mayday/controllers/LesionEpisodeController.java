package mayday.controllers;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import mayday.dto.requests.CreateLesionEpisodeRequestDto;
import mayday.dto.responses.ApiResponse;
import mayday.dto.responses.CreateLesionEpisodeResponseDto;
import mayday.services.LesionEpisodeService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/lesion-episodes")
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
}
