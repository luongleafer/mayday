package mayday.services.hosobenhan;

import mayday.dto.requests.CreateSessionRequest;
import mayday.dto.requests.MedicalRecordAnswersRequest;
import mayday.dto.responses.ApiResponse;
import mayday.dto.responses.MedicalRecordsAnswersResponse;
import mayday.dto.responses.CreditMedicalRecordsResponse;
import mayday.dto.responses.SetAcceptMedicalRecordsResponse;
import mayday.entities.hosobenhan.*;
import mayday.entities.nguoi.NhanVien;
import mayday.entities.phienkham.*;
import mayday.entities.qa.Answer;
import mayday.entities.qa.QuestionPrefix;
import mayday.exceptions.api.ActionDoneException;
import mayday.exceptions.api.InvalidParameterValueException;
import mayday.exceptions.MedicalRecordException;
import mayday.exceptions.api.InvalidRequestException;
import mayday.exceptions.api.NotFoundException;
import mayday.mappers.AnswerListMapper;
import mayday.repositories.HoSoBenhAnRepository;
import mayday.repositories.NhanVienRepository;
import mayday.repositories.PhienKhamRepository;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.core.Authentication;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.ObjectMapper;

import java.time.OffsetDateTime;

import java.util.List;
import java.util.Optional;


@Service
public class MedicalRecordManagementService {

    private final HoSoBenhAnRepository medicalRecordRepository;
    private final PhienKhamRepository clinicSessionRepository;
    private final NhanVienRepository nhanVienRepository;
    private final SessionService sessionService;
    private final PreVisitFormService preVisitFormService;
    private final JdbcTemplate jdbcTemplate;
    private final ObjectMapper objectMapper;

    public MedicalRecordManagementService(HoSoBenhAnRepository medicalRecordRepository,
                                          PhienKhamRepository clinicSessionRepository,
                                          NhanVienRepository nhanVienRepository,
                                          SessionService sessionService,
                                          PreVisitFormService preVisitFormService,
                                          JdbcTemplate jdbcTemplate,
                                          ObjectMapper objectMapper) {
        this.medicalRecordRepository = medicalRecordRepository;
        this.clinicSessionRepository = clinicSessionRepository;
        this.nhanVienRepository = nhanVienRepository;
        this.sessionService = sessionService;
        this.preVisitFormService = preVisitFormService;
        this.jdbcTemplate = jdbcTemplate;
        this.objectMapper = objectMapper;
    }

    @Transactional
    @PreAuthorize("hasRole('doctor')")
    public SetAcceptMedicalRecordsResponse setAcceptMedicalRecords(Long recordId, Long doctorId) {
        RecordState state = recordState(recordId, true);
        if (state.isInProgress()) {
            throw new ActionDoneException();
        }
        if (!"pending".equals(state.status())) {
            throw new InvalidParameterValueException();
        }
        HoSoBenhAn record = medicalRecordRepository.findById(recordId)
                .orElseThrow(MedicalRecordException::notFound);
        NhanVien doctor = nhanVienRepository.findById(doctorId)
                .orElseThrow(() -> new NotFoundException("doctor", doctorId));
        var existingSession = clinicSessionRepository.findFirstByMaHoSoOrderByLanKhamThuDesc(recordId);
        Long sessionId;
        if (existingSession.isEmpty()) {
            sessionId = sessionService.insertSession(record,
                    new CreateSessionRequest(null, null, null, null, null), doctorId).sessionId();
        } else {
            PhienKham session = existingSession.get();
            if ("TUY_CHINH".equals(record.getLoaiBenhAn()) && !doctorId.equals(session.getMaBacSi())) {
                throw MedicalRecordException.forbidden();
            }
            session.setBacSi(doctor);
            sessionId = session.getMaPhienKham();
        }
        if (record.getGenericRecordInformation() == null) {
            record.setGenericRecordInformation(new GenericRecordInformation());
        }
        record.getGenericRecordInformation().setThoiDiemKhamLanDau(OffsetDateTime.now());
        record.setTrangThai("in_progress");
        return new SetAcceptMedicalRecordsResponse(record, doctorId, sessionId);
    }

    @Transactional
    @PreAuthorize("hasRole('doctor')")
    public CreditMedicalRecordsResponse creditMedicalRecords(
            Long sessionId,
            String status,
            String instruction,
            Long doctorId
    ) {
        recordState(sessionId, true);
        PhienKham session = clinicSessionRepository.findFirstByMaHoSoOrderByLanKhamThuDesc(sessionId)
                .orElseThrow(() -> new NotFoundException("medical session", sessionId));
        if (!session.getMaBacSi().equals(doctorId)) throw new AccessDeniedException("");
        HoSoBenhAn medicalRecord = session.getHoSoBenhAn();
        medicalRecord.setTrangThai(status);
        medicalRecordRepository.save(medicalRecord);
        session.setDanDo(instruction);
        clinicSessionRepository.save(session);
        return new CreditMedicalRecordsResponse(session);
    }

