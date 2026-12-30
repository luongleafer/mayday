package mayday.services.hosobenhan;

import mayday.dto.MedicalRecord;
import mayday.dto.MedicalRecordDetail;
import mayday.dto.MedicalRecordListItem;
import mayday.dto.responses.MedicalRecordListResponse;
import mayday.dto.MedicalRecordQuery;
import mayday.dto.MedicalRecordSummary;
import mayday.dto.responses.PatientVisitResponse;
import mayday.exceptions.MedicalRecordException;
import mayday.exceptions.api.NotFoundException;
import mayday.repositories.BenhNhanRepository;
import mayday.repositories.HoSoBenhAnRepository;
import mayday.repositories.HoSoBenhAnRepository.RecordDetailRow;
import mayday.repositories.HoSoBenhAnRepository.RecordListRow;
import mayday.repositories.PhienKhamRepository;
import org.springframework.data.domain.PageRequest;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Set;

import static mayday.services.hosobenhan.MedicalRecordClassificationService.TMPL_URT_ACUTE;
import static mayday.services.hosobenhan.MedicalRecordClassificationService.TMPL_URT_CHRONIC;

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

    public MedicalRecordListResponse findAll(MedicalRecordQuery query, Authentication user) {
        if (!isStaff(user)) {
            throw MedicalRecordException.forbidden();
        }
        List<MedicalRecordListItem> items = repository.findRecordList(
                query.status(), query.patientId(), query.assignedDoctorId(), query.limit(), query.offset()).stream()
                .map(row -> new MedicalRecordListItem(row.getMedicalRecordId(), row.getPatientId(), row.getPatientName(),
                        row.getStatus(), row.getAssignedDoctorId(), row.getAssignedDoctorName(), templateId(row), createdAt(row)))
                .toList();
        long totalRecords = repository.countRecordList(query.status(), query.patientId(), query.assignedDoctorId());
        return new MedicalRecordListResponse(items, totalRecords);
    }

    public MedicalRecordDetail findById(long id, Authentication user) {
        RecordDetailRow row = requireRecordDetail(id, user);
        var sessions = phienKhamRepository.findRecordVisits(id);
        // The schema has no record-level completion or last-update timestamps.
        return new MedicalRecordDetail(row.getMedicalRecordId(), row.getPatientId(), row.getPatientName(),
                row.getStatus(), row.getAssignedDoctorId(), row.getAssignedDoctorName(), row.getCreatedBy(),
                templateId(row), row.getInstructions(), null, createdAt(row), null, sessions);
    }

    private RecordDetailRow requireRecordDetail(long id, Authentication user) {
        if (id <= 0) {
            throw MedicalRecordException.invalid("id must be positive");
        }
        RecordDetailRow record = repository.findDetail(id).orElseThrow(MedicalRecordException::notFound);
        requirePatientAccess(record.getPatientId(), user);
        return record;
    }

    private String templateId(RecordListRow row) {
        return switch (row.getRecordType()) {
            case "CAP" -> TMPL_URT_ACUTE;
            case "MAN" -> TMPL_URT_CHRONIC;
            default -> row.getInitialTemplateId() == null ? null : row.getInitialTemplateId().toString();
        };
    }

    private String createdAt(RecordListRow row) {
        var firstVisitAt = row.getFirstVisitAt();
        if (firstVisitAt == null || "draft".equals(row.getStatus()) || "pending".equals(row.getStatus())) {
            return null;
        }
        return firstVisitAt.toString();
    }

    public MedicalRecordSummary summary(long id, Authentication user) {
        RecordDetailRow record = requireRecordDetail(id, user);
        return new MedicalRecordSummary(record.getMedicalRecordId(), record.getStatus(), record.getPatientName(),
                record.getAssignedDoctorId(), record.getAssignedDoctorName(), createdAt(record));
    }

    public List<MedicalRecord> history(MedicalRecordQuery query, Authentication user) {
        requirePatientAccess(query.patientId(), user);
        return repository.findHistory(query.status(), query.patientId(), query.limit(), query.offset()).stream()
                .map(row -> new MedicalRecord(
                        row.getMedicalRecordId(),
                        row.getPatientId(),
                        row.getPatientName(),
                        row.getStatus(),
                        row.getAssignedDoctorId(),
                        row.getAssignedDoctorName(),
                        templateId(row),
                        createdAt(row),
                        row.getInstructions()))
                .toList();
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
        if (isStaff(user)) {
            return;
        }
        if (!hasRole(user, "ROLE_PATIENT") || !String.valueOf(patientId).equals(user.getName())) {
            throw MedicalRecordException.forbidden();
        }
    }

    private boolean isStaff(Authentication user) {
        return STAFF.stream().anyMatch(role -> hasRole(user, role));
    }
}
