package mayday;

import mayday.entities.nguoi.TaiKhoan;
import mayday.repositories.TaiKhoanRepository;
import mayday.repositories.VaiTroRepository;
import mayday.security.AccountDetails;
import mayday.services.JwtService;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.TestInstance;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.transaction.annotation.Transactional;

import static org.junit.jupiter.api.Assertions.assertTrue;

@SpringBootTest
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
public class DoctorFunctionalityBaseTest {

    @Autowired
    private VaiTroRepository vaiTroRepository;

    @Autowired
    private TaiKhoanRepository taiKhoanRepository;

    @Autowired
    private JwtService jwtService;

    protected Long getTestDoctorId() {
        return testDoctorId;
    }

    protected TaiKhoan getTestDoctor() {
        return testDoctor;
    }

    protected String getTestDoctorJwtToken() {
        return testDoctorJwtToken;
    }

    protected String getTestPatientJwtToken() {
        return testPatientJwtToken;
    }

    private Long testDoctorId;

    private TaiKhoan testDoctor;

    private String testDoctorJwtToken;

    private String testPatientJwtToken;


    @BeforeAll
    @Transactional
    public void setup() throws Exception {
        // Setup a new doctor
        String DEFAULT_DOCTOR_ROLE_NAME = "bac_si";
        String DEFAULT_PATIENT_ROLE_NAME = "benh_nhan";
        var defaultDoctorRole = vaiTroRepository.findByTenVaiTro(DEFAULT_DOCTOR_ROLE_NAME);
        var defaultPatientRole = vaiTroRepository.findByTenVaiTro(DEFAULT_PATIENT_ROLE_NAME);
        assertTrue(defaultDoctorRole.isPresent(),
                   "Database must have a doctor role with role name: " + defaultDoctorRole + ".");
        assertTrue(defaultPatientRole.isPresent(),
                   "Database must have a patient role with role name: " + defaultPatientRole + ".");
        var testDoctor = taiKhoanRepository.findFirstByMaVaiTro(defaultDoctorRole.get().getMaVaiTro());
        assertTrue(testDoctor.isPresent(), "Database must have a doctor.");
        var testPatient = taiKhoanRepository.findFirstByMaVaiTro(defaultPatientRole.get().getMaVaiTro());
        assertTrue(testPatient.isPresent(), "Database must have a patient");
        this.testDoctor = testDoctor.get();
        testDoctorId = testDoctor.get().getMaNguoi();
        testDoctorJwtToken = jwtService.generateJwtForAccount(
                new AccountDetails(testDoctor.get())
        );
        testPatientJwtToken = jwtService.generateJwtForAccount(
                new AccountDetails(testPatient.get())
        );
    }
}
