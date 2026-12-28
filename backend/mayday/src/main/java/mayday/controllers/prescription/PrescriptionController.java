package mayday.controllers.prescription;

import lombok.RequiredArgsConstructor;
import mayday.dto.requests.CreatePrescriptionRequestDto;
import mayday.dto.responses.ApiResponse;
import mayday.dto.responses.CreatePrescriptionResponseDto;
import mayday.services.prescription.PrescriptionService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping({"/api/v1/prescriptions", "/api/prescriptions"})
@RequiredArgsConstructor
public class PrescriptionController {

    private final PrescriptionService prescriptionService;

    // rx01: create_prescription
    @PostMapping({"", "/"})
    public ResponseEntity<ApiResponse<CreatePrescriptionResponseDto.PrescriptionData>> createPrescription(
            @RequestBody CreatePrescriptionRequestDto request,
            Authentication user
    ) {
        CreatePrescriptionResponseDto response = prescriptionService.createPrescription(request, user);
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.ok(response.getData()));
    }
}
