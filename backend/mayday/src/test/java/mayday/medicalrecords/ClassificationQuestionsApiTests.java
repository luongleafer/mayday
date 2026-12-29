package mayday.medicalrecords;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = {
        "spring.config.import=",
        "spring.datasource.url=jdbc:h2:mem:classification-questions-test;MODE=PostgreSQL;DB_CLOSE_DELAY=-1",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.jpa.hibernate.ddl-auto=create-drop"
})
@AutoConfigureMockMvc
@Transactional
@WithMockUser(roles = "patient")
class ClassificationQuestionsApiTests {
    private static final String ENDPOINT = "/api/v1/medical_records/classify-questions";

    @Autowired MockMvc mvc;
    @Autowired JdbcTemplate db;

    @Test
    void returnsQuestionsAndOptionsFromThePublishedClassificationVersionInOrder() throws Exception {
        db.update("""
                insert into danhmucloaimau(ma_loai_mau, ten_loai)
                values ('PHAN_LOAI', 'Phân loại'), ('BENH_AN', 'Bệnh án')
                """);
        db.update("""
                insert into maubieu(ma_mau, ma_code, phien_ban, loai_mau, ten_mau, trang_thai,
                                    thoi_diem_tao, thoi_diem_cap_nhat, thoi_diem_phat_hanh)
                values (10, 'PHAN_LOAI_KHAM', 1, 'PHAN_LOAI', 'Mẫu đã phát hành', 'DANG_DUNG', now(), now(), now()),
                       (20, 'PHAN_LOAI_KHAM', 2, 'PHAN_LOAI', 'Bản nháp mới', 'NHAP', now(), now(), null),
                       (30, 'MAU_KHAM', 1, 'BENH_AN', 'Mẫu bệnh án', 'DANG_DUNG', now(), now(), now())
                """);
        db.update("""
                insert into phanmau(ma_phan, ma_mau, tieu_de, thu_tu)
                values (101, 10, 'Phần sau', 2), (102, 10, 'Phần đầu', 1),
                       (201, 20, 'Phần nháp', 1), (301, 30, 'Phần bệnh án', 1)
                """);
        db.update("""
                insert into cauhoi(ma_cau_hoi, ma_mau, ma_phan, ma_code, noi_dung,
                                   loai_cau_hoi, thu_tu, bat_buoc, ma_cau_hoi_cha, don_vi)
                values (1, 10, 102, 'CAU_DAU', 'Câu từ bản phát hành', 'CHON_MOT', 1, true, null, null),
                       (2, 10, 102, 'CAU_TIEP', 'Câu tiếp theo', 'CO_KHONG', 2, false, 1, null),
                       (3, 10, 101, 'SO_TUAN', 'Số tuần', 'SO', 1, true, null, 'tuần'),
                       (4, 20, 201, 'CAU_NHAP', 'Câu ở bản nháp', 'CHU', 1, true, null, null),
                       (5, 30, 301, 'CAU_BENH_AN', 'Câu ở mẫu bệnh án', 'CHU', 1, true, null, null)
                """);
        db.update("""
                insert into luachon(ma_lua_chon, ma_cau_hoi, loai_cau_hoi, ma_code, noi_dung, thu_tu)
                values (71, 1, 'CHON_MOT', 'LUA_CHON_SAU', 'Lựa chọn sau', 2),
                       (72, 1, 'CHON_MOT', 'LUA_CHON_DAU', 'Lựa chọn đầu', 1)
                """);

        mvc.perform(get(ENDPOINT))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value("1000"))
                .andExpect(jsonPath("$.classification_template_id").value(10))
                .andExpect(jsonPath("$.classification_template_version").value(1))
                .andExpect(jsonPath("$.data.length()").value(3))
                .andExpect(jsonPath("$.data[0].question_id").value("CAU_DAU"))
                .andExpect(jsonPath("$.data[0].question_text").value("Câu từ bản phát hành"))
                .andExpect(jsonPath("$.data[0].type_question").value("radio"))
                .andExpect(jsonPath("$.data[0].options[0].id").value(72))
                .andExpect(jsonPath("$.data[0].options[0].option_value").value("LUA_CHON_DAU"))
                .andExpect(jsonPath("$.data[0].options[1].option_value").value("LUA_CHON_SAU"))
                .andExpect(jsonPath("$.data[1].question_id").value("CAU_TIEP"))
                .andExpect(jsonPath("$.data[1].parent_question_id").value("CAU_DAU"))
                .andExpect(jsonPath("$.data[1].is_required").value(false))
                .andExpect(jsonPath("$.data[2].question_id").value("SO_TUAN"))
                .andExpect(jsonPath("$.data[2].type_question").value("number"))
                .andExpect(jsonPath("$.data[2].unit").value("tuần"))
                .andExpect(jsonPath("$.data[2].options").isEmpty());
    }

    @Test
    void returnsNotFoundWhenNoClassificationTemplateIsPublished() throws Exception {
        mvc.perform(get(ENDPOINT))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("9992"));
    }
}
