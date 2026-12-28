package mayday;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.test.context.support.WithAnonymousUser;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.annotation.Transactional;

import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(properties = {
        "spring.config.import=",
        "spring.datasource.url=jdbc:h2:mem:patient-search-sort-test;DB_CLOSE_DELAY=-1",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.datasource.username=sa", "spring.datasource.password=",
        "spring.jpa.hibernate.ddl-auto=create-drop"
})
@AutoConfigureMockMvc
@WithMockUser(username = "1", roles = "doctor")
@Transactional
class PatientSearchSortApiTests {
    private static final String ENDPOINT = "/api/v1/doctor/patients";

    @DynamicPropertySource
    static void testKeys(DynamicPropertyRegistry properties) throws Exception {
        PatientTestKeys.register(properties);
    }

    @Autowired MockMvc mvc;
    @Autowired JdbcTemplate db;

    @BeforeEach
    void fixtures() {
        patient(81, "Nguyễn Văn An", "0901000002", "Nam", "1980-01-01");
        patient(82, "Đỗ Bình", "0901000001", "Nu", "1995-01-01");
        patient(83, "Nguyễn Văn Bình", "0901000003", "Nam", "1990-01-01");
        patient(84, "Staff 1", "0901000006", "Nam", "2000-01-01");
        patient(85, "Staff 2", "0901000005", "Nu", "2001-01-01");
        patient(86, "Staff 3", "0901000004", "Nam", "2002-01-01");
    }

    private void patient(long id, String name, String phone, String gender, String birthday) {
        db.update("insert into nguoi(ma_nguoi,ho_ten,so_dien_thoai,gioi_tinh,ngay_sinh,thoi_diem_tao,thoi_diem_cap_nhat) values (?,?,?,?,?,now(),now())",
                id, name, phone, gender, java.sql.Date.valueOf(birthday));
        db.update("insert into benhnhan(ma_benh_nhan) values (?)", id);
    }

    private MockHttpServletRequestBuilder sorted(String field, String direction, String keyword) {
        var request = get(ENDPOINT).param("sort_by", field).param("sort_dir", direction);
        return keyword == null ? request : request.param("keyword", keyword);
    }

    @Test
    void sortsVietnameseNamesConsistentlyWithAndWithoutSearchBeforePagination() throws Exception {
        for (String keyword : new String[] {null, "0901"}) {
            mvc.perform(sorted("full_name", "asc", keyword))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.data[*].user_id", contains(82, 81, 83, 84, 85, 86)));
            mvc.perform(sorted("full_name", "desc", keyword))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.data[*].user_id", contains(86, 85, 84, 83, 81, 82)));
            mvc.perform(sorted("full_name", "asc", keyword).param("page", "2").param("limit", "2"))
                    .andExpect(status().isOk()).andExpect(jsonPath("$.total_records").value("6"))
                    .andExpect(jsonPath("$.data[*].user_id", contains(83, 84)));
        }
    }

    @Test
    void explicitPhoneAndNameSortOverrideRelevanceForFilteredResults() throws Exception {
        for (String keyword : new String[] {null, "Staff"}) {
            var ascending = keyword == null ? new Integer[] {82, 81, 83, 86, 85, 84} : new Integer[] {86, 85, 84};
            var descending = keyword == null ? new Integer[] {84, 85, 86, 83, 81, 82} : new Integer[] {84, 85, 86};
            mvc.perform(sorted("phone", "asc", keyword)).andExpect(status().isOk())
                    .andExpect(jsonPath("$.data[*].user_id", contains(ascending)));
            mvc.perform(sorted("phone", "desc", keyword)).andExpect(status().isOk())
                    .andExpect(jsonPath("$.data[*].user_id", contains(descending)));
        }
        mvc.perform(sorted("full_name", "desc", "Staff")).andExpect(status().isOk())
                .andExpect(jsonPath("$.data[*].user_id", contains(86, 85, 84)));
    }

    @Test
    void searchesVietnameseWithoutAccentsAndPreservesFiltersAndTotals() throws Exception {
        for (String keyword : new String[] {"Nguyễn Văn An", "NGUYEN VAN AN", "nguye\u0302\u0303n va\u0306n an"}) {
            mvc.perform(get(ENDPOINT).param("keyword", keyword).param("limit", "1"))
                    .andExpect(status().isOk()).andExpect(jsonPath("$.code").value("1000"))
                    .andExpect(jsonPath("$.data[0].user_id").value(81))
                    .andExpect(jsonPath("$.total_records").value("2"));
        }
        mvc.perform(get(ENDPOINT).param("keyword", "do binh").param("gender", "Nu").param("min_year", "1995"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data[*].user_id", contains(82)))
                .andExpect(jsonPath("$.total_records").value("1"));
        mvc.perform(sorted("phone", "desc", "nguyen").param("gender", "Nam").param("max_year", "1980"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data[*].user_id", contains(81)));
    }

    @Test
    void findsFormattedPhoneNumbersAndReturnsEmptyForMissingOrOutOfRangeResults() throws Exception {
        mvc.perform(get(ENDPOINT).param("keyword", "0901 000 002"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data[*].user_id", contains(81)));
        for (String keyword : new String[] {"zzzzzz", "0901000099", "---"}) {
            mvc.perform(sorted("phone", "asc", keyword)).andExpect(status().isOk())
                    .andExpect(jsonPath("$.data", hasSize(0))).andExpect(jsonPath("$.total_records").value("0"));
        }
        mvc.perform(sorted("phone", "desc", "Staff").param("page", "10").param("limit", "2"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data", hasSize(0)))
                .andExpect(jsonPath("$.total_records").value("3"));
    }

    @Test
    void rejectsUnknownSortFieldsAndDirections() throws Exception {
        mvc.perform(sorted("year_of_birth", "asc", null)).andExpect(status().isBadRequest());
        mvc.perform(sorted("phone", "sideways", "Staff")).andExpect(status().isBadRequest());
    }

    @Test
    @WithAnonymousUser
    void requiresAuthentication() throws Exception {
        mvc.perform(get(ENDPOINT)).andExpect(status().isUnauthorized());
    }

    @Test
    @WithMockUser(username = "81", roles = "patient")
    void preventsPatientsFromSearchingTheDirectory() throws Exception {
        mvc.perform(sorted("phone", "asc", "nguyen")).andExpect(status().isForbidden());
    }
}
