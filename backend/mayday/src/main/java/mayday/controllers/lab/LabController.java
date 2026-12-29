package mayday.controllers.lab;

import lombok.RequiredArgsConstructor;
import mayday.dto.requests.CreateLabRequestDto;
import mayday.dto.responses.ApiResponse;
import mayday.dto.responses.CreateLabResponseDto;
import mayday.dto.responses.LabResultsResponseDto;
import mayday.services.lab.LabService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping({"/api/v1", "/api"})
@RequiredArgsConstructor
public class LabController {

    private final LabService labService;

    // lab00: get_lab_catalog
    @GetMapping({"/labs", "/labs/"})
    public ResponseEntity<ApiResponse<List<Map<String, String>>>> getLabCatalog() {
        return ResponseEntity.ok(ApiResponse.ok(labService.getLabCatalog()));
    }

    // lab01: create_lab_request
    @PostMapping({"/lab-requests", "/lab-requests/"})
    public ResponseEntity<ApiResponse<CreateLabResponseDto.LabRequestData>> createLabRequest(
            @RequestBody CreateLabRequestDto request,
            Authentication user
    ) {
        CreateLabResponseDto response = labService.createLabRequest(request, user);
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.ok(response.getData()));
    }

    // lab02: get_lab_results
    @GetMapping({"/lab-results/{recordId}", "/lab-results/{recordId}/"})
    public ResponseEntity<ApiResponse<List<LabResultsResponseDto.LabRequestDetailData>>> getLabResults(
            @PathVariable("recordId") Long recordId,
            Authentication user
    ) {
        LabResultsResponseDto response = labService.getLabResults(recordId, user);
        return ResponseEntity.ok(ApiResponse.ok(response.getData()));
    }
}
