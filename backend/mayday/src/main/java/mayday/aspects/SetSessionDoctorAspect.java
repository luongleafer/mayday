package mayday.aspects;

import lombok.extern.slf4j.Slf4j;
import mayday.repositories.MauBieuRepository;
import mayday.repositories.NhanVienRepository;
import org.aspectj.lang.annotation.Aspect;
import org.aspectj.lang.annotation.Before;
import org.springframework.stereotype.Component;

@Slf4j
@Aspect
@Component
public class SetSessionDoctorAspect {

    private final NhanVienRepository nhanVienRepository;

    public SetSessionDoctorAspect(NhanVienRepository nhanVienRepository) {
        this.nhanVienRepository = nhanVienRepository;
    }

    @Before("@annotation(mayday.annotations.SetDoctor) && args(.., doctorId)")
    public void setSessionDoctorId(Long doctorId) {
        log.info("Set current doctor to: {}", doctorId);
        nhanVienRepository.setSessionDoctor(doctorId);
    }
}
