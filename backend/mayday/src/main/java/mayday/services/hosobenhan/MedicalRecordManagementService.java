package mayday.services.hosobenhan;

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
import mayday.repositories.TinhTrangNhiemTrungRepository;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.core.Authentication;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.parameters.P;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.ObjectMapper;

import java.util.List;


@Service
public class MedicalRecordManagementService {

    private final HoSoBenhAnRepository medicalRecordRepository;
    private final PhienKhamRepository clinicSessionRepository;
    private final NhanVienRepository nhanVienRepository;
    private final TinhTrangNhiemTrungRepository tinhTrangNhiemTrungRepository;
    private final PreVisitFormService preVisitFormService;
    private final JdbcTemplate jdbcTemplate;
    private final ObjectMapper objectMapper;

    public MedicalRecordManagementService(HoSoBenhAnRepository medicalRecordRepository,
                                          PhienKhamRepository clinicSessionRepository,
                                          NhanVienRepository nhanVienRepository,
                                          TinhTrangNhiemTrungRepository tinhTrangNhiemTrungRepository,
                                          PreVisitFormService preVisitFormService,
                                          JdbcTemplate jdbcTemplate,
                                          ObjectMapper objectMapper) {
        this.medicalRecordRepository = medicalRecordRepository;
        this.clinicSessionRepository = clinicSessionRepository;
        this.nhanVienRepository = nhanVienRepository;
        this.tinhTrangNhiemTrungRepository = tinhTrangNhiemTrungRepository;
        this.preVisitFormService = preVisitFormService;
        this.jdbcTemplate = jdbcTemplate;
        this.objectMapper = objectMapper;
    }

    private void updateMedicalRecordStatus(Long recordId, String newStatus) {
        HoSoBenhAn record = medicalRecordRepository.findById(recordId).orElse(null);
        if (record == null) return;
        record.setTrangThai(newStatus);
        medicalRecordRepository.save(record);
    }


    @Transactional
    @PreAuthorize("hasRole('doctor')")
    public SetAcceptMedicalRecordsResponse setAcceptMedicalRecords(Long sessionId, Long doctorId) {
        PhienKham session = clinicSessionRepository.findFirstByMaHoSoOrderByNgayKhamDescMaPhienKhamDesc(sessionId)
                .orElseThrow(() -> new NotFoundException("medical session", sessionId));
        NhanVien doctor = nhanVienRepository.findById(doctorId)
                .orElseThrow(() -> new NotFoundException("doctor", doctorId));
        HoSoBenhAn medicalRecord = session.getHoSoBenhAn();
        if (medicalRecord.getTrangThai().equals("in_progress"))
            throw new ActionDoneException();
        if (!medicalRecord.getTrangThai().equals("pending"))
            throw new InvalidParameterValueException();
        medicalRecord.setTrangThai("in_progress");
        session.setBacSi(doctor);
        medicalRecordRepository.save(medicalRecord);
        // TODO: cập nhật mã bác sĩ trong phiên khám tùy theo người dùng gọi API
        return new SetAcceptMedicalRecordsResponse(medicalRecord, doctorId);
    }

