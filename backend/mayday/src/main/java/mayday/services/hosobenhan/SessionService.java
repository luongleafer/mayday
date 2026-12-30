package mayday.services.hosobenhan;

import lombok.RequiredArgsConstructor;
import mayday.annotations.SetDoctor;
import mayday.dto.requests.CreateSessionRequest;
import mayday.dto.requests.FinishSessionRequest;
import mayday.dto.responses.CreateSessionResponse;
import mayday.dto.responses.FinishSessionResponse;
import mayday.entities.bieumaukham.PhieuTraLoi;
import mayday.entities.bieumaukham.TrangThaiPhieuType;
import mayday.entities.hosobenhan.HoSoBenhAn;
import mayday.entities.phienkham.PhienKham;
import mayday.exceptions.MedicalRecordException;
import mayday.exceptions.api.InvalidParameterValueException;
import mayday.exceptions.api.NotFoundException;
import mayday.repositories.HoSoBenhAnRepository;
import mayday.repositories.NhanVienRepository;
import mayday.repositories.PhienKhamRepository;
import mayday.repositories.PhieuTraLoiRepository;
import mayday.services.notifications.BusinessNotificationService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;

@Service
@RequiredArgsConstructor
public class SessionService {
    private final HoSoBenhAnRepository medicalRecordRepository;
    private final NhanVienRepository staffRepository;
    private final PhienKhamRepository sessionRepository;
    private final PhieuTraLoiRepository answerFormRepository;
    private final JdbcTemplate jdbcTemplate;

    @Autowired(required = false)
    private BusinessNotificationService businessNotificationService;

    @PreAuthorize("hasRole('doctor')")
    @Transactional
    public CreateSessionResponse createSession(Long recordId, CreateSessionRequest request, Long doctorId) {
        jdbcTemplate.query("select ma_ho_so from public.hosobenhan where ma_ho_so = ? for update",
                           (row, index) -> row.getLong(1), recordId);
        HoSoBenhAn record = medicalRecordRepository.findById(recordId)
                .orElseThrow(() -> new NotFoundException("medical record", recordId));
        if (!"in_progress".equals(record.getTrangThai())) {
            throw new InvalidParameterValueException("Medical record must be in progress to create a session");
        }
        Long assignedDoctor = sessionRepository.findFirstByMaHoSoOrderByLanKhamThuDesc(recordId)
                .orElseThrow(() -> new NotFoundException("accepted session for record", recordId)).getMaBacSi();
        if (!doctorId.equals(assignedDoctor)
                || request.assignedDoctorId() != null && !doctorId.equals(request.assignedDoctorId())) {
            throw MedicalRecordException.forbidden();
        }
        CreateSessionResponse response = insertSession(record, request, doctorId);
        if (businessNotificationService != null) {
            int visitNumber = sessionRepository.findById(response.sessionId())
                    .map(PhienKham::getLanKhamThu)
                    .orElse(1);
            businessNotificationService.onSessionCreated(recordId, response.sessionId(), record.getMaBenhNhan(), visitNumber);
            if (request.followUpDate() != null) {
                businessNotificationService.onFollowUpDateChanged(
                        recordId, response.sessionId(), record.getMaBenhNhan(), request.followUpDate(), false);
            }
        }
        return response;
    }

    @PreAuthorize("hasRole('doctor')")
    @Transactional
    public LocalDate updateFollowUpDate(Long sessionId, LocalDate followUpDate, Long doctorId) {
        if (followUpDate == null) {
            throw new InvalidParameterValueException("follow_up_date is required");
        }
        PhienKham session = sessionRepository.findById(sessionId)
                .orElseThrow(() -> new NotFoundException("medical session", sessionId));
        if (!doctorId.equals(session.getMaBacSi())) {
            throw MedicalRecordException.forbidden();
        }
        if (session.getNgayKham() != null && followUpDate.isBefore(session.getNgayKham())) {
            throw new InvalidParameterValueException("follow_up_date cannot be before visit date");
        }
        boolean existed = session.getNgayHenTaiKham() != null;
        if (!followUpDate.equals(session.getNgayHenTaiKham())) {
            session.setNgayHenTaiKham(followUpDate);
            sessionRepository.save(session);
            if (businessNotificationService != null && session.getHoSoBenhAn() != null) {
                businessNotificationService.onFollowUpDateChanged(
                        session.getMaHoSo(),
                        sessionId,
                        session.getHoSoBenhAn().getMaBenhNhan(),
                        followUpDate,
                        existed
                );
            }
        }
        return followUpDate;
    }

