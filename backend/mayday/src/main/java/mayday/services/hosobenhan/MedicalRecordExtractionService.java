package mayday.services.hosobenhan;

import mayday.dto.MedicalRecord;
import mayday.dto.MedicalRecordQuery;
import mayday.dto.MedicalRecordSummary;
import mayday.dto.responses.PatientVisitResponse;
import mayday.exceptions.MedicalRecordException;
import mayday.exceptions.api.NotFoundException;
import mayday.repositories.BenhNhanRepository;
import mayday.repositories.HoSoBenhAnRepository;
import mayday.repositories.PhienKhamRepository;
import org.springframework.data.domain.PageRequest;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Set;

@Service
@Transactional(readOnly = true)
public class MedicalRecordExtractionService {
    private static final Set<String> STAFF = Set.of("ROLE_ADMIN", "ROLE_DOCTOR", "ROLE_RECEPTIONIST");
    private final HoSoBenhAnRepository repository;
    private final PhienKhamRepository phienKhamRepository;
    private final BenhNhanRepository benhNhanRepository;

    public MedicalRecordExtractionService(HoSoBenhAnRepository repository,
                                          PhienKhamRepository phienKhamRepository,
                                          BenhNhanRepository benhNhanRepository) {
        this.repository = repository;
        this.phienKhamRepository = phienKhamRepository;
        this.benhNhanRepository = benhNhanRepository;
    }

    public List<MedicalRecord> findAll(MedicalRecordQuery query, Authentication user) {
//        if (!isStaff(user)) {
//            throw MedicalRecordException.forbidden();
//        }
        return repository.findAll(query.status(), query.patientId(), query.limit(), query.offset());
    }

    public MedicalRecord findById(long id, Authentication user) {
        if (id <= 0) {
            throw MedicalRecordException.invalid("id must be positive");
        }
        MedicalRecord record = repository.find(id).orElseThrow(MedicalRecordException::notFound);
//        requirePatientAccess(record.patient_id(), user);
        return record;
    }

    public MedicalRecordSummary summary(long id, Authentication user) {
        findById(id, user);
        return repository.findSummary(id).orElseThrow(MedicalRecordException::notFound);
    }

    public List<MedicalRecord> history(MedicalRecordQuery query, Authentication user) {
//        requirePatientAccess(query.patientId(), user);
        return repository.findAll(query.status(), query.patientId(), query.limit(), query.offset());
    }

    public List<PatientVisitResponse> patientVisits(long patientId, int page, int limit, Authentication user) {
        if (patientId <= 0) {
            throw MedicalRecordException.invalid("id must be positive");
        }
        if (page < 1 || limit < 1 || limit > 100 || (page - 1L) * limit > Integer.MAX_VALUE) {
            throw MedicalRecordException.invalid("Invalid page or limit. Limit must be between 1 and 100");
        }
        requireVisitAccess(patientId, user);
        if (!benhNhanRepository.existsById(patientId)) {
            throw new NotFoundException("Patient", patientId);
        }
        return phienKhamRepository.findPatientVisits(patientId, PageRequest.of(page - 1, limit));
    }

    public PatientVisitResponse visitDetail(long sessionId, Authentication user) {
        if (sessionId <= 0) {
            throw MedicalRecordException.invalid("sessionId must be positive");
        }
        if (!hasRole(user, "ROLE_PATIENT") && !hasRole(user, "ROLE_DOCTOR")) {
            throw MedicalRecordException.forbidden();
        }
        PatientVisitResponse visit = phienKhamRepository.findVisitDetail(sessionId)
                .orElseThrow(() -> new NotFoundException("Medical session", sessionId));
        requireVisitAccess(visit.patientId(), user);
        return visit;
    }

    private void requireVisitAccess(long patientId, Authentication user) {
        boolean ownVisits = hasRole(user, "ROLE_PATIENT") && Long.toString(patientId).equals(user.getName());
        if (!ownVisits && !hasRole(user, "ROLE_DOCTOR")) {
            throw MedicalRecordException.forbidden();
        }
    }

    private boolean hasRole(Authentication user, String authority) {
        return user.getAuthorities().stream()
                .anyMatch(role -> authority.equalsIgnoreCase(role.getAuthority()));
    }

    private void requirePatientAccess(Long patientId, Authentication user) {
//        if (isStaff(user)) {
//            return;
//        }
        boolean patient = user.getAuthorities().stream()
                .anyMatch(authority -> authority.getAuthority().equals("ROLE_PATIENT"));
        if (!patient || !String.valueOf(patientId).equals(user.getName())) {
            throw MedicalRecordException.forbidden();
        }
    }

    private boolean isStaff(Authentication user) {
        return user.getAuthorities().stream().anyMatch(authority -> STAFF.contains(authority.getAuthority()));
    }
}
