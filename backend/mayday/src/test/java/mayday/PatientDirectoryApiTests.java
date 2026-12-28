package mayday;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(properties = {
        "spring.config.import=",
        "spring.datasource.url=jdbc:h2:mem:patient-directory-test;DB_CLOSE_DELAY=-1",
        "spring.datasource.driver-class-name=org.h2.Driver", "spring.datasource.username=sa",
        "spring.datasource.password=", "spring.jpa.hibernate.ddl-auto=create-drop"
})
@AutoConfigureMockMvc
@WithMockUser(username = "1", roles = "doctor")
@Transactional
class PatientDirectoryApiTests {
    @DynamicPropertySource
    static void testKeys(DynamicPropertyRegistry properties) throws Exception {
        PatientTestKeys.register(properties);
    }

    @Autowired MockMvc mvc;
    @Autowired JdbcTemplate db;

    @Test
    void sortsAllPagesAndRanksFilteredSearchResults() throws Exception {
        db.update("insert into nguoi(ma_nguoi, ho_ten, so_dien_thoai, thoi_diem_tao, thoi_diem_cap_nhat) values (81,'Đông','0902',now(),now()),(82,'Đông Anh','0901',now(),now()),(83,'Mai','0903',now(),now())");
        db.update("insert into benhnhan(ma_benh_nhan) values (81),(82),(83)");
        var endpoint = "/api/v1/doctor/patients";
        mvc.perform(get(endpoint).param("sort_by","phone").param("sort_dir","desc").param("page","2").param("limit","1"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data[0].user_id").value(81));
        mvc.perform(get(endpoint).param("keyword","DONG anh").param("limit","1"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.total_records").value("2"))
                .andExpect(jsonPath("$.data[0].user_id").value(82));
    }
}
