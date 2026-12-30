package mayday.services.hosobenhan;

import mayday.dto.requests.CreateCustomMedicalRecordRequestDto;
import mayday.dto.requests.CreateSessionRequest;
import mayday.dto.requests.MedicalRecordAnswersRequest;
import mayday.dto.responses.ApiResponse;
import mayday.dto.responses.CreateMedicalRecordResponseDto;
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
import mayday.exceptions.api.MissingParameterException;
import mayday.exceptions.api.NotFoundException;
import mayday.mappers.AnswerListMapper;
import mayday.repositories.BenhNhanRepository;
import mayday.repositories.HoSoBenhAnRepository;
import mayday.repositories.NhanVienRepository;
import mayday.repositories.PhienKhamRepository;
import mayday.services.notifications.BusinessNotificationService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.security.core.Authentication;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.ObjectMapper;

import java.sql.Date;
import java.sql.PreparedStatement;
import java.time.LocalDate;
import java.time.OffsetDateTime;

import java.util.List;
import java.util.Objects;
import java.util.Optional;


@Service
public class MedicalRecordManagementService {

    private final HoSoBenhAnRepository medicalRecordRepository;
    private final PhienKhamRepository clinicSessionRepository;
    private final BenhNhanRepository benhNhanRepository;
    private final NhanVienRepository nhanVienRepository;
    private final SessionService sessionService;
    private final PreVisitFormService preVisitFormService;
    private final JdbcTemplate jdbcTemplate;
    private final ObjectMapper objectMapper;

    @Autowired(required = false)
    private BusinessNotificationService businessNotificationService;

    public MedicalRecordManagementService(HoSoBenhAnRepository medicalRecordRepository,
                                          PhienKhamRepository clinicSessionRepository,
                                          BenhNhanRepository benhNhanRepository,
                                          NhanVienRepository nhanVienRepository,
                                          SessionService sessionService,
                                          PreVisitFormService preVisitFormService,
                                          JdbcTemplate jdbcTemplate,
                                          ObjectMapper objectMapper) {
        this.medicalRecordRepository = medicalRecordRepository;
        this.clinicSessionRepository = clinicSessionRepository;
        this.benhNhanRepository = benhNhanRepository;
        this.nhanVienRepository = nhanVienRepository;
        this.sessionService = sessionService;
        this.preVisitFormService = preVisitFormService;
        this.jdbcTemplate = jdbcTemplate;
        this.objectMapper = objectMapper;
    }

