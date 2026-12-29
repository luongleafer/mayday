package mayday.controllers.hosobenhan;

import mayday.dto.MedicalRecord;
import mayday.dto.MedicalRecordDetail;
import mayday.dto.MedicalRecordListItem;
import mayday.dto.MedicalRecordQuery;
import mayday.dto.MedicalRecordSummary;
import mayday.dto.responses.PatientVisitResponse;
import mayday.services.hosobenhan.MedicalRecordExtractionService;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import mayday.dto.responses.ApiResponse;
import mayday.dto.responses.PaginatedResponse;

import java.util.List;

@RestController
@RequestMapping({"/api/v1/medical_records", "/api/medical_records"})
public class MedicalRecordExtractionController {
    private final MedicalRecordExtractionService service;

    public MedicalRecordExtractionController(MedicalRecordExtractionService service) {
        this.service = service;
    }

    @GetMapping("/all")
    public ApiResponse<List<MedicalRecordListItem>> findAll(
            @RequestParam(required = false) String status,
            @RequestParam(name = "patient_id", required = false) Long patientId,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "20") int limit,
            Authentication user) {
        var query = new MedicalRecordQuery(status, patientId, page, limit);
        var items = service.findAll(query, user);
        return new PaginatedResponse<>(items, service.countRecords(query, user, true));
    }

    @GetMapping("/{id}")
    public ApiResponse<MedicalRecordDetail> findById(@PathVariable long id, Authentication user) {
        return ApiResponse.ok(service.findById(id, user));
    }

    @GetMapping("/{id}/summary")
    public ApiResponse<MedicalRecordSummary> summary(@PathVariable long id, Authentication user) {
        return ApiResponse.ok(service.summary(id, user));
    }

    @GetMapping("/patients/{id}/history")
    public ApiResponse<List<MedicalRecord>> history(
            @PathVariable long id,
            @RequestParam(required = false) String status,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "20") int limit,
            Authentication user) {
        var query = new MedicalRecordQuery(status, id, page, limit);
        var items = service.history(query, user);
        return new PaginatedResponse<>(items, service.countRecords(query, user, false));
    }

    @GetMapping("/patients/{id}/visits")
    public ApiResponse<List<PatientVisitResponse>> patientVisits(
            @PathVariable long id,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "20") int limit,
            Authentication user) {
        var items = service.patientVisits(id, page, limit, user);
        return new PaginatedResponse<>(items, service.countPatientVisits(id, user));
    }

    @GetMapping("/visits/{sessionId}")
    public ApiResponse<PatientVisitResponse> visitDetail(@PathVariable long sessionId, Authentication user) {
        return ApiResponse.ok(service.visitDetail(sessionId, user));
    }
}
