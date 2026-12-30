package mayday.medicalrecords;

import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
public class CustomMedicalRecordApiTests {
    private static final String ENDPOINT = "/api/medical_records/custom";
    private static final String V1_ENDPOINT = "/api/v1/medical_records/custom";

    @Autowired
    MockMvc mvc;
    @Autowired
    JdbcTemplate db;

    public static Long currentDoctor(Connection connection) throws SQLException {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || authentication.getName() == null || authentication.getName().isBlank()) {
            return null;
        }
        long id;
        try {
            id = Long.parseLong(authentication.getName());
        } catch (NumberFormatException ignored) {
            return null;
        }
        try (PreparedStatement statement = connection.prepareStatement("""
                                                                               select n.ma_nhan_vien
                                                                               from nhanvien n
                                                                               join taikhoan t on t.ma_nguoi = n.ma_nhan_vien
                                                                               join vaitro v on v.ma_vai_tro = t.ma_vai_tro
                                                                               where t.trang_thai_hoat_dong = true
                                                                                 and v.ten_vai_tro = 'doctor'
                                                                                 and n.ma_nhan_vien = ?
                                                                               """)) {
            statement.setLong(1, id);
            try (ResultSet rs = statement.executeQuery()) {
                return rs.next() ? rs.getLong(1) : null;
            }
        }
    }

    @BeforeEach
    void seedDatabase() {
        db.execute("DROP ALIAS IF EXISTS fn_bac_si_hien_tai");
        db.execute("CREATE ALIAS fn_bac_si_hien_tai FOR \"mayday.medicalrecords.CustomMedicalRecordApiTests.currentDoctor\"");

        db.update("""
                          insert into vaitro(ma_vai_tro, ten_vai_tro, ten_hien_thi, thoi_diem_tao, thoi_diem_cap_nhat)
                          values (1, 'doctor', 'Bác sĩ', now(), now()),
                                 (2, 'patient', 'Bệnh nhân', now(), now()),
                                 (3, 'admin', 'Quản trị', now(), now())
                          """);
        db.update("""
                          insert into nguoi(ma_nguoi, ho_ten, thoi_diem_tao, thoi_diem_cap_nhat)
                          values (1, 'Bệnh nhân A', now(), now()),
                                 (7, 'Bác sĩ A', now(), now()),
                                 (8, 'Bác sĩ B', now(), now()),
                                 (9, 'Bác sĩ đã khóa', now(), now())
                          """);
        db.update("insert into benhnhan(ma_benh_nhan) values (1)");
        db.update("insert into nhanvien(ma_nhan_vien) values (7), (8), (9)");
        db.update("""
                          insert into taikhoan(ma_tai_khoan, ma_nguoi, ma_vai_tro, ten_dang_nhap, mat_khau_ma_hoa,
                                               trang_thai_hoat_dong, thoi_diem_tao, thoi_diem_cap_nhat)
                          values (101, 1, 2, 'patient1', 'hash', true, now(), now()),
                                 (107, 7, 1, 'doctor7', 'hash', true, now(), now()),
                                 (108, 8, 1, 'doctor8', 'hash', true, now(), now()),
                                 (109, 9, 1, 'doctor9', 'hash', false, now(), now())
                          """);
        db.update("""
                          insert into danhmucloaimau(ma_loai_mau, ten_loai)
                          values ('BENH_AN', 'Bệnh án tùy chỉnh'), ('PHAN_LOAI', 'Phân loại')
                          """);
        db.update("""
                          insert into maubieu(ma_mau, ma_code, phien_ban, loai_mau, ten_mau, trang_thai,
                                              ma_nguoi_tao, pham_vi_chia_se, thoi_diem_tao, thoi_diem_cap_nhat, thoi_diem_phat_hanh)
                          values (10, 'CUSTOM_PRIV_7', 1, 'BENH_AN', 'Mẫu riêng BS 7', 'DANG_DUNG', 7, 'RIENG_TU', now(), now(), now()),
                                 (11, 'CUSTOM_PUB_8', 1, 'BENH_AN', 'Mẫu công khai BS 8', 'DANG_DUNG', 8, 'CONG_KHAI', now(), now(), now()),
                                 (12, 'CUSTOM_PRIV_8', 1, 'BENH_AN', 'Mẫu riêng BS 8', 'DANG_DUNG', 8, 'RIENG_TU', now(), now(), now()),
                                 (13, 'CUSTOM_DRAFT_7', 1, 'BENH_AN', 'Mẫu nháp BS 7', 'NHAP', 7, 'RIENG_TU', now(), now(), null),
                                 (14, 'CUSTOM_RETIRED_7', 1, 'BENH_AN', 'Mẫu ngừng dùng BS 7', 'NGUNG_DUNG', 7, 'CONG_KHAI', now(), now(), now()),
                                 (15, 'CLASSIFY_1', 1, 'PHAN_LOAI', 'Mẫu phân loại', 'DANG_DUNG', null, null, now(), now(), now())
                          """);
    }

    @Test
    void doctorCreatesCustomRecordWithOwnPrivatePublishedTemplateSkippingClassification() throws Exception {
        String response = mvc.perform(post(ENDPOINT)
                                              .with(user("7").roles("doctor"))
                                              .contentType(MediaType.APPLICATION_JSON)
                                              .content("""
                                                               {"patient_id": 1, "template_id": 10}
                                                               """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value("1000"))
                .andExpect(jsonPath("$.data.medical_record_id").isNumber())
                .andExpect(jsonPath("$.data.classification_form_id").isEmpty())
                .andExpect(jsonPath("$.data.patient_id").value(1))
                .andExpect(jsonPath("$.data.record_type").value("TUY_CHINH"))
                .andExpect(jsonPath("$.data.assigned_doctor_id").value(7))
                .andExpect(jsonPath("$.data.created_by").value(7))
                .andExpect(jsonPath("$.data.template_id").value("10"))
                .andExpect(jsonPath("$.data.status").value("pending"))
                .andExpect(jsonPath("$.data.created_at").isEmpty())
                .andReturn().getResponse().getContentAsString();

        long recordId = ((Number) JsonPath.read(response, "$.data.medical_record_id")).longValue();
        db.queryForObject("""
                select ma_benh_nhan, loai_benh_an, trang_thai, ma_mau_ban_dau, ma_nguoi_tao
                from hosobenhan where ma_ho_so = ?
                """, (row, index) -> {
            assertEquals(1L, row.getLong("ma_benh_nhan"));
            assertEquals("TUY_CHINH", row.getString("loai_benh_an"));
            assertEquals("pending", row.getString("trang_thai"));
            assertEquals(10L, row.getLong("ma_mau_ban_dau"));
            assertEquals(7L, row.getLong("ma_nguoi_tao"));
            return null;
        }, recordId);

        Long sessionId = db.queryForObject("""
                select ma_phien_kham, ma_bac_si, loai_benh_an, ma_mau, lan_kham_thu
                from phienkham where ma_ho_so = ?
                """, (row, index) -> {
            assertEquals(7L, row.getLong("ma_bac_si"));
            assertEquals("TUY_CHINH", row.getString("loai_benh_an"));
            assertEquals(10L, row.getLong("ma_mau"));
            assertEquals(1, row.getInt("lan_kham_thu"));
            return row.getLong("ma_phien_kham");
        }, recordId);
        assertNotNull(sessionId);

        db.queryForObject("""
                select ma_mau, loai_mau, ma_benh_nhan, ma_ho_so, ma_nguoi_tra_loi, ma_phien_kham, trang_thai
                from phieutraloi where ma_phien_kham = ?
                """, (row, index) -> {
            assertEquals(10L, row.getLong("ma_mau"));
            assertEquals("BENH_AN", row.getString("loai_mau"));
            assertEquals(1L, row.getLong("ma_benh_nhan"));
            assertEquals(recordId, row.getLong("ma_ho_so"));
            assertEquals(7L, row.getLong("ma_nguoi_tra_loi"));
            assertEquals(sessionId.longValue(), row.getLong("ma_phien_kham"));
            assertEquals("DANG_TRA_LOI", row.getString("trang_thai"));
            return null;
        }, sessionId);

        assertEquals(0, db.queryForObject("select count(*) from benhanmaydaycap where ma_ho_so = ?", Integer.class, recordId));
        assertEquals(0, db.queryForObject("select count(*) from benhanmaydayman where ma_ho_so = ?", Integer.class, recordId));
        assertEquals(0, db.queryForObject(
                "select count(*) from phieutraloi where ma_ho_so = ? and loai_mau = 'PHAN_LOAI'",
                Integer.class, recordId));

        mvc.perform(get("/api/medical_records/{id}", recordId)
                            .with(user("7").roles("doctor")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.medical_record_id").value(recordId))
                .andExpect(jsonPath("$.data.assigned_doctor_id").value(7))
                .andExpect(jsonPath("$.data.created_by").value(7))
                .andExpect(jsonPath("$.data.template_id").value("10"))
                .andExpect(jsonPath("$.data.status").value("pending"));
    }

    @Test
    void doctorCreatesCustomRecordWithPublicPublishedTemplateViaV1Path() throws Exception {
        mvc.perform(post(V1_ENDPOINT)
                            .with(user("7").roles("doctor"))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                             {"patient_id": 1, "template_id": 11}
                                             """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value("1000"))
                .andExpect(jsonPath("$.data.record_type").value("TUY_CHINH"))
                .andExpect(jsonPath("$.data.template_id").value("11"))
                .andExpect(jsonPath("$.data.created_by").value(7))
                .andExpect(jsonPath("$.data.status").value("pending"));
    }

    @Test
    void rejectsOtherDoctorsPrivateTemplate() throws Exception {
        mvc.perform(post(ENDPOINT)
                            .with(user("7").roles("doctor"))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                             {"patient_id": 1, "template_id": 12}
                                             """))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("1009"));
    }

    @Test
    void rejectsDraftRetiredAndNonCustomTemplates() throws Exception {
        for (long templateId : new long[]{13, 14, 15}) {
            mvc.perform(post(ENDPOINT)
                                .with(user("7").roles("doctor"))
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("""
                                                 {"patient_id": 1, "template_id": %d}
                                                 """.formatted(templateId)))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.code").value("1004"));
        }
    }

    @Test
    void returnsNotFoundForMissingPatientOrTemplate() throws Exception {
        mvc.perform(post(ENDPOINT)
                            .with(user("7").roles("doctor"))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                             {"patient_id": 999, "template_id": 10}
                                             """))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("9992"));

        mvc.perform(post(ENDPOINT)
                            .with(user("7").roles("doctor"))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                             {"patient_id": 1, "template_id": 999}
                                             """))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("9992"));
    }

    @Test
    void restrictsEndpointToActiveDoctorsOnly() throws Exception {
        String body = """
                {"patient_id": 1, "template_id": 10}
                """;
        mvc.perform(post(ENDPOINT).contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("9998"));

        for (String role : new String[]{"patient", "admin", "receptionist"}) {
            mvc.perform(post(ENDPOINT)
                                .with(user("1").roles(role))
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(body))
                    .andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.code").value("1009"));
        }

        // Inactive doctor account in DB fails fn_bac_si_hien_tai() check
        mvc.perform(post(ENDPOINT)
                            .with(user("9").roles("doctor"))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(body))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("1009"));
    }

    @Test
    void validatesRequiredAndPositiveParameters() throws Exception {
        Integer beforeCount = db.queryForObject("select count(*) from hosobenhan", Integer.class);
        mvc.perform(post(ENDPOINT)
                            .with(user("7").roles("doctor"))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                             {"patient_id": 1}
                                             """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("1002"));

        mvc.perform(post(ENDPOINT)
                            .with(user("7").roles("doctor"))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                             {"patient_id": 0, "template_id": 10}
                                             """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("1004"));

        assertEquals(beforeCount, db.queryForObject("select count(*) from hosobenhan", Integer.class));
    }
}
