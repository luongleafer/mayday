package mayday.medicalrecords;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.OffsetDateTime;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = {
        "spring.config.import=",
        "spring.datasource.url=jdbc:h2:mem:session-finish-tests;MODE=PostgreSQL;DB_CLOSE_DELAY=-1",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.jpa.hibernate.ddl-auto=create-drop"
})
@AutoConfigureMockMvc
@Transactional
class SessionFinishApiTests {
    private static final String ENDPOINT = "/api/sessions/{id}/finish";
    private static final String V1_ENDPOINT = "/api/v1/sessions/{id}/finish";

    @Autowired
    MockMvc mvc;

    @Autowired
    JdbcTemplate db;

    @BeforeEach
    void seedDatabase() {
        db.update("""
                insert into nguoi(ma_nguoi, ho_ten, thoi_diem_tao, thoi_diem_cap_nhat)
                values (1, 'Bệnh nhân A', now(), now()),
                       (7, 'Bác sĩ phụ trách', now(), now()),
                       (8, 'Bác sĩ khác', now(), now())
                """);
        db.update("insert into benhnhan(ma_benh_nhan) values (1)");
        db.update("insert into nhanvien(ma_nhan_vien) values (7), (8)");
        db.update("""
                insert into danhmucloaimau(ma_loai_mau, ten_loai)
                values ('BENH_AN', 'Bệnh án tùy chỉnh')
                """);
        db.update("""
                insert into maubieu(ma_mau, ma_code, phien_ban, loai_mau, ten_mau, trang_thai,
                                    ma_nguoi_tao, pham_vi_chia_se, thoi_diem_tao, thoi_diem_cap_nhat, thoi_diem_phat_hanh)
                values (10, 'CUSTOM_FORM_1', 1, 'BENH_AN', 'Mẫu bệnh án 1', 'DANG_DUNG', 7, 'CONG_KHAI', now(), now(), now()),
                       (11, 'CUSTOM_FORM_2', 1, 'BENH_AN', 'Mẫu bệnh án 2', 'DANG_DUNG', 7, 'CONG_KHAI', now(), now(), now())
                """);
        db.update("""
                insert into hosobenhan(ma_ho_so, ma_benh_nhan, loai_benh_an, trang_thai)
                values (10, 1, 'TUY_CHINH', 'in_progress'),
                       (11, 1, 'CAP', 'in_progress'),
                       (12, 1, 'TUY_CHINH', 'pending'),
                       (13, 1, 'CAP', 'completed')
                """);
        db.update("""
                insert into phienkham(ma_phien_kham, ma_ho_so, ma_bac_si, loai_benh_an, ngay_kham, lan_kham_thu, ma_mau)
                values (100, 10, 7, 'TUY_CHINH', date '2026-10-15', 1, 10),
                       (101, 10, 7, 'TUY_CHINH', date '2026-10-20', 2, 10),
                       (102, 11, 7, 'CAP', date '2026-10-21', 1, null),
                       (103, 12, 7, 'TUY_CHINH', date '2026-10-22', 1, 10),
                       (104, 13, 7, 'CAP', date '2026-10-23', 1, null)
                """);
        db.update("""
                insert into phieutraloi(ma_phieu, ma_mau, loai_mau, ma_benh_nhan, ma_ho_so, ma_phien_kham,
                                        ma_nguoi_tra_loi, trang_thai, thoi_diem_tao, thoi_diem_nop)
                values (200, 10, 'BENH_AN', 1, 10, 100, 7, 'DANG_TRA_LOI', now(), null),
                       (201, 11, 'BENH_AN', 1, 10, 100, 7, 'DANG_TRA_LOI', now(), null),
                       (202, 10, 'BENH_AN', 1, 10, 101, 7, 'DANG_TRA_LOI', now(), null)
                """);
    }

