package mayday.controllers;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import mayday.dto.requests.CreatePatientRequestDto;
import mayday.dto.responses.CreatePatientResponseDto;
import mayday.dto.responses.PatientSearchResponseDto;
import mayday.entities.nguoi.Gender;
import mayday.services.BenhNhanService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/doctor/patients")
@RequiredArgsConstructor
public class BenhNhanController {

    private final BenhNhanService benhnhanService;

    @GetMapping({"", "/"})
    public ResponseEntity<PatientSearchResponseDto> searchPatients(
            @RequestParam(name = "keyword", required = false) String keyword,
            @RequestParam(name = "gender", required = false) Gender gender,
            @RequestParam(name = "min_year", required = false) Integer minYear,
            @RequestParam(name = "max_year", required = false) Integer maxYear,
            @RequestParam(name = "page", defaultValue = "1") int page,
            @RequestParam(name = "limit", defaultValue = "20") int limit,
            @RequestParam(name = "sort_by", required = false) String sortBy,
            @RequestParam(name = "sort_dir", defaultValue = "asc") String sortDir
    ) {
        PatientSearchResponseDto response = benhnhanService.searchPatients(
                keyword, gender, minYear, maxYear, page, limit, sortBy, sortDir
        );
        return ResponseEntity.ok(response);
    }

    @PostMapping({"", "/"})
    public ResponseEntity<CreatePatientResponseDto> createPatient(@Valid @RequestBody CreatePatientRequestDto req) {
        CreatePatientResponseDto response = benhnhanService.createPatient(req);
        return ResponseEntity.ok(response);
    }
}
