package mayday.forms;

import com.jayway.jsonpath.JsonPath;
import mayday.DoctorFunctionalityBaseTest;
import mayday.dto.requests.CreateSectionRequest;
import mayday.dto.requests.CreateTemplateRequest;
import mayday.dto.responses.ApiResponseEnum;
import mayday.repositories.CauHoiRepository;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import tools.jackson.databind.ObjectMapper;

import static mayday.utils.TextUtils.getUniqueName;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
@AutoConfigureMockMvc
public class QuestionControllerTest extends DoctorFunctionalityBaseTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private CauHoiRepository cauHoiRepository;

    private int templateId;
    private int sectionId;

    @BeforeAll
    public void setup() throws Exception {
        super.setup();

        CreateTemplateRequest templateRequest = new CreateTemplateRequest(
                getUniqueName("SC_TMPL_TEST"),
                getUniqueName("Template mẫu "),
                getUniqueName("Template mẫu "),
                "1",
                "NHAP"
        );
        var createResultString = mockMvc.perform(
                        post("/api/templates")
                                .header("Authorization", "Bearer " + getTestDoctorJwtToken())
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(objectMapper.writeValueAsString(templateRequest))
                ).andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(ApiResponseEnum.OK.getCode()))
                .andReturn().getResponse().getContentAsString();
        templateId = JsonPath.read(createResultString, "$.data.id");
        assert (templateId > 0);

        CreateSectionRequest sectionRequest = new CreateSectionRequest(
                getUniqueName("Section "),
                "1",
                "1",
                "doctor"
        );
        var sectionCreateResultString = mockMvc.perform(
                post("/api/templates/{templateId}/sections", templateId)
                        .header("Authorization", "Bearer " + getTestDoctorJwtToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(sectionRequest))
        ).andReturn().getResponse().getContentAsString();
        sectionId = JsonPath.read(sectionCreateResultString, "$.data.sectionId");
        assert (sectionId > 0);
    }

    @Test
    public void createValidQuestionWithNoOptionShouldBeOk() throws Exception {
        var content =
                """
                        {
                            "question_id": "Q_TEST_1",
                            "question_text": "Cau hoi mau",
                            "type_question": "text",
                            "placeholder": "Nhap cau hoi mau",
                            "order": "1"
                        }
                        """;
        createQuestion(content);
    }

    @Test
    public void createValidQuestionWithOptionsShouldBeOk() throws Exception {
        var content =
                """
                        {
                             "question_id": "Q_TEST_RADIO_1",
                             "question_text": "Cau hoi nhieu lua chon mau",
                             "type_question": "radio",
                             "order": "2",
                             "options": [
                                 {
                                     "option_text": "Co",
                                     "option_value": "YES",
                                     "order": 1
                                 },
                                 {
                                     "option_text": "Khong",
                                     "option_value": "NO",
                                     "order": 2
                                 }
                             ]
                        }
                        """;
        createQuestion(content);
    }

    @Test
    public void createValidQuestionWithParentQuestionShouldBeOk() throws Exception {
        var content =
                """
                        {
                            "question_id": "Q_TEST_P1",
                            "question_text": "Cau hoi mau",
                            "type_question": "text",
                            "placeholder": "Nhap cau hoi mau",
                            "order": "1"
                        }
                        """;
        int parentQuestionId = createQuestion(content);
        var content2 =
                """
                        {
                            "question_id": "Q_TEST_C2",
                            "question_text": "Cau hoi mau",
                            "type_question": "text",
                            "placeholder": "Nhap cau hoi mau",
                            "order": "2",
                            "parent_question_id": "%d",
                            "show_if_answer": {
                                "gia_tri": "abc"
                            }
                        }
                        """.formatted(parentQuestionId);
        createQuestion(content2);

    }


    private int createQuestion(String content) throws Exception {
        String createQuestionResponse = mockMvc.perform(
                        post("/api/templates/sections/{sectionId}/questions", sectionId)
                                .header("Authorization", "Bearer " + getTestDoctorJwtToken())
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(content)
                ).andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(ApiResponseEnum.OK.getCode()))
                .andReturn().getResponse().getContentAsString();
        return JsonPath.read(createQuestionResponse, "$.data.question_id");

    }

    @AfterAll
    public void teardown() throws Exception {
        mockMvc.perform(
                delete("/api/templates/{templateId}", templateId)
        );
    }
}