    @Test
    void doctorFinishesSessionUpdatesFieldsAndSubmitsAllAssociatedAnswerForms() throws Exception {
        OffsetDateTime before = OffsetDateTime.now().minusSeconds(1);

        mvc.perform(post(ENDPOINT, 100)
                        .with(user("7").roles("doctor"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "next_date": "2026-11-15",
                                  "summary": "Triệu chứng cải thiện rõ rệt",
                                  "planned": "Tiếp tục liều duy trì và đánh giá lại sau 1 tháng",
                                  "instruction": "Uống thuốc đúng giờ, tránh tiếp xúc dị nguyên"
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value("1000"))
                .andExpect(jsonPath("$.data.session_id").value(100))
                .andExpect(jsonPath("$.data.medical_record_id").value(10))
                .andExpect(jsonPath("$.data.next_date").value("2026-11-15"))
                .andExpect(jsonPath("$.data.summary").value("Triệu chứng cải thiện rõ rệt"))
                .andExpect(jsonPath("$.data.planned").value("Tiếp tục liều duy trì và đánh giá lại sau 1 tháng"))
                .andExpect(jsonPath("$.data.instruction").value("Uống thuốc đúng giờ, tránh tiếp xúc dị nguyên"))
                .andExpect(jsonPath("$.data.submitted_forms_count").value(2))
                .andExpect(jsonPath("$.data.finished_at").isNotEmpty());

        OffsetDateTime after = OffsetDateTime.now().plusSeconds(1);

        db.queryForObject("""
                select ngay_hen_tai_kham, tom_tat_buoi_kham, huong_xu_tri_lan_sau, dan_do
                from phienkham where ma_phien_kham = ?
                """, (row, index) -> {
            assertEquals(LocalDate.of(2026, 11, 15), row.getObject("ngay_hen_tai_kham", LocalDate.class));
            assertEquals("Triệu chứng cải thiện rõ rệt", row.getString("tom_tat_buoi_kham"));
            assertEquals("Tiếp tục liều duy trì và đánh giá lại sau 1 tháng", row.getString("huong_xu_tri_lan_sau"));
            assertEquals("Uống thuốc đúng giờ, tránh tiếp xúc dị nguyên", row.getString("dan_do"));
            return null;
        }, 100L);

        for (long formId : new long[]{200L, 201L}) {
            db.queryForObject("""
                    select trang_thai, thoi_diem_nop
                    from phieutraloi where ma_phieu = ?
                    """, (row, index) -> {
                assertEquals("DA_NOP", row.getString("trang_thai"));
                OffsetDateTime submittedAt = row.getObject("thoi_diem_nop", OffsetDateTime.class);
                assertNotNull(submittedAt);
                assertFalse(submittedAt.isBefore(before));
                assertFalse(submittedAt.isAfter(after));
                return null;
            }, formId);
        }

        // Answer forms belonging to another session must remain untouched.
        db.queryForObject("""
                select trang_thai, thoi_diem_nop
                from phieutraloi where ma_phieu = ?
                """, (row, index) -> {
            assertEquals("DANG_TRA_LOI", row.getString("trang_thai"));
            assertNull(row.getObject("thoi_diem_nop", OffsetDateTime.class));
            return null;
        }, 202L);
    }

    @Test
    void doctorFinishesSessionWithNullableFieldsOmittedAndNoAnswerForms() throws Exception {
        mvc.perform(post(V1_ENDPOINT, 102)
                        .with(user("7").roles("doctor"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value("1000"))
                .andExpect(jsonPath("$.data.session_id").value(102))
                .andExpect(jsonPath("$.data.medical_record_id").value(11))
                .andExpect(jsonPath("$.data.next_date").isEmpty())
                .andExpect(jsonPath("$.data.summary").isEmpty())
                .andExpect(jsonPath("$.data.planned").isEmpty())
                .andExpect(jsonPath("$.data.instruction").isEmpty())
                .andExpect(jsonPath("$.data.submitted_forms_count").value(0))
                .andExpect(jsonPath("$.data.finished_at").isNotEmpty());

        db.queryForObject("""
                select ngay_hen_tai_kham, tom_tat_buoi_kham, huong_xu_tri_lan_sau, dan_do
                from phienkham where ma_phien_kham = ?
                """, (row, index) -> {
            assertNull(row.getObject("ngay_hen_tai_kham", LocalDate.class));
            assertNull(row.getString("tom_tat_buoi_kham"));
            assertNull(row.getString("huong_xu_tri_lan_sau"));
            assertNull(row.getString("dan_do"));
            return null;
        }, 102L);
    }

    @Test
    void preservesSubmissionTimestampForAlreadySubmittedAnswerForm() throws Exception {
        OffsetDateTime earlierSubmittedAt = OffsetDateTime.parse("2026-10-15T08:30:00Z");
        db.update("""
                update phieutraloi
                set trang_thai = 'DA_NOP', thoi_diem_nop = ?
                where ma_phieu = ?
                """, earlierSubmittedAt, 200L);

        mvc.perform(post(ENDPOINT, 100)
                        .with(user("7").roles("doctor"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"summary": "Hoàn tất phiên khám"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value("1000"))
                .andExpect(jsonPath("$.data.submitted_forms_count").value(1));

        OffsetDateTime persistedForm200 = db.queryForObject(
                "select thoi_diem_nop from phieutraloi where ma_phieu = ?",
                OffsetDateTime.class, 200L);
        assertNotNull(persistedForm200);
        assertEquals(earlierSubmittedAt.toInstant(), persistedForm200.toInstant());

        db.queryForObject("""
                select trang_thai, thoi_diem_nop
                from phieutraloi where ma_phieu = ?
                """, (row, index) -> {
            assertEquals("DA_NOP", row.getString("trang_thai"));
            assertNotNull(row.getObject("thoi_diem_nop", OffsetDateTime.class));
            return null;
        }, 201L);
    }

    @Test
    void rejectsOtherDoctorsNonDoctorRolesAndUnauthenticatedRequests() throws Exception {
        String body = """
                {"summary": "Không được phép"}
                """;

        mvc.perform(post(ENDPOINT, 100).contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("9998"));

        for (String role : new String[]{"patient", "admin", "receptionist"}) {
            mvc.perform(post(ENDPOINT, 100)
                            .with(user("7").roles(role))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(body))
                    .andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.code").value("1009"));
        }

        // Another doctor cannot finish a session assigned to doctor 7.
        mvc.perform(post(ENDPOINT, 100)
                        .with(user("8").roles("doctor"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("1009"));

        assertNull(db.queryForObject("select tom_tat_buoi_kham from phienkham where ma_phien_kham = 100", String.class));
        assertEquals("DANG_TRA_LOI", db.queryForObject("select trang_thai from phieutraloi where ma_phieu = 200", String.class));
    }

    @Test
    void rejectsFinishingSessionWhenMedicalRecordIsNotInProgress() throws Exception {
        for (long sessionId : new long[]{103L, 104L}) {
            mvc.perform(post(ENDPOINT, sessionId)
                            .with(user("7").roles("doctor"))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {"summary": "Thử hoàn tất"}
                                    """))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.code").value("1004"));
        }
    }

    @Test
    void rejectsUnknownOrInvalidSessionIdAndInvalidDateFormat() throws Exception {
        mvc.perform(post(ENDPOINT, 999)
                        .with(user("7").roles("doctor"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("9992"));

        mvc.perform(post(ENDPOINT, 0)
                        .with(user("7").roles("doctor"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("1004"));

        mvc.perform(post(ENDPOINT, 100)
                        .with(user("7").roles("doctor"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"next_date": "not-a-date"}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("1003"));
    }
}
