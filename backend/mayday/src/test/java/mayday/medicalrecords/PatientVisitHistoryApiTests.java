package mayday.medicalrecords;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = {
        "spring.config.import=",
        "spring.datasource.url=jdbc:h2:mem:patient-visit-history;MODE=PostgreSQL;DB_CLOSE_DELAY=-1",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.jpa.hibernate.ddl-auto=create-drop"
})
@AutoConfigureMockMvc
@Transactional
class PatientVisitHistoryApiTests {
    private static final String ENDPOINT = "/api/v1/medical_records/patients/{id}/visits";
    private static final String DETAIL_ENDPOINT = "/api/v1/medical_records/visits/{sessionId}";

    @Autowired MockMvc mvc;
    @Autowired JdbcTemplate db;

    @BeforeEach
    void seedVisits() {
        db.update("""
                insert into nguoi(ma_nguoi, ho_ten, thoi_diem_tao, thoi_diem_cap_nhat)
                values (1, 'Bệnh nhân A', now(), now()), (2, 'Bệnh nhân B', now(), now()),
                       (3, 'Bệnh nhân C', now(), now()), (7, 'Bác sĩ phụ trách', now(), now()),
                       (8, 'Bác sĩ tra cứu', now(), now())
                """);
        db.update("insert into benhnhan(ma_benh_nhan) values (1), (2), (3)");
        db.update("insert into nhanvien(ma_nhan_vien) values (7), (8)");
        db.update("""
                insert into hosobenhan(ma_ho_so, ma_benh_nhan, loai_benh_an, trang_thai)
                values (10, 1, 'CAP', 'completed'), (11, 1, 'MAN', 'in_progress'),
                       (20, 2, 'CAP', 'completed'), (30, 3, 'CAP', 'pending')
                """);
        db.update("""
                insert into phienkham(ma_phien_kham, ma_ho_so, ma_bac_si, loai_benh_an, ngay_kham,
                                      lan_kham_thu, tom_tat_buoi_kham, dan_do, ngay_hen_tai_kham)
                values (100, 10, 7, 'CAP', date '2026-10-01', 1, 'Khám lần đầu', null, null),
                       (101, 11, 7, 'MAN', date '2026-10-15', 1, 'Mở hồ sơ theo dõi', null, null),
                       (102, 11, 7, 'MAN', date '2026-10-15', 2, 'Tái khám', 'Theo dõi tiếp', date '2026-10-30'),
                       (200, 20, 7, 'CAP', date '2026-10-20', 1, 'Phiên của bệnh nhân B', null, null)
                """);
    }

