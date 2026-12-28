package mayday.services.hosobenhan;

import mayday.annotations.SetDoctor;
import mayday.dto.requests.CreateSessionRequest;
import mayday.dto.responses.CreateSessionResponse;
import mayday.entities.bieumaukham.MauBieu;
import mayday.entities.bieumaukham.PhieuTraLoi;
import mayday.entities.hosobenhan.HoSoBenhAn;
import mayday.entities.nguoi.NhanVien;
import mayday.entities.phienkham.PhienKham;
import mayday.entities.phienkham.PhienKhamCap;
import mayday.entities.phienkham.PhienKhamMan;
import mayday.exceptions.api.InvalidParameterValueException;
import mayday.exceptions.api.NotAccessException;
import mayday.exceptions.api.NotFoundException;
import mayday.repositories.*;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.parameters.P;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.Optional;

@Service
public class SessionService {

    private final HoSoBenhAnRepository hoSoBenhAnRepository;
    private final NhanVienRepository nhanVienRepository;
    private final PhienKhamRepository phienKhamRepository;
    private final MauBieuRepository mauBieuRepository;
    private final PhieuTraLoiRepository phieuTraLoiRepository;

    public SessionService(HoSoBenhAnRepository hoSoBenhAnRepository, NhanVienRepository nhanVienRepository, PhienKhamRepository phienKhamRepository, MauBieuRepository mauBieuRepository, PhieuTraLoiRepository phieuTraLoiRepository) {
        this.hoSoBenhAnRepository = hoSoBenhAnRepository;
        this.nhanVienRepository = nhanVienRepository;
        this.phienKhamRepository = phienKhamRepository;
        this.mauBieuRepository = mauBieuRepository;
        this.phieuTraLoiRepository = phieuTraLoiRepository;
    }

    @SetDoctor
    @PreAuthorize("hasRole('doctor')")
    @Transactional
    public CreateSessionResponse createSession(Long medicalRecordId, CreateSessionRequest data, Long doctorId) {
        HoSoBenhAn hoSoBenhAn = hoSoBenhAnRepository.findById(medicalRecordId).orElseThrow(() -> new NotFoundException("medical record", medicalRecordId));
        if (!hoSoBenhAn.getTrangThai().equals("in_progress")) {
            throw new InvalidParameterValueException("Medical record must be in progress to be able to create session");
        }
        NhanVien bacSi = nhanVienRepository.findById(doctorId).orElseThrow(() -> new NotFoundException("doctor", doctorId));
        MauBieu mauBieu = mauBieuRepository.findById(data.templateId()).orElseThrow(() -> new NotFoundException("template", data.templateId()));
        PhienKham phienKham = new PhienKham();
        phienKham.setHoSoBenhAn(hoSoBenhAn);
        phienKham.setBacSi(nhanVienRepository.findById(doctorId).orElseThrow(() -> new NotFoundException("doctor", doctorId)));
        phienKham.setLoaiBenhAn(hoSoBenhAn.getLoaiBenhAn());
        phienKham.setLoaiPhienKham(data.sessionType() == null || data.sessionType().isBlank() ? hoSoBenhAn.getLoaiBenhAn() : data.sessionType());
        phienKham.setNgayKham(Optional.ofNullable(data.date()).orElse(LocalDate.now()));
        phienKham.setMaPhongKham(data.roomId());
        phienKham.setMauBieu(mauBieu);

        phienKham.setLanKhamThu(phienKhamRepository.countByMaHoSo(medicalRecordId) + 1);
        var savedSession = phienKhamRepository.save(phienKham);


        if ("CAP".equals(hoSoBenhAn.getLoaiBenhAn())) {
            PhienKhamCap phienKhamCap = new PhienKhamCap();
            phienKhamCap.setMaPhienKham(savedSession.getMaPhienKham());
            savedSession.setPhienKhamCap(phienKhamCap);
        } else {
            PhienKhamMan phienKhamMan = new PhienKhamMan();
            phienKhamMan.setMaPhienKham(savedSession.getMaPhienKham());
            savedSession.setPhienKhamMan(phienKhamMan);
        }
        phienKhamRepository.save(savedSession);
        PhieuTraLoi phieuTraLoi = new PhieuTraLoi();
        phieuTraLoi.setPhienKham(savedSession);
        phieuTraLoi.setHoSoBenhAn(hoSoBenhAn);
        phieuTraLoi.setNguoiTraLoi(bacSi.getNguoi());
        phieuTraLoi.setMauBieu(mauBieu);
        phieuTraLoi.setBenhNhan(hoSoBenhAn.getBenhNhan());
        phieuTraLoiRepository.save(phieuTraLoi);
        return new CreateSessionResponse(medicalRecordId,
                                         savedSession.getMaPhienKham(),
                                         savedSession.getMaPhongKham(),
                                         savedSession.getNgayKham(),
                                         data.templateId(),
                                         savedSession.getLoaiPhienKham()
        );

    }
}
