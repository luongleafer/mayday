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

    @PutMapping("/prescriptions/{id}")
    public ResponseEntity<ApiResponse<CreatePrescriptionResponseDto.PrescriptionData>> updatePrescription(
            @PathVariable("id") Long prescriptionId,
            @RequestBody CreatePrescriptionRequestDto request,
            Authentication user
    ) {
        CreatePrescriptionResponseDto response = prescriptionService.updatePrescription(prescriptionId, request, user);
        return ResponseEntity.ok(ApiResponse.ok(response.getData()));
    }

    @DeleteMapping("/prescriptions/{id}")
    public ResponseEntity<ApiResponse<Void>> deletePrescription(
            @PathVariable("id") Long prescriptionId,
            Authentication user
    ) {
        prescriptionService.deletePrescription(prescriptionId, user);
        return ResponseEntity.ok(ApiResponse.ok(null));
    }

    @PostMapping("/prescriptions/{id}/stop-instructions")
    public ResponseEntity<ApiResponse<Map<String, Object>>> createStopMedicationInstruction(
            @PathVariable("id") Long prescriptionId,
            @RequestBody Map<String, Object> body,
            Authentication user
    ) {
        String medicine = body.get("medicine_to_stop") == null ? null : String.valueOf(body.get("medicine_to_stop"));
        java.time.LocalDate stopDate = body.get("stop_from_date") == null
                ? null : java.time.LocalDate.parse(String.valueOf(body.get("stop_from_date")).strip());
        Integer days = body.get("stop_duration_days") == null
                ? null : Integer.parseInt(String.valueOf(body.get("stop_duration_days")).strip());
        String purpose = body.get("purpose") == null ? null : String.valueOf(body.get("purpose"));
        String otherDetail = body.get("other_purpose_detail") == null ? null : String.valueOf(body.get("other_purpose_detail"));
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.ok(
                prescriptionService.createStopMedicationInstruction(
                        prescriptionId, medicine, stopDate, days, purpose, otherDetail, user)
        ));
    }
}
