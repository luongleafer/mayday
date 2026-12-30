package mayday.rxlab;

import static org.hamcrest.Matchers.hasSize;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import mayday.entities.hosobenhan.HoSoBenhAn;
import mayday.entities.nguoi.BenhNhan;
import mayday.entities.nguoi.Gender;
import mayday.entities.nguoi.Nguoi;
import mayday.entities.nguoi.NhanVien;
import mayday.entities.thuoc.Thuoc;
import mayday.entities.xetnghiem.ChiTietPhieuXetNghiem;
import mayday.entities.xetnghiem.KetQuaXetNghiem;
import mayday.entities.xetnghiem.PhieuYeuCauXetNghiem;
import mayday.repositories.BenhNhanRepository;
import mayday.repositories.HoSoBenhAnRepository;
import mayday.repositories.KetQuaXetNghiemRepository;
import mayday.repositories.NguoiRepository;
import mayday.repositories.NhanVienRepository;
import mayday.repositories.PhieuYeuCauXetNghiemRepository;
import mayday.repositories.ThuocRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

@SpringBootTest(properties = {
        "spring.config.import=",
        "spring.datasource.url=jdbc:h2:mem:rxlab-tests;DB_CLOSE_DELAY=-1",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.jpa.hibernate.ddl-auto=create-drop"
})
@AutoConfigureMockMvc
class PrescriptionAndLabApiTests {

    private static final String PRESCRIPTIONS = "/api/v1/prescriptions";
    private static final String LAB_REQUESTS = "/api/v1/lab-requests";
    private static final String LAB_RESULTS = "/api/v1/lab-results";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JdbcTemplate jdbc;

    @Autowired
    private NguoiRepository nguoiRepository;

    @Autowired
    private NhanVienRepository nhanVienRepository;

    @Autowired
    private BenhNhanRepository benhNhanRepository;

    @Autowired
    private HoSoBenhAnRepository hoSoBenhAnRepository;

    @Autowired
    private ThuocRepository thuocRepository;

    @Autowired
    private PhieuYeuCauXetNghiemRepository phieuYeuCauXetNghiemRepository;

    @Autowired
    private KetQuaXetNghiemRepository ketQuaXetNghiemRepository;

    private Long recordId;
    private Long doctorId;
    private Long otherDoctorId;
    private Long patientId;

    @BeforeEach
    void setUp() {
        // H2 không hiểu kiểu "interval" của entity BenhAnMayDayCap (PostgreSQL),
        // nên bảng này không được Hibernate tạo. Tạo thủ công để HoSoBenhAn load được.
        jdbc.execute("""
                CREATE TABLE IF NOT EXISTS benhanmaydaycap (
                    ma_ho_so BIGINT PRIMARY KEY,
                    nhap_vien BOOLEAN,
                    cd_soc_phan_ve BOOLEAN,
                    cd_phan_ve BOOLEAN,
                    cd_may_day_cap_nang BOOLEAN,
                    cd_may_day_cap_thong_thuong BOOLEAN,
                    tien_su_benh_nen_da VARCHAR(255),
                    tien_su_benh_nen_ho_hap VARCHAR(255),
                    tien_su_benh_nen_tuan_hoan VARCHAR(255),
                    tien_su_benh_tim_mach_ghi_ro VARCHAR(255),
                    tien_su_benh_tieu_hoa_man_tinh_ghi_ro VARCHAR(255),
                    tien_su_benh_nen_tieu_hoa VARCHAR(255),
                    nhom_yeu_to_nghi_ngo VARCHAR(255),
                    co_nghi_ngo_dot_nay BOOLEAN,
                    ten_yeu_to_nghi_ngo VARCHAR(255),
                    loai_tien_su VARCHAR(255),
                    da_tung_phan_ung_truoc_day BOOLEAN,
                    thoi_gian_tiep_xuc_den_khoi_phat INTERVAL DAY TO SECOND,
                    thoi_gian_keo_dai_tb INTERVAL DAY TO SECOND,
                    dot_gan_nhat_cach INTERVAL DAY TO SECOND,
                    tien_su_phan_ve_ghi_ro VARCHAR(255),
                    tien_su_di_ung_ghi_ro VARCHAR(255),
                    da_dieu_tri_benh_dot_nay BOOLEAN,
                    tuoi_lan_dau_bi_benh INTEGER,
                    so_lan_may_day_cap_truoc INTEGER,
                    benh_phu VARCHAR(255),
                    loai_benh_an VARCHAR(255) DEFAULT 'CAP',
                    thoi_diem_cap_nhat TIMESTAMP(6) WITH TIME ZONE DEFAULT CURRENT_TIMESTAMP NOT NULL
                )
                """);
        jdbc.execute("DELETE FROM ketquaxetnghiem");
        jdbc.execute("DELETE FROM chitietphieuxetnghiem");
        jdbc.execute("DELETE FROM phieuyeucauxetnghiem");
        jdbc.execute("DELETE FROM chitietdonthuoc");
        jdbc.execute("DELETE FROM donthuoc");
        jdbc.execute("DELETE FROM phienkham");
        jdbc.execute("DELETE FROM hosobenhan");
        jdbc.execute("DELETE FROM benhnhan");
        jdbc.execute("DELETE FROM nhanvien");
        jdbc.execute("DELETE FROM nguoi");
        jdbc.execute("DELETE FROM thuoc");

        doctorId = createDoctor("Bac si 3", "0900000003");
        otherDoctorId = createDoctor("Bac si 4", "0900000004");
        patientId = createPatient("Benh nhan A", "0900000005");
        createPatient("Benh nhan B", "0900000006");

        HoSoBenhAn record = new HoSoBenhAn();
        record.setBenhNhan(benhNhanRepository.findById(patientId).orElseThrow());
        record.setLoaiBenhAn("CAP");
        record.setTrangThai("in_progress");
        record = hoSoBenhAnRepository.save(record);
        recordId = record.getMaHoSo();

        // Hồ sơ đang khám và được phân công cho bác sĩ chính; bác sĩ khác không được phân công.
        jdbc.update("INSERT INTO phienkham (ma_ho_so, ma_bac_si, lan_kham_thu) VALUES (?, ?, ?)",
                recordId, doctorId, 1);

        thuocRepository.save(Thuoc.builder()
                .maThuoc("TH001")
                .tenThuoc("Cetirizine 10mg")
                .hoatChat("Cetirizine")
                .build());
        thuocRepository.save(Thuoc.builder()
                .maThuoc("TH002")
                .tenThuoc("Fexofenadine 180mg")
                .hoatChat("Fexofenadine")
                .build());
    }

