package mayday.forms;

import mayday.repositories.NhanVienRepository;
import mayday.repositories.TaiKhoanRepository;
import mayday.repositories.VaiTroRepository;
import org.junit.jupiter.api.Test;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.transaction.annotation.Transactional;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Kiểm tra phương thức đặt mã bác sĩ hiện tại trong database.
 */
@DataJpaTest(properties = {"spring.jpa.hibernate.ddl-auto=none"})
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@ComponentScan(basePackages = {"mayday.configurations", "mayday.security"})
public class SetCurrentDoctorTest {

    private static final Logger log = LoggerFactory.getLogger(SetCurrentDoctorTest.class);
    @Autowired
    private NhanVienRepository nhanVienRepository;

    @Autowired
    private TaiKhoanRepository taiKhoanRepository;

    @Autowired
    private VaiTroRepository vaiTroRepository;


    @Test
    @Transactional
    public void setCurrentDoctorTestUpdateParameterInTheCurrentSession() {
        String DEFAULT_DOCTOR_ROLE_NAME = "bac_si";
        var defaultDoctorRole = vaiTroRepository.findByTenVaiTro(DEFAULT_DOCTOR_ROLE_NAME);
        assertTrue(defaultDoctorRole.isPresent(), "Database must have a doctor role with role name: " + defaultDoctorRole + ".");
        var testDoctor = taiKhoanRepository.findFirstByMaVaiTro(defaultDoctorRole.get().getMaVaiTro());
        assertTrue(testDoctor.isPresent(), "Database must have a doctor.");
        nhanVienRepository.setSessionDoctor(testDoctor.get().getMaNguoi());
        assertEquals(testDoctor.get().getMaNguoi(), nhanVienRepository.getSessionDoctor());
    }

}
