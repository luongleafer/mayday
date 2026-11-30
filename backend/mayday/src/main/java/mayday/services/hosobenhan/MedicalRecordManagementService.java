package mayday.services.hosobenhan;

import mayday.dto.responses.ApiResponse;
import mayday.dto.responses.MedicalRecordsAnswersResponse;
import mayday.dto.responses.CreditMedicalRecordsResponse;
import mayday.dto.responses.SetAcceptMedicalRecordsResponse;
import mayday.entities.hosobenhan.*;
import mayday.entities.phienkham.*;
import mayday.entities.qa.Answer;
import mayday.entities.qa.QuestionPrefix;
import mayday.exceptions.ActionDoneException;
import mayday.exceptions.InvalidAnswerException;
import mayday.exceptions.InvalidParameterValueException;
import mayday.exceptions.NotFoundException;
import mayday.mappers.AnswerListMapper;
import mayday.repositories.HoSoBenhAnRepository;
import mayday.repositories.PhienKhamRepository;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;


@Service
public class MedicalRecordManagementService {

    private final HoSoBenhAnRepository medicalRecordRepository;
    private final PhienKhamRepository clinicSessionRepository;

    public MedicalRecordManagementService(HoSoBenhAnRepository medicalRecordRepository,
                                          PhienKhamRepository clinicSessionRepository) {
        this.medicalRecordRepository = medicalRecordRepository;
        this.clinicSessionRepository = clinicSessionRepository;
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
        PhienKham session = clinicSessionRepository.findById(sessionId)
                .orElseThrow(() -> new NotFoundException("medical session", sessionId));
        if (!session.getMaBacSi().equals(doctorId)) throw new AccessDeniedException("");
        HoSoBenhAn medicalRecord = session.getHoSoBenhAn();
        if (medicalRecord.getTrangThai().equals("in_progress"))
            throw new ActionDoneException();
        if (!medicalRecord.getTrangThai().equals("pending"))
            throw new InvalidParameterValueException();
        medicalRecord.setTrangThai("in_progress");
        medicalRecordRepository.save(medicalRecord);
        // TODO: cập nhật mã bác sĩ trong phiên khám tùy theo người dùng gọi API
        return new SetAcceptMedicalRecordsResponse(medicalRecord);
    }

    @Transactional
    @PreAuthorize("hasRole('doctor')")
    public CreditMedicalRecordsResponse creditMedicalRecords(
            Long sessionId,
            String status,
            String instruction,
            Long doctorId
    ) {
        PhienKham session = clinicSessionRepository.findById(sessionId)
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

    @Transactional
    public MedicalRecordsAnswersResponse getMedicalRecordsAnswers(Long recordId, Long viewerId) {
        PhienKham session = clinicSessionRepository.findById(recordId)
                .orElseThrow(() -> new NotFoundException("medical session", recordId));
        if (!session.getMaBacSi().equals(viewerId)) throw new AccessDeniedException("");
        if (!session.getHoSoBenhAn().getMaBenhNhan().equals(viewerId)) throw new AccessDeniedException("");
//        HoSoBenhAn medicalRecord = medicalRecordRepository.findById(recordId).orElse(null);
        return new MedicalRecordsAnswersResponse(session);
    }

    @Transactional
    public int updateMedicalRecordsAnswers(Long recordId, List<Answer> answers, Long viewerId) {

        PhienKham session = clinicSessionRepository.findById(recordId)
                .orElseThrow(() -> new NotFoundException("medical session", recordId));
        if (!session.getMaBacSi().equals(viewerId)) throw new AccessDeniedException("");
        if (!session.getHoSoBenhAn().getMaBenhNhan().equals(viewerId)) throw new AccessDeniedException("");


        HoSoBenhAn medicalRecord = session.getHoSoBenhAn();
//        medicalRecord.getGenericRecordInformation().updateFromListOfAnswers(answers);
        int updated = 0;
        updated += AnswerListMapper.updateFromAnswers(GenericRecordInformation.class, medicalRecord.getGenericRecordInformation(), QuestionPrefix.HANH_CHINH.toString(), answers);
        if (medicalRecord.getLoaiBenhAn().equals("CAP")) {
            BenhAnMayDayCap acuteRecord = medicalRecord.getBenhAnMayDayCap();
            PhienKhamCap acuteSession = session.getPhienKhamCap();
            updated += AnswerListMapper.updateFromAnswers(AcuteRecordInformation.class, acuteRecord.getAcuteRecordInformation(), QuestionPrefix.BENH_AN_CAP.toString(), answers);
            updated += AnswerListMapper.updateFromAnswers(InfectionStatus.class, acuteRecord.getInfectionStatus(), QuestionPrefix.NHIEM_TRUNG.toString(), answers);
            updated += AnswerListMapper.updateFromAnswers(AcuteSessionInformation.class, acuteSession.getThongTinKhamCap(), QuestionPrefix.TRIEU_CHUNG_LAM_SANG.toString(), answers);
        } else {
            BenhAnMayDayMan chronicRecord = medicalRecord.getBenhAnMayDayMan();
            PhienKhamMan chronicSession = session.getPhienKhamMan();
            updated += AnswerListMapper.updateFromAnswers(ChronicRecordInformation.class, chronicRecord.getChronicRecordInformation(), QuestionPrefix.BENH_AN_MAN.toString(), answers);
            updated += AnswerListMapper.updateFromAnswers(ClinicHistoryDetail.class, chronicRecord.getClinicHistoryDetail(), QuestionPrefix.BENH_SU.toString(), answers);
            updated += AnswerListMapper.updateFromAnswers(PersonalMedicalHistory.class, chronicRecord.getPersonalMedicalHistory(), QuestionPrefix.TIEN_SU_BAN_THAN.toString(), answers);
            updated += AnswerListMapper.updateFromAnswers(ChronicSessionInformation.class, chronicSession.getThongTinKhamMan(), QuestionPrefix.BENH_AN_MAN.toString(), answers);
        }
        return updated;
    }
}
