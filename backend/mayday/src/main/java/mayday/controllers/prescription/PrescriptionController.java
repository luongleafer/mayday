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

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping({"/api/v1", "/api"})
@RequiredArgsConstructor
public class PrescriptionController {

    private final PrescriptionService prescriptionService;

    // rx00: get_medicine_catalog
    @GetMapping({"/medicines", "/medicines/"})
    public ResponseEntity<ApiResponse<List<Map<String, String>>>> getMedicineCatalog() {
        return ResponseEntity.ok(ApiResponse.ok(prescriptionService.getMedicineCatalog()));
    }

    // rx01: create_prescription
    @PostMapping({"/prescriptions", "/prescriptions/"})
    public ResponseEntity<ApiResponse<CreatePrescriptionResponseDto.PrescriptionData>> createPrescription(
            @RequestBody CreatePrescriptionRequestDto request,
            Authentication user
    ) {
        CreatePrescriptionResponseDto response = prescriptionService.createPrescription(request, user);
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.ok(response.getData()));
    }
}