    @Transactional
    @PreAuthorize("hasRole('doctor')")
    public CreditMedicalRecordsResponse creditMedicalRecords(
            Long sessionId,
            String status,
            String instruction,
            Long doctorId
    ) {
        PhienKham session = clinicSessionRepository.findFirstByMaHoSoOrderByNgayKhamDescMaPhienKhamDesc(sessionId)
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
        return new MedicalRecordsAnswersResponse(session, !patient && record.isInProgress(),
                preVisitFormService.read(recordId, false, false).orElse(null));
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
        PhienKham session = latestSession(recordId, viewer, viewerId, false);
        if (!record.isInProgress()) {
            throw PreVisitFormService.closedForm();
        }
        List<Answer> answers = request.answers().stream()
                .map(answer -> new Answer(answer.questionId(), answer.value() == null || answer.value().isNull()
                        ? null : objectMapper.convertValue(answer.value(), Object.class)))
                .toList();
        HoSoBenhAn medicalRecord = session.getHoSoBenhAn();
        int updated = 0;
        if (medicalRecord.getGenericRecordInformation() == null) {
            medicalRecord.setGenericRecordInformation(new GenericRecordInformation());
        }
        updated += AnswerListMapper.updateFromAnswers(GenericRecordInformation.class, medicalRecord.getGenericRecordInformation(), QuestionPrefix.HANH_CHINH.toString(), answers);
        if (medicalRecord.getLoaiBenhAn().equals("CAP")) {
            BenhAnMayDayCap acuteRecord = medicalRecord.getBenhAnMayDayCap();
            PhienKhamCap acuteSession = session.getPhienKhamCap();
            if (acuteRecord.getAcuteRecordInformation() == null)
                acuteRecord.setAcuteRecordInformation(new AcuteRecordInformation());
            if (acuteRecord.getInfectionStatus() == null) {
                acuteRecord.getTinhTrangNhiemTrung().setInfectionStatus(new InfectionStatus());
            }
            if (acuteSession.getThongTinKhamCap() == null)
                acuteSession.setThongTinKhamCap(new AcuteSessionInformation());

            updated += AnswerListMapper.updateFromAnswers(AcuteRecordInformation.class, acuteRecord.getAcuteRecordInformation(), QuestionPrefix.BENH_AN_CAP.toString(), answers);
            updated += AnswerListMapper.updateFromAnswers(InfectionStatus.class, acuteRecord.getInfectionStatus(), QuestionPrefix.NHIEM_TRUNG.toString(), answers);
            updated += AnswerListMapper.updateFromAnswers(AcuteSessionInformation.class, acuteSession.getThongTinKhamCap(), QuestionPrefix.TRIEU_CHUNG_LAM_SANG.toString(), answers);
        } else {
            BenhAnMayDayMan chronicRecord = medicalRecord.getBenhAnMayDayMan();
            PhienKhamMan chronicSession = session.getPhienKhamMan();
            if (chronicRecord.getChronicRecordInformation() == null)
                chronicRecord.setChronicRecordInformation(new ChronicRecordInformation());
            if (chronicRecord.getClinicHistoryDetail() == null) {
                chronicRecord.getBenhSuCacDotBenhTruoc().setClinicHistoryDetail(new ClinicHistoryDetail());
            }
            if (chronicRecord.getPersonalMedicalHistory() == null) {
                chronicRecord.getTienSuBanThan().setPersonalMedicalHistory(new PersonalMedicalHistory());
            }
            if (chronicSession.getThongTinKhamMan() == null) {
                chronicSession.setThongTinKhamMan(new ChronicSessionInformation());
            }
            updated += AnswerListMapper.updateFromAnswers(ChronicRecordInformation.class, chronicRecord.getChronicRecordInformation(), QuestionPrefix.BENH_AN_MAN.toString(), answers);
            updated += AnswerListMapper.updateFromAnswers(ClinicHistoryDetail.class, chronicRecord.getClinicHistoryDetail(), QuestionPrefix.BENH_SU.toString(), answers);
            updated += AnswerListMapper.updateFromAnswers(PersonalMedicalHistory.class, chronicRecord.getPersonalMedicalHistory(), QuestionPrefix.TIEN_SU_BAN_THAN.toString(), answers);
            updated += AnswerListMapper.updateFromAnswers(ChronicSessionInformation.class, chronicSession.getThongTinKhamMan(), QuestionPrefix.BENH_AN_MAN.toString(), answers);
        }
        medicalRecordRepository.save(medicalRecord);
        return updated;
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
        PhienKham session = clinicSessionRepository.findFirstByMaHoSoOrderByNgayKhamDescMaPhienKhamDesc(recordId)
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