    // =========================================================================
    // rx01: create_prescription
    // =========================================================================

    @Test
    void rx01_createPrescription_success() throws Exception {
        String body = """
                {
                    "medical_record_id": "%d",
                    "note": "Uống đúng giờ",
                    "items": [
                        {
                            "medicine_name": "Cetirizine 10mg",
                            "dosage": "1 viên",
                            "frequency": "1 lần/ngày",
                            "duration": "7 ngày",
                            "instruction": "Uống sau ăn tối"
                        },
                        {
                            "medicine_name": "Fexofenadine 180mg",
                            "dosage": "1 viên",
                            "frequency": "1 lần/ngày",
                            "duration": "5 ngày",
                            "instruction": "Uống sáng"
                        }
                    ]
                }
                """.formatted(recordId);

        mockMvc.perform(post(PRESCRIPTIONS)
                        .with(actor(doctorId, "doctor"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.code").value("1000"))
                .andExpect(jsonPath("$.message").value("OK"))
                .andExpect(jsonPath("$.data.prescription_id").isNotEmpty())
                .andExpect(jsonPath("$.data.medical_record_id").value(String.valueOf(recordId)))
                .andExpect(jsonPath("$.data.created_by").value(String.valueOf(doctorId)))
                .andExpect(jsonPath("$.data.total_medicines").value("2"))
                .andExpect(jsonPath("$.data.items", hasSize(2)))
                .andExpect(jsonPath("$.data.items[0].medicine_name").value("Cetirizine 10mg"))
                .andExpect(jsonPath("$.data.items[0].dosage").value("1 viên"))
                .andExpect(jsonPath("$.data.items[0].frequency").value("1 lần/ngày"));
    }

    @Test
    void rx01_emptyMedicines_shouldReturn1002() throws Exception {
        String body = """
                {
                    "medical_record_id": "%d",
                    "items": []
                }
                """.formatted(recordId);

        mockMvc.perform(post(PRESCRIPTIONS)
                        .with(actor(doctorId, "doctor"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("1002"))
                .andExpect(jsonPath("$.message").value("Medicines list cannot be empty"));
    }

    @Test
    void rx01_missingMedicineName_shouldReturn1002() throws Exception {
        String body = """
                {
                    "medical_record_id": "%d",
                    "items": [
                        {
                            "medicine_name": "   ",
                            "dosage": "10mg"
                        }
                    ]
                }
                """.formatted(recordId);

        mockMvc.perform(post(PRESCRIPTIONS)
                        .with(actor(doctorId, "doctor"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("1002"))
                .andExpect(jsonPath("$.message").value("Medicine name is required"));
    }

    @Test
    void rx01_unknownMedicine_shouldReturn1004() throws Exception {
        String body = """
                {
                    "medical_record_id": "%d",
                    "items": [
                        {
                            "medicine_name": "Thuoc khong ton tai",
                            "dosage": "1 viên"
                        }
                    ]
                }
                """.formatted(recordId);

        mockMvc.perform(post(PRESCRIPTIONS)
                        .with(actor(doctorId, "doctor"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("1004"))
                .andExpect(jsonPath("$.message").value("Medicine not found: Thuoc khong ton tai"));
    }

    @Test
    void rx01_recordNotFound_shouldReturn9992() throws Exception {
        String body = """
                {
                    "medical_record_id": "999999",
                    "items": [
                        {
                            "medicine_name": "Cetirizine 10mg"
                        }
                    ]
                }
                """;

        mockMvc.perform(post(PRESCRIPTIONS)
                        .with(actor(doctorId, "doctor"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("9992"))
                .andExpect(jsonPath("$.message").value("Medical record not found"));
    }

    @Test
    void rx01_doctorNotAssigned_shouldReturn1009() throws Exception {
        String body = """
                {
                    "medical_record_id": "%d",
                    "items": [
                        {
                            "medicine_name": "Cetirizine 10mg"
                        }
                    ]
                }
                """.formatted(recordId);

        mockMvc.perform(post(PRESCRIPTIONS)
                        .with(actor(99999L, "doctor"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("1009"))
                .andExpect(jsonPath("$.message").value("Doctor not assigned"));
    }

    // =========================================================================
    // lab01: create_lab_request
    // =========================================================================

    @Test
    void lab01_createLabRequest_success() throws Exception {
        String body = """
                {
                    "medical_record_id": "%d",
                    "note": "Xét nghiệm tổng quát",
                    "items": [
                        {
                            "test_name": "Công thức máu toàn phần (WBC, RBC, PLT)",
                            "description": "Kiểm tra số lượng bạch cầu"
                        },
                        {
                            "test_name": "Định lượng IgE toàn phần",
                            "description": "Đo nồng độ kháng thể dị ứng"
                        }
                    ]
                }
                """.formatted(recordId);

        mockMvc.perform(post(LAB_REQUESTS)
                        .with(actor(doctorId, "doctor"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.code").value("1000"))
                .andExpect(jsonPath("$.message").value("OK"))
                .andExpect(jsonPath("$.data.lab_request_id").isNotEmpty())
                .andExpect(jsonPath("$.data.status").value("PENDING"))
                .andExpect(jsonPath("$.data.items", hasSize(2)))
                .andExpect(jsonPath("$.data.items[0].test_name")
                        .value("Công thức máu toàn phần (WBC, RBC, PLT)"));
    }

    @Test
    void lab01_emptyTests_shouldReturn1002() throws Exception {
        String body = """
                {
                    "medical_record_id": "%d",
                    "items": []
                }
                """.formatted(recordId);

        mockMvc.perform(post(LAB_REQUESTS)
                        .with(actor(doctorId, "doctor"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("1002"))
                .andExpect(jsonPath("$.message").value("Lab tests list cannot be empty"));
    }

    @Test
    void lab01_missingTestName_shouldReturn1002() throws Exception {
        String body = """
                {
                    "medical_record_id": "%d",
                    "items": [
                        {
                            "test_name": "",
                            "description": "Mô tả"
                        }
                    ]
                }
                """.formatted(recordId);

        mockMvc.perform(post(LAB_REQUESTS)
                        .with(actor(doctorId, "doctor"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("1002"))
                .andExpect(jsonPath("$.message").value("Test name required"));
    }

    @Test
    void lab01_recordNotFound_shouldReturn9992() throws Exception {
        String body = """
                {
                    "medical_record_id": "888888",
                    "items": [
                        {
                            "test_name": "Xét nghiệm máu"
                        }
                    ]
                }
                """;

        mockMvc.perform(post(LAB_REQUESTS)
                        .with(actor(doctorId, "doctor"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("9992"))
                .andExpect(jsonPath("$.message").value("Medical record not found"));
    }

    @Test
    void lab01_doctorNotAssigned_shouldReturn1009() throws Exception {
        String body = """
                {
                    "medical_record_id": "%d",
                    "items": [
                        {
                            "test_name": "Xét nghiệm máu"
                        }
                    ]
                }
                """.formatted(recordId);

        mockMvc.perform(post(LAB_REQUESTS)
                        .with(actor(99999L, "doctor"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("1009"))
                .andExpect(jsonPath("$.message").value("Doctor not assigned"));
    }

    // =========================================================================
    // lab02: get_lab_results
    // =========================================================================

    @Test
    void lab02_getLabResults_success() throws Exception {
        seedLabResult();

        mockMvc.perform(get(LAB_RESULTS + "/" + recordId)
                        .with(actor(doctorId, "doctor")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value("1000"))
                .andExpect(jsonPath("$.message").value("OK"))
                .andExpect(jsonPath("$.data", hasSize(1)))
                .andExpect(jsonPath("$.data[0].requested_by").value(String.valueOf(doctorId)))
                .andExpect(jsonPath("$.data[0].requested_by_name").value("Bac si 3"))
                .andExpect(jsonPath("$.data[0].items[0].test_name").value("Tổng bạch cầu WBC"))
                .andExpect(jsonPath("$.data[0].items[0].result_value").value("7.2 G/L"))
                .andExpect(jsonPath("$.data[0].items[0].concluded_by").value(String.valueOf(doctorId)))
                .andExpect(jsonPath("$.data[0].items[0].concluded_by_name").value("Bac si 3"));
    }

    @Test
    void lab02_owningPatientCanReadResults() throws Exception {
        seedLabResult();

        mockMvc.perform(get(LAB_RESULTS + "/" + recordId)
                        .with(actor(patientId, "patient")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value("1000"))
                .andExpect(jsonPath("$.data", hasSize(1)));
    }

    @Test
    void lab02_wrongPatientAccess_shouldReturn1009() throws Exception {
        mockMvc.perform(get(LAB_RESULTS + "/" + recordId)
                        .with(actor(99999L, "patient")))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("1009"))
                .andExpect(jsonPath("$.message").value("Cannot access another user's data"));
    }

    @Test
    void lab02_recordNotFound_shouldReturn9992() throws Exception {
        mockMvc.perform(get(LAB_RESULTS + "/999999")
                        .with(actor(doctorId, "doctor")))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("9992"))
                .andExpect(jsonPath("$.message").value("Medical record not found"));
    }

    @Test
    void rx01_nonInProgressRecord_shouldReturn1004() throws Exception {
        String body = """
                {
                    "medical_record_id": "%d",
                    "items": [{"medicine_name": "Cetirizine 10mg"}]
                }
                """.formatted(recordId);

        for (String statusValue : new String[]{"pending", "completed"}) {
            jdbc.update("UPDATE hosobenhan SET trang_thai = ? WHERE ma_ho_so = ?", statusValue, recordId);
            mockMvc.perform(post(PRESCRIPTIONS)
                            .with(actor(doctorId, "doctor"))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(body))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.code").value("1004"))
                    .andExpect(jsonPath("$.message").value("Medical record must be in progress"));
        }
    }

    @Test
    void rx01_recordWithoutSession_shouldReturn1009() throws Exception {
        jdbc.update("DELETE FROM phienkham WHERE ma_ho_so = ?", recordId);
        String body = """
                {
                    "medical_record_id": "%d",
                    "items": [{"medicine_name": "Cetirizine 10mg"}]
                }
                """.formatted(recordId);

        mockMvc.perform(post(PRESCRIPTIONS)
                        .with(actor(doctorId, "doctor"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("1009"))
                .andExpect(jsonPath("$.message").value("Doctor not assigned"));
    }

    @Test
    void rx01_previousSessionDoctorAfterReassign_shouldReturn1009() throws Exception {
        jdbc.update("INSERT INTO phienkham (ma_ho_so, ma_bac_si, lan_kham_thu) VALUES (?, ?, ?)",
                recordId, otherDoctorId, 2);
        String body = """
                {
                    "medical_record_id": "%d",
                    "items": [{"medicine_name": "Cetirizine 10mg"}]
                }
                """.formatted(recordId);

        mockMvc.perform(post(PRESCRIPTIONS)
                        .with(actor(doctorId, "doctor"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("1009"))
                .andExpect(jsonPath("$.message").value("Doctor not assigned"));
    }

    @Test
    void lab01_nonInProgressRecord_shouldReturn1004() throws Exception {
        String body = """
                {
                    "medical_record_id": "%d",
                    "items": [{"test_code": "CBC"}]
                }
                """.formatted(recordId);

        for (String statusValue : new String[]{"pending", "completed"}) {
            jdbc.update("UPDATE hosobenhan SET trang_thai = ? WHERE ma_ho_so = ?", statusValue, recordId);
            mockMvc.perform(post(LAB_REQUESTS)
                            .with(actor(doctorId, "doctor"))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(body))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.code").value("1004"))
                    .andExpect(jsonPath("$.message").value("Medical record must be in progress"));
        }
    }

    @Test
    void lab01_recordWithoutSession_shouldReturn1009() throws Exception {
        jdbc.update("DELETE FROM phienkham WHERE ma_ho_so = ?", recordId);
        String body = """
                {
                    "medical_record_id": "%d",
                    "items": [{"test_code": "CBC"}]
                }
                """.formatted(recordId);

        mockMvc.perform(post(LAB_REQUESTS)
                        .with(actor(doctorId, "doctor"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("1009"))
                .andExpect(jsonPath("$.message").value("Doctor not assigned"));
    }

    @Test
    void lab01_previousSessionDoctorAfterReassign_shouldReturn1009() throws Exception {
        jdbc.update("INSERT INTO phienkham (ma_ho_so, ma_bac_si, lan_kham_thu) VALUES (?, ?, ?)",
                recordId, otherDoctorId, 2);
        String body = """
                {
                    "medical_record_id": "%d",
                    "items": [{"test_code": "CBC"}]
                }
                """.formatted(recordId);

        mockMvc.perform(post(LAB_REQUESTS)
                        .with(actor(doctorId, "doctor"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("1009"))
                .andExpect(jsonPath("$.message").value("Doctor not assigned"));
    }

    @Test
    void lab02_completedRecord_assignedDoctorCanReadResults() throws Exception {
        seedLabResult();
        jdbc.update("UPDATE hosobenhan SET trang_thai = 'completed' WHERE ma_ho_so = ?", recordId);

        mockMvc.perform(get(LAB_RESULTS + "/" + recordId)
                        .with(actor(doctorId, "doctor")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value("1000"))
                .andExpect(jsonPath("$.data", hasSize(1)));
    }

    @Test
    void catalogs_doctorCanRead_patientAndAdminDenied() throws Exception {
        mockMvc.perform(get("/api/v1/medicines").with(actor(doctorId, "doctor")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value("1000"));
        mockMvc.perform(get("/api/v1/labs").with(actor(doctorId, "doctor")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value("1000"));

        mockMvc.perform(get("/api/v1/medicines").with(actor(patientId, "patient")))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("1009"));
        mockMvc.perform(get("/api/v1/labs").with(actor(patientId, "patient")))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("1009"));
        mockMvc.perform(get("/api/v1/medicines").with(actor(99999L, "admin")))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/v1/labs").with(actor(99999L, "admin")))
                .andExpect(status().isForbidden());
    }

    private void seedLabResult() {
        NhanVien doctor = nhanVienRepository.findById(doctorId).orElseThrow();
        PhieuYeuCauXetNghiem phieu = PhieuYeuCauXetNghiem.builder()
                .maHoSo(recordId)
                .bacSi(doctor)
                .trangThai("HOAN_THANH")
                .ghiChu("Yêu cầu xét nghiệm nhanh")
                .build();

        ChiTietPhieuXetNghiem chiTiet = ChiTietPhieuXetNghiem.builder()
                .tenXetNghiem("Tổng bạch cầu WBC")
                .moTaYeuCau("Chỉ số định lượng")
                .build();
        phieu.themChiTiet(chiTiet);
        PhieuYeuCauXetNghiem saved = phieuYeuCauXetNghiemRepository.save(phieu);

        ChiTietPhieuXetNghiem savedChiTiet = saved.getDanhSachChiTiet().getFirst();
        ketQuaXetNghiemRepository.save(KetQuaXetNghiem.builder()
                .chiTietPhieuXetNghiem(savedChiTiet)
                .giaTriKetQua("7.2 G/L")
                .bacSiKetLuan(doctor)
                .ghiChuKetQua("Bình thường")
                .build());
    }

    private Long createDoctor(String name, String phone) {
        Nguoi nguoi = nguoiRepository.save(new Nguoi(name, Gender.Nam, phone));
        NhanVien nhanVien = new NhanVien();
        nhanVien.setNguoi(nguoi);
        return nhanVienRepository.save(nhanVien).getMaNhanVien();
    }

    private Long createPatient(String name, String phone) {
        Nguoi nguoi = nguoiRepository.save(new Nguoi(name, Gender.Nu, phone));
        BenhNhan benhNhan = new BenhNhan();
        benhNhan.setNguoi(nguoi);
        return benhNhanRepository.save(benhNhan).getMaBenhNhan();
    }

    private RequestPostProcessor actor(Long id, String role) {
        return user(String.valueOf(id)).roles(role);
    }
}
