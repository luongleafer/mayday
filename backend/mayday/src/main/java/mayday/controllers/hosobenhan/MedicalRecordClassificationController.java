package mayday.controllers.hosobenhan;

import lombok.RequiredArgsConstructor;
import mayday.dto.requests.ClassifyRecordRequestDto;
import mayday.dto.requests.CreateMedicalRecordRequestDto;
import mayday.dto.responses.ClassifyQuestionsResponseDto;
import mayday.dto.responses.ClassifyRecordResponseDto;
import mayday.dto.responses.CreateMedicalRecordResponseDto;
import mayday.services.hosobenhan.MedicalRecordClassificationService;
import org.springframework.security.core.Authentication;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/medical_records")
@RequiredArgsConstructor
public class MedicalRecordClassificationController {

    private final MedicalRecordClassificationService medicalRecordClassificationService;

    @GetMapping("/classify-questions")
    public ResponseEntity<ClassifyQuestionsResponseDto> getClassifyQuestions() {
        return ResponseEntity.ok(medicalRecordClassificationService.getClassifyQuestions());
    }

    @PostMapping("/classify")
    public ResponseEntity<ClassifyRecordResponseDto> classify(
            @RequestBody ClassifyRecordRequestDto request,
            Authentication authentication
    ) {
        Long responderId = null;
        if (authentication != null && authentication.getName() != null) {
            try {
                responderId = Long.parseLong(authentication.getName());
            } catch (NumberFormatException ignored) {
                // The schema allows an unanswered-by user; do not infer an ID from a nonnumeric subject.
            }
        }
        boolean patientSelfCreate = authentication != null && authentication.getAuthorities().stream()
                .anyMatch(authority -> authority.getAuthority().equals("ROLE_PATIENT")
                        || authority.getAuthority().equals("PATIENT"));
        return ResponseEntity.ok(medicalRecordClassificationService.classifyRecord(
                request, responderId, patientSelfCreate));

    }

    @PostMapping({"", "/"})
    public ResponseEntity<CreateMedicalRecordResponseDto> set_medicalrecords_create(
            @RequestBody CreateMedicalRecordRequestDto request,
            Authentication authentication
    ) {
        return ResponseEntity.ok(medicalRecordClassificationService.createMedicalRecord(request, authentication));

    }


}