    @PreAuthorize("hasAnyRole('doctor', 'admin')")
    public ApiResponse<Void> deleteMedicalRecord(Long recordId) {
        medicalRecordRepository.deleteById(recordId);
        return ApiResponse.ok(null);
    }

    @Transactional(readOnly = true)
    public MedicalRecordsAnswersResponse getMedicalRecordsAnswers(long recordId, Authentication viewer) {
        long viewerId = Long.parseLong(viewer.getName());
        RecordState record = recordState(recordId, false);
        boolean patient = isPatientOwner(viewer, viewerId, record);
        if (patient) {
            var form = preVisitFormService.read(recordId, record.isBeforeVisit(), record.isBeforeVisit());
            if (form.isPresent()) {
                return new MedicalRecordsAnswersResponse(form.get());
            }
        }
        PhienKham session = latestSession(recordId, viewer, viewerId, patient);
        return sessionAnswers(session, !patient && canEdit(session), true);
    }

    @Transactional
    public int updateMedicalRecordsAnswers(long recordId, MedicalRecordAnswersRequest request, Authentication viewer) {
        long viewerId = Long.parseLong(viewer.getName());
        RecordState record = recordState(recordId, true);
        if (isPatientOwner(viewer, viewerId, record)) {
            if (!record.isBeforeVisit()) {
                throw PreVisitFormService.closedForm();
            }
            return preVisitFormService.save(recordId, viewerId, request);
        }
        throw new InvalidRequestException("Use /api/v1/sessions/{sessionId}/answers to update clinical answers");
    }

    @Transactional(readOnly = true)
    @PreAuthorize("hasRole('doctor')")
    public MedicalRecordsAnswersResponse getSessionAnswers(long sessionId, long doctorId) {
        PhienKham session = assignedSession(sessionId, doctorId);
        return sessionAnswers(session, canEdit(session), false);
    }

    @Transactional
    @PreAuthorize("hasRole('doctor')")
    public int updateSessionAnswers(long sessionId, MedicalRecordAnswersRequest request, long doctorId) {
        Long recordId = jdbcTemplate.query("select ma_ho_so from public.phienkham where ma_phien_kham = ?",
                (row, index) -> row.getLong(1), sessionId).stream().findFirst()
                .orElseThrow(() -> new NotFoundException("medical session", sessionId));
        recordState(recordId, true);
        PhienKham session = assignedSession(sessionId, doctorId);
        if (!canEdit(session)) {
            throw PreVisitFormService.closedForm();
        }
        var form = clinicalForm(session, true);
        if (form.isPresent()) {
            ClinicalForm draft = form.get();
            if (!"DANG_TRA_LOI".equals(draft.status())) {
                throw PreVisitFormService.closedForm();
            }
            nhanVienRepository.setSessionDoctor(doctorId);
            if (jdbcTemplate.queryForObject("select public.fn_bac_si_hien_tai()", Long.class) == null) {
                throw MedicalRecordException.forbidden();
            }
            return preVisitFormService.persistAnswers(draft.id(),
                    preVisitFormService.answerValues(draft.templateId(), request, "BAC_SI"));
        }
        if (request.templateId() != null) {
            throw new InvalidRequestException("This session uses a fixed clinical form");
        }
        List<Answer> answers = request.answers().stream()
                .map(answer -> new Answer(answer.questionId(), answer.value() == null || answer.value().isNull()
                        ? null : objectMapper.convertValue(answer.value(), Object.class)))
                .toList();
        int updated;
        if ("CAP".equals(session.getLoaiBenhAn())) {
            PhienKhamCap acute = session.getPhienKhamCap();
            if (acute.getThongTinKhamCap() == null) {
                acute.setThongTinKhamCap(new AcuteSessionInformation());
            }
            updated = AnswerListMapper.updateFromAnswers(AcuteSessionInformation.class, acute.getThongTinKhamCap(),
                    QuestionPrefix.TRIEU_CHUNG_LAM_SANG.toString(), answers);
        } else {
            PhienKhamMan chronic = session.getPhienKhamMan();
            if (chronic.getThongTinKhamMan() == null) {
                chronic.setThongTinKhamMan(new ChronicSessionInformation());
            }
            updated = AnswerListMapper.updateFromAnswers(ChronicSessionInformation.class, chronic.getThongTinKhamMan(),
                    QuestionPrefix.BENH_AN_MAN.toString(), answers);
        }
        if (updated != answers.size()) {
            throw new InvalidRequestException("Only valid, distinct questions belonging to this session can be updated");
        }
        return updated;
    }