    @Test
    void patientReadsOwnVisitsAcrossRecordsInDescendingOrder() throws Exception {
        mvc.perform(get(ENDPOINT, 1).with(user("1").roles("patient")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value("1000"))
                .andExpect(jsonPath("$.data.length()").value(3))
                .andExpect(jsonPath("$.data[0].medical_session_id").value(102))
                .andExpect(jsonPath("$.data[0].medical_record_id").value(11))
                .andExpect(jsonPath("$.data[0].patient_id").value(1))
                .andExpect(jsonPath("$.data[0].doctor_id").value(7))
                .andExpect(jsonPath("$.data[0].doctor_name").value("Bác sĩ phụ trách"))
                .andExpect(jsonPath("$.data[0].record_type").value("MAN"))
                .andExpect(jsonPath("$.data[0].visit_date").value("2026-10-15"))
                .andExpect(jsonPath("$.data[0].visit_number").value(2))
                .andExpect(jsonPath("$.data[0].summary").value("Tái khám"))
                .andExpect(jsonPath("$.data[0].instructions").value("Theo dõi tiếp"))
                .andExpect(jsonPath("$.data[0].follow_up_date").value("2026-10-30"))
                .andExpect(jsonPath("$.data[1].medical_session_id").value(101))
                .andExpect(jsonPath("$.data[2].medical_session_id").value(100));
    }

    @Test
    void doctorCanReadPatientVisitsWithPagination() throws Exception {
        mvc.perform(get(ENDPOINT, 1).param("page", "2").param("limit", "1")
                        .with(user("8").roles("doctor")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.total_records").value(3))
                .andExpect(jsonPath("$.data.length()").value(1))
                .andExpect(jsonPath("$.data[0].medical_session_id").value(101));
    }

    @Test
    void recordTotalsRespectStatusAndPatientFiltersWithoutChangingDataArrays() throws Exception {
        mvc.perform(get("/api/v1/medical_records/all").param("status", "completed").param("limit", "1")
                        .with(user("8").roles("doctor")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.total_records").value(2))
                .andExpect(jsonPath("$.data.length()").value(1));
        mvc.perform(get("/api/v1/medical_records/all").param("status", "completed").param("patient_id", "1")
                        .with(user("8").roles("doctor")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.total_records").value(1));
        mvc.perform(get("/api/v1/medical_records/patients/1/history").param("limit", "1")
                        .with(user("1").roles("patient")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.total_records").value(2))
                .andExpect(jsonPath("$.data.length()").value(1));
    }

    @Test
    void onlyDoctorsAndThePatientCanReadThePatientVisits() throws Exception {
        mvc.perform(get(ENDPOINT, 1).with(user("2").roles("patient")))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("1009"))
                .andExpect(jsonPath("$.data").isEmpty());
        mvc.perform(get(ENDPOINT, 1).with(user("7").roles("receptionist")))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("1009"));
        mvc.perform(get(ENDPOINT, 2).with(user("2").roles("patient")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.length()").value(1))
                .andExpect(jsonPath("$.data[0].medical_session_id").value(200));
        mvc.perform(get(ENDPOINT, 1)).andExpect(status().isUnauthorized());
    }

    @Test
    void distinguishesNoVisitsFromAnUnknownPatientAndRejectsInvalidPagination() throws Exception {
        mvc.perform(get(ENDPOINT, 3).with(user("3").roles("patient")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data").isEmpty());
        mvc.perform(get(ENDPOINT, 99).with(user("8").roles("doctor")))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("9992"));
        mvc.perform(get(ENDPOINT, 1).param("limit", "101").with(user("1").roles("patient")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("1004"));
    }

    @Test
    void patientAndDoctorCanReadAVisitBySessionId() throws Exception {
        mvc.perform(get(DETAIL_ENDPOINT, 102).with(user("1").roles("patient")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value("1000"))
                .andExpect(jsonPath("$.data.medical_session_id").value(102))
                .andExpect(jsonPath("$.data.medical_record_id").value(11))
                .andExpect(jsonPath("$.data.patient_id").value(1))
                .andExpect(jsonPath("$.data.doctor_name").value("Bác sĩ phụ trách"))
                .andExpect(jsonPath("$.data.visit_date").value("2026-10-15"))
                .andExpect(jsonPath("$.data.summary").value("Tái khám"))
                .andExpect(jsonPath("$.data.instructions").value("Theo dõi tiếp"))
                .andExpect(jsonPath("$.data.follow_up_date").value("2026-10-30"));
        mvc.perform(get(DETAIL_ENDPOINT, 102).with(user("8").roles("doctor")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.medical_session_id").value(102));
    }

    @Test
    void forbidsNonOwnersAndOtherRolesFromReadingAVisit() throws Exception {
        mvc.perform(get(DETAIL_ENDPOINT, 102).with(user("2").roles("patient")))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("1009"))
                .andExpect(jsonPath("$.data").isEmpty());
        mvc.perform(get(DETAIL_ENDPOINT, 102).with(user("7").roles("receptionist")))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("1009"));
        mvc.perform(get(DETAIL_ENDPOINT, 102)).andExpect(status().isUnauthorized());
    }

    @Test
    void rejectsInvalidSessionIdAndReturnsNotFoundForAbsentVisits() throws Exception {
        mvc.perform(get(DETAIL_ENDPOINT, 0).with(user("8").roles("doctor")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("1004"));
        mvc.perform(get(DETAIL_ENDPOINT, 11).with(user("8").roles("doctor")))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("9992"));
    }
}
