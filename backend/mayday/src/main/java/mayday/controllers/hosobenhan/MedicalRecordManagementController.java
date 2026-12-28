package mayday.controllers.hosobenhan;

import mayday.dto.AnswerDTO;
import mayday.dto.responses.ApiResponse;
import mayday.dto.requests.CreditMedicalRecordsRequestBody;
import mayday.dto.responses.MedicalRecordsAnswersResponse;
import mayday.dto.responses.CreditMedicalRecordsResponse;
import mayday.dto.responses.SetAcceptMedicalRecordsResponse;
import mayday.entities.qa.Answer;
import mayday.services.hosobenhan.MedicalRecordManagementService;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;


@RestController
@RequestMapping({"/api/v1/medical_records", "/api/medical_records"})
public class MedicalRecordManagementController {

    private final MedicalRecordManagementService medicalRecordManagementService;

    public MedicalRecordManagementController(MedicalRecordManagementService service) {
        medicalRecordManagementService = service;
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
        return ApiResponse.ok(medicalRecordManagementService.creditMedicalRecords(id, body.trangThai(), body.danDo(), doctorId));
    }

    //medrec14
    @DeleteMapping("/{id}")
    ApiResponse<Void> deleteMedicalRecords(@PathVariable Long id) {
        return medicalRecordManagementService.deleteMedicalRecord(id);
    }

    //medrec08
    @GetMapping("/{id}/answers")
    ApiResponse<MedicalRecordsAnswersResponse> getMedicalRecordsAnswers(@PathVariable Long id, Authentication authentication) {
        Long viewerId = Long.parseLong(authentication.getName());
        return ApiResponse.ok(medicalRecordManagementService.getMedicalRecordsAnswers(id, viewerId));
    }

    @PutMapping("/{id}/answers")
    ApiResponse<Integer> updateMedicalRecordsAnswers(@PathVariable Long id, @RequestBody AnswerDTO answers, Authentication authentication) {
        Long viewerId = Long.parseLong(authentication.getName());
        return ApiResponse.ok(medicalRecordManagementService.updateMedicalRecordsAnswers(id, answers, viewerId));
    }
}
