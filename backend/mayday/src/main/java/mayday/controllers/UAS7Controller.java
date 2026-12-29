package mayday.controllers;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import mayday.dto.UAS7CycleItemDto;
import mayday.dto.UAS7EligibilityData;
import mayday.dto.requests.UAS7CreateRequestDto;
import mayday.dto.requests.UAS7CycleCreateRequestDto;
import mayday.dto.responses.ApiResponse;
import mayday.dto.UAS7ScoreItemDto;
import mayday.services.UAS7Service;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping({"/api/v1/uas7-scores", "/api/uas7-scores"})
@RequiredArgsConstructor
public class UAS7Controller {

    private final UAS7Service uas7Service;

    //uas701
    @GetMapping("/eligibility")
    @PreAuthorize("hasRole('patient')")
    public ResponseEntity<ApiResponse<UAS7EligibilityData>> getEligibility(Authentication authentication) {
        Long maBenhNhan = Long.parseLong(authentication.getName());
        return ResponseEntity.ok(uas7Service.checkUas7Eligibility(maBenhNhan));
    }

    // uas702
    @PostMapping
    @PreAuthorize("hasRole('patient')")
    public ResponseEntity<ApiResponse<List<UAS7ScoreItemDto>>> createScore(
            @Valid @RequestBody UAS7CreateRequestDto request,
            Authentication authentication) {
        Long maBenhNhan = Long.parseLong(authentication.getName());
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(uas7Service.uas7DailyCreate(maBenhNhan, request));
    }

    // uas704
    @GetMapping("/patient/{patient_id}")
    public ResponseEntity<ApiResponse<List<UAS7ScoreItemDto>>> getPatientHistory(
            @PathVariable("patient_id") String patientId,
            @RequestParam(name = "medical_record_id", required = false) String recordId,
            Authentication authentication) {
        return ResponseEntity.ok(uas7Service.getUas7HistoryByPatient(patientId, recordId, authentication));
    }

    @GetMapping("/patient/{patient_id}/cycles")
    @PreAuthorize("hasAnyRole('doctor', 'admin')")
    public ApiResponse<List<UAS7CycleItemDto>> getPatientCycles(
            @PathVariable("patient_id") String patientId,
            @RequestParam(name = "medical_record_id", required = false) String recordId,
            Authentication authentication) {
        return uas7Service.getPatientCycleSummaries(patientId, recordId, authentication);
    }

    // uas705
    @GetMapping("/cycles")
    @PreAuthorize("hasRole('patient')")
    public ResponseEntity<ApiResponse<List<UAS7CycleItemDto>>> getMyCycles(Authentication authentication) {
        Long maBenhNhan = Long.parseLong(authentication.getName());
        return ResponseEntity.ok(uas7Service.getMyUas7Cycles(maBenhNhan));
    }

    // uas706
    @PostMapping("/cycles")
    @PreAuthorize("hasRole('patient')")
    public ResponseEntity<ApiResponse<UAS7CycleItemDto>> createCycle(
            @RequestBody UAS7CycleCreateRequestDto request,
            Authentication authentication) {
        Long maBenhNhan = Long.parseLong(authentication.getName());
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(uas7Service.createUas7Cycle(maBenhNhan, request));
    }

    // uas707
    @GetMapping("/cycles/{cycle_id}")
    @PreAuthorize("hasRole('patient')")
    public ResponseEntity<ApiResponse<List<UAS7ScoreItemDto>>> getMyCycleScores(
            @PathVariable("cycle_id") String cycleId,
            Authentication authentication) {
        Long maBenhNhan = Long.parseLong(authentication.getName());
        return ResponseEntity.ok(uas7Service.getMyUas7CycleScores(maBenhNhan, cycleId));
    }
}