    // The caller holds the medical record lock and owns the surrounding transaction.
    CreateSessionResponse insertSession(HoSoBenhAn record, CreateSessionRequest request, Long doctorId) {
        Long recordId = record.getMaHoSo();
        int visitNumber = sessionRepository.findFirstByMaHoSoOrderByLanKhamThuDesc(recordId)
                .map(session -> session.getLanKhamThu() + 1).orElse(1);
        String type = record.getLoaiBenhAn();
        boolean custom = "TUY_CHINH".equals(type);
        Long templateId = request.templateId();
        if (custom) {
            if (templateId == null && visitNumber == 1) {
                templateId = record.getMaMauBanDau();
            }
            if (templateId == null || visitNumber == 1 && !templateId.equals(record.getMaMauBanDau())) {
                throw new InvalidParameterValueException("Select the template assigned to this session");
            }
            staffRepository.setSessionDoctor(doctorId);
            if (jdbcTemplate.queryForObject("select public.fn_bac_si_hien_tai()", Long.class) == null) {
                throw MedicalRecordException.forbidden();
            }
            boolean available = Boolean.TRUE.equals(jdbcTemplate.queryForObject("""
                                                                                        select exists (select 1 from public.maubieu
                                                                                        where ma_mau = ? and loai_mau = 'BENH_AN'
                                                                                          and (trang_thai = 'DANG_DUNG' or ?)
                                                                                          and (pham_vi_chia_se = 'CONG_KHAI' or ma_nguoi_tao = ?))
                                                                                        """, Boolean.class, templateId, visitNumber == 1, doctorId));
            if (!available) {
                throw new InvalidParameterValueException("Medical record template is unavailable");
            }
        } else if (templateId != null) {
            throw new InvalidParameterValueException("CAP and MAN sessions use the fixed clinical form");
        }

        LocalDate date = request.date() == null ? LocalDate.now() : request.date();
        String sessionType = request.sessionType() == null || request.sessionType().isBlank()
                ? type : request.sessionType();
        Long sessionId = jdbcTemplate.queryForObject("""
                                                             insert into public.phienkham
                                                                 (ma_ho_so, ma_bac_si, ma_phong_kham, loai_benh_an, ngay_kham, lan_kham_thu, loai_phien_kham, ma_mau, ngay_hen_tai_kham)
                                                             values (?, ?, ?, ?, ?, ?, ?, ?, ?) returning ma_phien_kham
                                                             """, Long.class, recordId, doctorId, request.roomId(), type, date, visitNumber, sessionType, templateId, request.followUpDate());
        switch (type) {
            case "CAP" -> jdbcTemplate.update("insert into public.phienkhamcap (ma_phien_kham) values (?)", sessionId);
            case "MAN" -> jdbcTemplate.update("insert into public.phienkhamman (ma_phien_kham) values (?)", sessionId);
            case "TUY_CHINH" -> jdbcTemplate.update("""
                                                            insert into public.phieutraloi (ma_mau, ma_benh_nhan, ma_ho_so, ma_nguoi_tra_loi, ma_phien_kham)
                                                            values (?, ?, ?, ?, ?)
                                                            """, templateId, record.getMaBenhNhan(), recordId, doctorId, sessionId);
            default -> throw new InvalidParameterValueException("Unsupported medical record type");
        }
        return new CreateSessionResponse(recordId, sessionId, request.roomId(), date, templateId, sessionType);
    }

    @PreAuthorize("hasRole('doctor')")
    @Transactional
    @SetDoctor
    public FinishSessionResponse finishSession(Long sessionId, FinishSessionRequest request, Long doctorId) {
        if (sessionId == null || sessionId <= 0) {
            throw new InvalidParameterValueException("Invalid session id");
        }
        Long recordId = jdbcTemplate.query(
                "select ma_ho_so from public.phienkham where ma_phien_kham = ?",
                (row, index) -> row.getLong(1),
                sessionId
        ).stream().findFirst().orElseThrow(() -> new NotFoundException("medical session", sessionId));

        jdbcTemplate.query(
                "select ma_ho_so from public.hosobenhan where ma_ho_so = ? for update",
                (row, index) -> row.getLong(1),
                recordId
        );

        PhienKham session = sessionRepository.findById(sessionId)
                .orElseThrow(() -> new NotFoundException("medical session", sessionId));
        if (doctorId == null || !doctorId.equals(session.getMaBacSi())) {
            throw MedicalRecordException.forbidden();
        }
        HoSoBenhAn record = session.getHoSoBenhAn();
        if (record == null || !"in_progress".equals(record.getTrangThai())) {
            throw new InvalidParameterValueException("Medical record must be in progress to finish a session");
        }

        FinishSessionRequest payload = request == null
                ? new FinishSessionRequest(null, null, null, null)
                : request;
        session.setNgayHenTaiKham(payload.nextDate());
        session.setTomTatBuoiKham(payload.summary());
        session.setHuongXuTriLanSau(payload.planned());
        session.setDanDo(payload.instruction());
        sessionRepository.save(session);

        OffsetDateTime finishedAt = OffsetDateTime.now();
        List<PhieuTraLoi> answerForms = answerFormRepository.findByMaPhienKham(sessionId);
        int submittedCount = 0;
        for (PhieuTraLoi form : answerForms) {
            if (form.getTrangThai() != TrangThaiPhieuType.DA_NOP || form.getThoiDiemNop() == null) {
                form.setTrangThai(TrangThaiPhieuType.DA_NOP);
                OffsetDateTime submittedAt = form.getThoiDiemTao() != null && finishedAt.isBefore(form.getThoiDiemTao())
                        ? form.getThoiDiemTao()
                        : finishedAt;
                form.setThoiDiemNop(submittedAt);
                submittedCount++;
            }
        }
        if (!answerForms.isEmpty()) {
            answerFormRepository.saveAll(answerForms);
        }
        answerFormRepository.flush();

        return new FinishSessionResponse(
                session.getMaPhienKham(),
                session.getMaHoSo(),
                session.getNgayHenTaiKham(),
                session.getTomTatBuoiKham(),
                session.getHuongXuTriLanSau(),
                session.getDanDo(),
                submittedCount,
                finishedAt
        );
    }
}
