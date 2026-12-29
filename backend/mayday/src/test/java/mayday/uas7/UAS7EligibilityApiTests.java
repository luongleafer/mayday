package mayday.uas7;

import java.time.LocalDate;
import java.time.ZoneId;
import mayday.repositories.NhatKyUASHangNgayRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.transaction.annotation.Transactional;

import static org.mockito.Mockito.doReturn;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = {
        "spring.config.import=",
        "spring.datasource.url=jdbc:h2:mem:uas7-eligibility-test;DB_CLOSE_DELAY=-1",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.jpa.hibernate.ddl-auto=none"
})
@AutoConfigureMockMvc
@Transactional
class UAS7EligibilityApiTests {
    private static final String BASE = "/api/v1/uas7-scores";
    private static final ZoneId VIETNAM = ZoneId.of("Asia/Ho_Chi_Minh");
    private final LocalDate today = LocalDate.now(VIETNAM);

    @Autowired MockMvc mvc;
    @Autowired JdbcTemplate jdbc;
    @MockitoSpyBean NhatKyUASHangNgayRepository dailyScores;

    @BeforeEach
    void seedRecords() {
        jdbc.execute("create table if not exists benhnhan (ma_benh_nhan bigint primary key)");
        jdbc.execute("""
                create table if not exists hosobenhan (ma_ho_so bigint primary key, ma_benh_nhan bigint not null,
                    loai_benh_an varchar not null, trang_thai varchar not null)
                """);
        jdbc.execute("create table if not exists benhanmaydayman (ma_ho_so bigint primary key references hosobenhan)");
        jdbc.execute("""
                create table if not exists chukytheodoiuas7 (ma_chu_ky bigint generated always as identity primary key,
                    ma_benh_nhan bigint, ngay_bat_dau date, ngay_ket_thuc date, trang_thai_chu_ky varchar,
                    thoi_diem_tao timestamp with time zone default current_timestamp,
                    thoi_diem_cap_nhat timestamp with time zone default current_timestamp)
                """);
        jdbc.execute("""
                create table if not exists nhatkyuashangngay (
                    ma_nhat_ky_uas bigint generated always as identity primary key,
                    ma_chu_ky bigint, ma_ho_so_man bigint references benhanmaydayman,
                    ma_benh_nhan bigint not null, ngay_cham_diem date not null, ngay_thu_may_trong_chu_ky smallint,
                    diem_san_phu_hss smallint, diem_ngua_iss smallint, trang_thai_dung_thuoc varchar,
                    diem_uas_ngay smallint generated always as (diem_san_phu_hss + diem_ngua_iss),
                    trang_thai_ngay varchar, thoi_diem_cap_nhat timestamp with time zone default current_timestamp,
                    unique (ma_benh_nhan, ngay_cham_diem))
                """);
        jdbc.update("insert into benhnhan values (1), (2)");
        jdbc.update("""
                insert into hosobenhan values (1, 1, 'CAP', 'in_progress'), (2, 1, 'CAP', 'in_progress'),
                    (3, 1, 'MAN', 'completed'), (4, 1, 'MAN', 'pending'),
                    (5, 2, 'MAN', 'in_progress'), (6, 2, 'MAN', 'in_progress'), (7, 2, 'MAN', 'in_progress')
                """);
        jdbc.update("insert into benhanmaydayman values (3), (4), (5), (6)");
    }

