package mayday.controllers.hosobenhan;

import jakarta.validation.Valid;
import mayday.dto.requests.CreateCustomMedicalRecordRequestDto;
import mayday.dto.responses.ApiResponse;
import mayday.dto.responses.ApiResponseEnum;
import mayday.dto.requests.CreditMedicalRecordsRequestBody;
import mayday.dto.requests.MedicalRecordAnswersRequest;
import mayday.dto.responses.CreateMedicalRecordResponseDto;
import mayday.dto.responses.MedicalRecordsAnswersResponse;
import mayday.dto.responses.CreditMedicalRecordsResponse;
import mayday.dto.responses.SetAcceptMedicalRecordsResponse;
import mayday.exceptions.api.ApiException;
import mayday.services.hosobenhan.MedicalRecordManagementService;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import tools.jackson.databind.JsonNode;


@RestController
@RequestMapping({"/api/v1/medical_records", "/api/medical_records"})
public class MedicalRecordManagementController {

    private final MedicalRecordManagementService medicalRecordManagementService;

    public MedicalRecordManagementController(MedicalRecordManagementService service) {
        medicalRecordManagementService = service;
    }

    @PostMapping("/custom")
    ApiResponse<CreateMedicalRecordResponseDto.MedicalRecordData> createCustomMedicalRecord(
            @Valid @RequestBody CreateCustomMedicalRecordRequestDto body,
            Authentication authentication
    ) {
        Long doctorId = resolveDoctorId(authentication);
        return ApiResponse.ok(medicalRecordManagementService.createCustomMedicalRecord(body, doctorId));
    }

    // medrec07
    @PostMapping("/{id}/accept")
    ApiResponse<SetAcceptMedicalRecordsResponse> setAcceptMedicalRecords(@PathVariable Long id, Authentication authentication) {
        Long doctorId = Long.parseLong(authentication.getName());
        return ApiResponse.ok(medicalRecordManagementService.setAcceptMedicalRecords(id, doctorId));
    }

    //medrec11
    @PutMapping("/{id}")
    ApiResponse<CreditMedicalRecordsResponse> creditMedicalRecords(@PathVariable Long id, @RequestBody CreditMedicalRecordsRequestBody body, Authentication authentication) {
        Long doctorId = Long.parseLong(authentication.getName());
        return ApiResponse.ok(medicalRecordManagementService.creditMedicalRecords(
                id, body.trangThai(), body.danDo(), body.ngayHenTaiKham(), doctorId));
    }

    @PostMapping("/{id}/confirm-classification")
    ApiResponse<Void> confirmClassification(
            @PathVariable Long id,
            @RequestBody(required = false) java.util.Map<String, String> body,
            Authentication authentication) {
        Long doctorId = Long.parseLong(authentication.getName());
        String recordType = body != null ? body.get("record_type") : null;
        medicalRecordManagementService.confirmClassification(id, recordType, doctorId);
        return ApiResponse.ok(null);
    }

    //medrec14
    @DeleteMapping("/{id}")
    ApiResponse<Void> deleteMedicalRecords(
            @PathVariable Long id,
            @RequestParam(name = "reason", required = false) String reason,
            Authentication authentication) {
        return medicalRecordManagementService.deleteMedicalRecord(id, reason, authentication);
    }

    //medrec08
    @GetMapping("/{id}/answers")
    ApiResponse<MedicalRecordsAnswersResponse> getMedicalRecordsAnswers(@PathVariable Long id, Authentication authentication) {
        return ApiResponse.ok(medicalRecordManagementService.getMedicalRecordsAnswers(id, authentication));
    }

    @PutMapping("/{id}/answers")
    ApiResponse<Integer> updateMedicalRecordsAnswers(@PathVariable Long id, @RequestBody JsonNode body, Authentication authentication) {
        return ApiResponse.ok(medicalRecordManagementService.updateMedicalRecordsAnswers(
                id, MedicalRecordAnswersRequest.from(body), authentication));
    }

    private Long resolveDoctorId(Authentication authentication) {
        try {
            long doctorId = Long.parseLong(authentication.getName());
            if (doctorId > 0) {
                return doctorId;
            }
        } catch (NumberFormatException ignored) {
            // Only numeric person IDs can act as doctors.
        }
        throw new ApiException(HttpStatus.UNAUTHORIZED, ApiResponseEnum.INVALID_TOKEN, null);
    }

    @PostMapping("/{id}/answers/submit")
    ApiResponse<Long> submitPreVisitForm(@PathVariable Long id, Authentication authentication) {
        return ApiResponse.ok(medicalRecordManagementService.submitPreVisitForm(id, authentication));
    }
}