    private PhienKham assignedSession(long sessionId, long doctorId) {
        PhienKham session = clinicSessionRepository.findById(sessionId)
                .orElseThrow(() -> new NotFoundException("medical session", sessionId));
        if (!Long.valueOf(doctorId).equals(session.getMaBacSi())) {
            throw MedicalRecordException.forbidden();
        }
        return session;
    }

    private boolean canEdit(PhienKham session) {
        return "in_progress".equals(session.getHoSoBenhAn().getTrangThai())
                && !clinicSessionRepository.existsByMaHoSoAndLanKhamThuGreaterThan(
                        session.getMaHoSo(), session.getLanKhamThu());
    }

    private MedicalRecordsAnswersResponse sessionAnswers(PhienKham session, boolean editable, boolean includeRecordFields) {
        var preVisit = preVisitFormService.read(session.getMaHoSo(), false, false).orElse(null);
        var form = clinicalForm(session, false);
        if (form.isPresent()) {
            ClinicalForm draft = form.get();
            var result = preVisitFormService.readAnswers(draft.templateId(), draft.id(),
                    editable && "DANG_TRA_LOI".equals(draft.status()), "BAC_SI");
            return new MedicalRecordsAnswersResponse(result.templateId(), result.formId(),
                    result.editable(), result.answers(), preVisit, session.getMaPhienKham());
        }
        return new MedicalRecordsAnswersResponse(null, null, editable,
                includeRecordFields ? AnswerListMapper.map(session) : AnswerListMapper.mapSessionAnswers(session),
                preVisit, session.getMaPhienKham());
    }

    private Optional<ClinicalForm> clinicalForm(PhienKham session, boolean lock) {
        if (!"TUY_CHINH".equals(session.getLoaiBenhAn())) {
            return Optional.empty();
        }
        String query = """
                select ma_phieu, ma_mau, trang_thai from public.phieutraloi
                where ma_phien_kham = ? and ma_mau = ? and loai_mau = 'BENH_AN'
                """;
        return Optional.of(jdbcTemplate.query(lock ? query + " for update" : query,
                (row, index) -> new ClinicalForm(row.getLong(1), row.getLong(2), row.getString(3)),
                session.getMaPhienKham(), session.getMaMau()).stream().findFirst()
                .orElseThrow(() -> new NotFoundException("clinical form for session", session.getMaPhienKham())));
    }

    private record ClinicalForm(Long id, Long templateId, String status) {
    }

    private boolean isPatientOwner(Authentication viewer, long viewerId, RecordState record) {
        if (hasRole(viewer, "ROLE_DOCTOR")) {
            return false;
        }
        if (!hasRole(viewer, "ROLE_PATIENT") || record.patientId() != viewerId) {
            throw MedicalRecordException.forbidden();
        }
        return true;
    }

    private PhienKham latestSession(long recordId, Authentication viewer, long viewerId, boolean patient) {
        PhienKham session = (patient ? clinicSessionRepository.findFirstByMaHoSoOrderByNgayKhamDescMaPhienKhamDesc(recordId)
                : clinicSessionRepository.findFirstByMaHoSoOrderByLanKhamThuDesc(recordId))
                .orElseThrow(() -> new NotFoundException("Medical session for record", recordId));
        if (!patient && (!hasRole(viewer, "ROLE_DOCTOR") || session.getMaBacSi() == null
                || session.getMaBacSi() != viewerId)) {
            throw MedicalRecordException.forbidden();
        }
        return session;
    }

    private boolean hasRole(Authentication viewer, String authority) {
        return viewer.getAuthorities().stream().anyMatch(role -> authority.equalsIgnoreCase(role.getAuthority()));
    }

    private RecordState recordState(long recordId, boolean lock) {
        if (recordId <= 0) {
            throw new InvalidRequestException("Invalid medical record ID");
        }
        String query = "select ma_benh_nhan, trang_thai from public.hosobenhan where ma_ho_so = ?";
        return jdbcTemplate.query(lock ? query + " for update" : query,
                (row, index) -> new RecordState(row.getLong(1), row.getString(2)), recordId)
                .stream().findFirst().orElseThrow(MedicalRecordException::notFound);
    }

    private record RecordState(long patientId, String status) {
        boolean isBeforeVisit() {
            return "draft".equals(status) || "pending".equals(status);
        }

        boolean isInProgress() {
            return "in_progress".equals(status);
        }
    }
}