    @Test
    void eligibilityIgnoresAcuteAndInactiveRecordsAndChoosesHighestEligibleId() throws Exception {
        mvc.perform(get(BASE + "/eligibility").with(actor("1", "patient")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value("1000"))
                .andExpect(jsonPath("$.data.eligible").value("false"))
                .andExpect(jsonPath("$.data.medical_record_id").doesNotHaveJsonPath());
        mvc.perform(get(BASE + "/eligibility").with(actor("2", "patient")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.eligible").value("true"))
                .andExpect(jsonPath("$.data.medical_record_id").value("6"));
        mvc.perform(get(BASE + "/eligibility").with(actor("2", "doctor")))
                .andExpect(status().isForbidden());
    }

    @Test
    void scoreRejectsMissingIneligibleAndOtherPatientsRecordsBeforeWriting() throws Exception {
        mvc.perform(post(BASE).with(actor("2", "patient")).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"score_date\":\"%s\",\"iss7\":\"2\",\"hss7\":\"1\"}".formatted(today)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("1002"));
        for (int recordId : new int[]{1, 3, 4, 6}) {
            mvc.perform(post(BASE).with(actor("1", "patient")).contentType(MediaType.APPLICATION_JSON)
                            .content(score(recordId)))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.code").value("1004"));
        }

        mvc.perform(post(BASE).with(actor("2", "doctor")).contentType(MediaType.APPLICATION_JSON).content(score(6)))
                .andExpect(status().isForbidden());
        mvc.perform(post(BASE).with(actor("2", "patient")).contentType(MediaType.APPLICATION_JSON).content(score(6)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.code").value("1000"))
                .andExpect(jsonPath("$.data[0].medical_record_id").value("6"));
    }

    @Test
    void cycleCreationUsesTheSameEligibilityRule() throws Exception {
        String body = "{\"start_date\":\"2026-12-29\"}";
        mvc.perform(post(BASE + "/cycles").with(actor("1", "patient"))
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(jsonPath("$.code").value("9992"));
        mvc.perform(post(BASE + "/cycles").with(actor("2", "patient"))
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.code").value("1000"));
    }

    @Test
    void dailyScoreUsesStandardCodesForValidationAndDuplicateDates() throws Exception {
        mvc.perform(post(BASE).with(actor("2", "patient")).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"medical_record_id\":\"6\",\"iss7\":\"2\",\"hss7\":\"1\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("1002"));
        mvc.perform(post(BASE).with(actor("2", "patient")).contentType(MediaType.APPLICATION_JSON)
                        .content(score(6, "invalid", "2")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("1003"));
        mvc.perform(post(BASE).with(actor("2", "patient")).contentType(MediaType.APPLICATION_JSON)
                        .content(score(6, today.toString(), "4")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("1004"));
        mvc.perform(post(BASE).with(actor("2", "patient")).contentType(MediaType.APPLICATION_JSON).content(score(6)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.code").value("1000"));
        mvc.perform(post(BASE).with(actor("2", "patient")).contentType(MediaType.APPLICATION_JSON).content(score(5)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("1010"));
    }

    @Test
    void dailyScoreRejectsFutureDatesInVietnam() throws Exception {
        mvc.perform(post(BASE).with(actor("2", "patient")).contentType(MediaType.APPLICATION_JSON)
                        .content(score(6, today.plusDays(1).toString(), "2")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("1004"))
                .andExpect(jsonPath("$.message").value("Không thể chấm điểm cho ngày trong tương lai."));
    }

    @Test
    void uniqueConstraintReturnsDuplicateCodeWhenPrecheckMissesAnExistingScore() throws Exception {
        jdbc.update("""
                insert into nhatkyuashangngay (ma_ho_so_man, ma_benh_nhan, ngay_cham_diem,
                                                diem_san_phu_hss, diem_ngua_iss, trang_thai_ngay)
                values (6, 2, ?, 1, 2, 'HOP_LE')
                """, today);
        doReturn(false).when(dailyScores).existsByMaBenhNhanAndNgayChamDiem(2L, today);

        mvc.perform(post(BASE).with(actor("2", "patient")).contentType(MediaType.APPLICATION_JSON).content(score(5)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("1010"));
    }

    @Test
    void historyRestrictsPatientOwnershipAndKeepsStaffAccess() throws Exception {
        jdbc.update("""
                insert into nhatkyuashangngay (ma_ho_so_man, ma_benh_nhan, ngay_cham_diem,
                                                diem_san_phu_hss, diem_ngua_iss, trang_thai_ngay)
                values (6, 2, ?, 1, 2, 'HOP_LE'), (6, 2, ?, 2, 2, 'HOP_LE')
                """, today.minusDays(1), today);
        String endpoint = BASE + "/patient/2";

        for (String role : new String[]{"patient", "doctor", "admin"}) {
            String viewerId = "patient".equals(role) ? "2" : "3";
            mvc.perform(get(endpoint).with(actor(viewerId, role)))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.code").value("1000"))
                    .andExpect(jsonPath("$.data[0].score_date").value(today.toString()))
                    .andExpect(jsonPath("$.data[0].daily_score").value("4"))
                    .andExpect(jsonPath("$.data[1].score_date").value(today.minusDays(1).toString()));
        }

        mvc.perform(get(endpoint).with(actor("1", "patient")))
                .andExpect(status().isForbidden()).andExpect(jsonPath("$.code").value("1009"));
        mvc.perform(get(endpoint).with(actor("2", "receptionist")))
                .andExpect(status().isForbidden()).andExpect(jsonPath("$.code").value("1009"));
    }

    @Test
    void historyDistinguishesInvalidIdsMissingPatientsAndEmptyHistory() throws Exception {
        mvc.perform(get(BASE + "/patient/invalid").with(actor("3", "doctor")))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("1003"));
        mvc.perform(get(BASE + "/patient/0").with(actor("3", "doctor")))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("1004"));
        mvc.perform(get(BASE + "/patient/900").with(actor("3", "doctor")))
                .andExpect(status().isNotFound()).andExpect(jsonPath("$.code").value("9992"));
        mvc.perform(get(BASE + "/patient/900").with(actor("1", "patient")))
                .andExpect(status().isForbidden()).andExpect(jsonPath("$.code").value("1009"));
        mvc.perform(get(BASE + "/patient/1").with(actor("1", "patient")))
                .andExpect(status().isOk()).andExpect(jsonPath("$.code").value("1000"))
                .andExpect(jsonPath("$.data.length()").value(0));
    }

    private String score(int recordId) {
        return score(recordId, today.toString(), "2");
    }

    private static String score(int recordId, String date, String iss7) {
        return """
                {"medical_record_id":"%d","score_date":"%s","iss7":"%s","hss7":"1"}
                """.formatted(recordId, date, iss7);
    }

    private static RequestPostProcessor actor(String id, String role) {
        return jwt().jwt(token -> token.subject(id)).authorities(new SimpleGrantedAuthority("ROLE_" + role));
    }
}