    @Transactional
    @PreAuthorize("hasRole('doctor')")
    public CreateMedicalRecordResponseDto.MedicalRecordData createCustomMedicalRecord(
            CreateCustomMedicalRecordRequestDto request,
            Long doctorId
    ) {
        if (request == null || request.patientId() == null || request.templateId() == null) {
            throw new MissingParameterException("patient_id and template_id are required");
        }
        long patientId = request.patientId();
        long templateId = request.templateId();
        if (patientId <= 0 || templateId <= 0) {
            throw new InvalidParameterValueException("patient_id and template_id must be positive");
        }
        if (doctorId == null || doctorId <= 0) {
            throw MedicalRecordException.forbidden();
        }

        nhanVienRepository.setSessionDoctor(doctorId);
        if (jdbcTemplate.queryForObject("select public.fn_bac_si_hien_tai()", Long.class) == null) {
            throw MedicalRecordException.forbidden();
        }

        if (!benhNhanRepository.existsById(patientId)) {
            throw new NotFoundException("Patient", patientId);
        }

        CustomTemplate template = lockCustomTemplate(templateId);
        if (!"BENH_AN".equals(template.type())) {
            throw new InvalidParameterValueException("Template must be a custom medical record template (BENH_AN)");
        }
        boolean publicTemplate = "CONG_KHAI".equals(template.sharingScope());
        if (!publicTemplate && !doctorId.equals(template.creatorId())) {
            throw MedicalRecordException.forbidden();
        }
        if (!"DANG_DUNG".equals(template.status())) {
            throw new InvalidParameterValueException("Medical record template is unavailable");
        }

        KeyHolder keyHolder = new GeneratedKeyHolder();
        jdbcTemplate.update(connection -> {
            PreparedStatement statement = connection.prepareStatement("""
                    insert into public.hosobenhan (ma_benh_nhan, loai_benh_an, trang_thai, ma_mau_ban_dau, ma_nguoi_tao)
                    values (?, 'TUY_CHINH', 'pending', ?, ?)
                    """, new String[]{"ma_ho_so"});
            statement.setLong(1, patientId);
            statement.setLong(2, templateId);
            statement.setLong(3, doctorId);
            return statement;
        }, keyHolder);
        long recordId = Objects.requireNonNull(keyHolder.getKey(), "Failed to create custom medical record").longValue();

        CreatedSession session = findLatestSession(recordId)
                .orElseGet(() -> insertInitialCustomSession(recordId, doctorId, templateId));
        long sessionTemplateId = session.templateId() != null ? session.templateId() : templateId;
        long sessionDoctorId = session.doctorId() != null ? session.doctorId() : doctorId;
        ensureClinicalAnswerForm(session.id(), sessionTemplateId, patientId, recordId, sessionDoctorId);

        return CreateMedicalRecordResponseDto.MedicalRecordData.builder()
                .medicalRecordId(recordId)
                .classificationFormId(null)
                .patientId(patientId)
                .recordType(BenhAnType.TUY_CHINH.name())
                .assignedDoctorId(sessionDoctorId)
                .createdBy(doctorId)
                .templateId(Long.toString(templateId))
                .status("pending")
                .instructions(null)
                .createdAt(null)
                .build();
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
            if ("TUY_CHINH".equals(record.getLoaiBenhAn())) {
                if (!doctorId.equals(session.getMaBacSi())) {
                    throw MedicalRecordException.forbidden();
                }
                nhanVienRepository.setSessionDoctor(doctorId);
                Long sessionTemplateId = session.getMaMau() != null ? session.getMaMau() : record.getMaMauBanDau();
                ensureClinicalAnswerForm(session.getMaPhienKham(), sessionTemplateId, record.getMaBenhNhan(), recordId, doctorId);
            }
            session.setBacSi(doctor);
            sessionId = session.getMaPhienKham();
        }
        if (record.getGenericRecordInformation() == null) {
            record.setGenericRecordInformation(new GenericRecordInformation());
        }
        record.getGenericRecordInformation().setThoiDiemKhamLanDau(OffsetDateTime.now());
        record.setTrangThai("in_progress");
        if (businessNotificationService != null) {
            businessNotificationService.onMedicalRecordAccepted(recordId, record.getMaBenhNhan(), doctorId, sessionId);
            businessNotificationService.checkAndNotifyInsuranceForReception(record.getMaBenhNhan(), recordId);
        }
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
        return creditMedicalRecords(sessionId, status, instruction, null, doctorId);
    }

    @Transactional
    @PreAuthorize("hasRole('doctor')")
    public CreditMedicalRecordsResponse creditMedicalRecords(
            Long sessionId,
            String status,
            String instruction,
            java.time.LocalDate followUpDate,
            Long doctorId
    ) {
        recordState(sessionId, true);
        PhienKham session = clinicSessionRepository.findFirstByMaHoSoOrderByLanKhamThuDesc(sessionId)
                .orElseThrow(() -> new NotFoundException("medical session", sessionId));
        if (!session.getMaBacSi().equals(doctorId)) throw new AccessDeniedException("");
        HoSoBenhAn medicalRecord = session.getHoSoBenhAn();
        if (status != null && !status.isBlank()) {
            medicalRecord.setTrangThai(status);
        }
        medicalRecordRepository.save(medicalRecord);
        if (instruction != null) {
            session.setDanDo(instruction);
        }
        boolean followUpUpdated = false;
        boolean followUpExisted = session.getNgayHenTaiKham() != null;
        if (followUpDate != null && !followUpDate.equals(session.getNgayHenTaiKham())) {
            session.setNgayHenTaiKham(followUpDate);
            followUpUpdated = true;
        }
        clinicSessionRepository.save(session);
        if (businessNotificationService != null) {
            if ("completed".equalsIgnoreCase(status)) {
                businessNotificationService.onMedicalRecordCompleted(
                        medicalRecord.getMaHoSo(),
                        medicalRecord.getMaBenhNhan(),
                        instruction != null && !instruction.isBlank()
                );
            } else if (instruction != null || status != null) {
                businessNotificationService.onSessionClinicalUpdated(
                        medicalRecord.getMaHoSo(),
                        session.getMaPhienKham(),
                        medicalRecord.getMaBenhNhan()
                );
            }
            if (followUpUpdated) {
                businessNotificationService.onFollowUpDateChanged(
                        medicalRecord.getMaHoSo(),
                        session.getMaPhienKham(),
                        medicalRecord.getMaBenhNhan(),
                        followUpDate,
                        followUpExisted
                );
            }
        }
        return new CreditMedicalRecordsResponse(session);
    }

    @Transactional
    @PreAuthorize("hasRole('doctor')")
    public void confirmClassification(Long recordId, String confirmedType, Long doctorId) {
        recordState(recordId, true);
        HoSoBenhAn record = medicalRecordRepository.findById(recordId)
                .orElseThrow(MedicalRecordException::notFound);
        String targetType = (confirmedType == null || confirmedType.isBlank())
                ? record.getLoaiBenhAn()
                : confirmedType.trim().toUpperCase(java.util.Locale.ROOT);
        if (!List.of("CAP", "MAN").contains(targetType)) {
            throw new InvalidParameterValueException("record_type must be CAP or MAN");
        }
        var classificationRows = jdbcTemplate.query("""
                SELECT p.ma_phieu, k.ket_qua_goi_y, k.ma_nguoi_xac_nhan
                FROM public.phieutraloi p
                JOIN public.phieuphanloai k ON k.ma_phieu = p.ma_phieu
                WHERE p.ma_ho_so = ? AND p.loai_mau = 'PHAN_LOAI'
                ORDER BY p.ma_phieu DESC LIMIT 1
                """, (rs, idx) -> new Object[]{rs.getLong(1), rs.getString(2), rs.getObject(3, Long.class)}, recordId);
        String suggestedType = classificationRows.isEmpty() ? record.getLoaiBenhAn() : (String) classificationRows.getFirst()[1];
        if (!classificationRows.isEmpty() && classificationRows.getFirst()[2] == null) {
            jdbcTemplate.queryForList("SELECT public.fn_xac_nhan_phan_loai(?, ?, ?)",
                    classificationRows.getFirst()[0], recordId, doctorId);
        }
        if (!targetType.equals(record.getLoaiBenhAn())) {
            record.setLoaiBenhAn(targetType);
            medicalRecordRepository.save(record);
            if ("CAP".equals(targetType)) {
                jdbcTemplate.update("INSERT INTO public.benhanmaydaycap (ma_ho_so) VALUES (?) ON CONFLICT DO NOTHING", recordId);
            } else {
                jdbcTemplate.update("INSERT INTO public.benhanmaydayman (ma_ho_so) VALUES (?) ON CONFLICT DO NOTHING", recordId);
            }
        }
        if (businessNotificationService != null && suggestedType != null && !targetType.equalsIgnoreCase(suggestedType)) {
            businessNotificationService.onClassificationOverridden(
                    recordId, record.getMaBenhNhan(), suggestedType, targetType);
        }
    }

    @Transactional
    @PreAuthorize("hasAnyRole('doctor', 'admin')")
    public ApiResponse<Void> deleteMedicalRecord(Long recordId) {
        return deleteMedicalRecord(recordId, null, null);
    }

    @Transactional
    @PreAuthorize("hasAnyRole('doctor', 'admin')")
    public ApiResponse<Void> deleteMedicalRecord(Long recordId, String reason, Authentication authentication) {
        HoSoBenhAn record = medicalRecordRepository.findById(recordId)
                .orElseThrow(MedicalRecordException::notFound);
        Long patientId = record.getMaBenhNhan();
        Long assignedDoctorId = clinicSessionRepository.findFirstByMaHoSoOrderByLanKhamThuDesc(recordId)
                .map(PhienKham::getMaBacSi)
                .orElse(null);
        boolean cancelledByAdmin = authentication != null && hasRole(authentication, "ROLE_ADMIN");
        Long actorId = null;
        if (authentication != null && authentication.getName() != null) {
            try {
                actorId = Long.parseLong(authentication.getName());
            } catch (NumberFormatException ignored) {
            }
        }
        if (actorId != null) {
            try {
                jdbcTemplate.queryForObject(
                        "SELECT public.fn_huy_ho_so(?::bigint, ?::bigint, ?::text)",
                        Boolean.class, recordId, actorId, reason);
            } catch (Exception ex) {
                record.setTrangThai("cancelled");
                medicalRecordRepository.save(record);
            }
        } else {
            record.setTrangThai("cancelled");
            medicalRecordRepository.save(record);
        }
        if (businessNotificationService != null) {
            businessNotificationService.onMedicalRecordCancelled(
                    recordId, patientId, assignedDoctorId, cancelledByAdmin, reason);
        }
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
            int updated = preVisitFormService.save(recordId, viewerId, request);
            if (updated > 0 && businessNotificationService != null) {
                businessNotificationService.onPreVisitFormSaved(recordId, viewerId);
            }
            return updated;
        }
        throw new InvalidRequestException("Use /api/v1/sessions/{sessionId}/answers to update clinical answers");
    }

    @Transactional
    public Long submitPreVisitForm(long recordId, Authentication viewer) {
        long viewerId = Long.parseLong(viewer.getName());
        RecordState record = recordState(recordId, true);
        if (!isPatientOwner(viewer, viewerId, record)) {
            throw MedicalRecordException.forbidden();
        }
        if (!record.isBeforeVisit()) {
            throw PreVisitFormService.closedForm();
        }
        Long formId = preVisitFormService.submit(recordId, viewerId);
        if (businessNotificationService != null) {
            businessNotificationService.onPreVisitFormSubmitted(recordId, viewerId);
        }
        return formId;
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
            int updatedForm = preVisitFormService.persistAnswers(draft.id(),
                    preVisitFormService.answerValues(draft.templateId(), request, "BAC_SI"));
            if (updatedForm > 0 && businessNotificationService != null) {
                businessNotificationService.onSessionClinicalUpdated(
                        recordId, sessionId, session.getHoSoBenhAn().getMaBenhNhan());
            }
            return updatedForm;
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
        if (updated > 0 && businessNotificationService != null) {
            businessNotificationService.onSessionClinicalUpdated(
                    recordId, sessionId, session.getHoSoBenhAn().getMaBenhNhan());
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

    private Optional<CreatedSession> findLatestSession(long recordId) {
        return jdbcTemplate.query("""
                select ma_phien_kham, ma_mau, ma_bac_si
                from public.phienkham
                where ma_ho_so = ?
                order by lan_kham_thu desc, ma_phien_kham desc
                limit 1
                """, (row, index) -> new CreatedSession(
                row.getLong("ma_phien_kham"),
                row.getObject("ma_mau", Long.class),
                row.getObject("ma_bac_si", Long.class)
        ), recordId).stream().findFirst();
    }

    private CreatedSession insertInitialCustomSession(long recordId, long doctorId, long templateId) {
        KeyHolder keyHolder = new GeneratedKeyHolder();
        jdbcTemplate.update(connection -> {
            PreparedStatement statement = connection.prepareStatement("""
                    insert into public.phienkham
                        (ma_ho_so, ma_bac_si, loai_benh_an, ngay_kham, lan_kham_thu, loai_phien_kham, ma_mau)
                    values (?, ?, 'TUY_CHINH', ?, 1, 'TUY_CHINH', ?)
                    """, new String[]{"ma_phien_kham"});
            statement.setLong(1, recordId);
            statement.setLong(2, doctorId);
            statement.setDate(3, Date.valueOf(LocalDate.now()));
            statement.setLong(4, templateId);
            return statement;
        }, keyHolder);
        long sessionId = Objects.requireNonNull(keyHolder.getKey(), "Failed to create clinical session").longValue();
        return new CreatedSession(sessionId, templateId, doctorId);
    }

    private void ensureClinicalAnswerForm(
            long sessionId,
            long templateId,
            long patientId,
            long recordId,
            long doctorId
    ) {
        boolean exists = Boolean.TRUE.equals(jdbcTemplate.queryForObject("""
                select exists (
                    select 1 from public.phieutraloi
                    where ma_phien_kham = ? and ma_mau = ? and loai_mau = 'BENH_AN'
                )
                """, Boolean.class, sessionId, templateId));
        if (!exists) {
            jdbcTemplate.update("""
                    insert into public.phieutraloi
                        (ma_mau, loai_mau, ma_benh_nhan, ma_ho_so, ma_nguoi_tra_loi, ma_phien_kham, trang_thai, thoi_diem_tao)
                    values (?, 'BENH_AN', ?, ?, ?, ?, 'DANG_TRA_LOI', CURRENT_TIMESTAMP)
                    """, templateId, patientId, recordId, doctorId, sessionId);
        }
    }

    private record CreatedSession(long id, Long templateId, Long doctorId) {
    }

    private CustomTemplate lockCustomTemplate(long templateId) {
        return jdbcTemplate.query("""
                select ma_mau, loai_mau, trang_thai, pham_vi_chia_se, ma_nguoi_tao
                from public.maubieu
                where ma_mau = ?
                for share
                """, (row, index) -> new CustomTemplate(
                row.getLong("ma_mau"),
                row.getString("loai_mau"),
                row.getString("trang_thai"),
                row.getString("pham_vi_chia_se"),
                row.getObject("ma_nguoi_tao", Long.class)
        ), templateId).stream().findFirst()
                .orElseThrow(() -> new NotFoundException("Medical record template", templateId));
    }

    private record CustomTemplate(long id, String type, String status, String sharingScope, Long creatorId) {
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
