package mayday.services.hosobenhan;

import mayday.dto.AnswerDTO;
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
import mayday.exceptions.api.NotFoundException;
import mayday.mappers.AnswerListMapper;
import mayday.repositories.HoSoBenhAnRepository;
import mayday.repositories.NhanVienRepository;
import mayday.repositories.PhienKhamRepository;
import mayday.repositories.TinhTrangNhiemTrungRepository;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.parameters.P;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;


@Service
public class MedicalRecordManagementService {

    private final HoSoBenhAnRepository medicalRecordRepository;
    private final PhienKhamRepository clinicSessionRepository;
    private final NhanVienRepository nhanVienRepository;
    private final TinhTrangNhiemTrungRepository tinhTrangNhiemTrungRepository;

    public MedicalRecordManagementService(HoSoBenhAnRepository medicalRecordRepository,
                                          PhienKhamRepository clinicSessionRepository, NhanVienRepository nhanVienRepository, TinhTrangNhiemTrungRepository tinhTrangNhiemTrungRepository) {
        this.medicalRecordRepository = medicalRecordRepository;
        this.clinicSessionRepository = clinicSessionRepository;
        this.nhanVienRepository = nhanVienRepository;
        this.tinhTrangNhiemTrungRepository = tinhTrangNhiemTrungRepository;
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
        PhienKham session = clinicSessionRepository.getPhienKhamByMaHoSo(sessionId)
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
        PhienKham session = clinicSessionRepository.getPhienKhamByMaHoSo(sessionId)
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
        PhienKham session = clinicSessionRepository.getPhienKhamByMaHoSo(recordId)
                .orElseThrow(() -> new NotFoundException("medical session", recordId));
        if (!session.getMaBacSi().equals(viewerId) && !session.getHoSoBenhAn().getMaBenhNhan().equals(viewerId))
            throw new AccessDeniedException("");
//        HoSoBenhAn medicalRecord = medicalRecordRepository.findById(recordId).orElse(null);
        return new MedicalRecordsAnswersResponse(session);
    }

    @Transactional
    public int updateMedicalRecordsAnswers(Long recordId, AnswerDTO answersDTO, Long viewerId) {
        var answers = answersDTO.getAnswers();
        PhienKham session = clinicSessionRepository.getPhienKhamByMaHoSo(recordId)
                .orElseThrow(() -> new NotFoundException("medical session", recordId));
        if (!session.getMaBacSi().equals(viewerId) && !session.getHoSoBenhAn().getMaBenhNhan().equals(viewerId))
            throw new AccessDeniedException("");


        HoSoBenhAn medicalRecord = session.getHoSoBenhAn();
//        medicalRecord.getGenericRecordInformation().updateFromListOfAnswers(answers);
        int updated = 0;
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
}
