package mayday.forms;

import com.jayway.jsonpath.JsonPath;
import mayday.DoctorFunctionalityBaseTest;
import mayday.dto.requests.CreateSectionRequest;
import mayday.dto.requests.CreateTemplateRequest;
import mayday.dto.responses.ApiResponse;
import mayday.dto.responses.ApiResponseEnum;
import mayday.entities.bieumaukham.NguoiTraLoiType;
import mayday.repositories.PhanMauRepository;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.ObjectMapper;

import static mayday.utils.TextUtils.getUniqueName;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
@AutoConfigureMockMvc
public class SectionControllerTest extends DoctorFunctionalityBaseTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private PhanMauRepository phanMauRepository;

    private int templateId = 0;

    @BeforeAll
    @Transactional
    public void setup() throws Exception {
        super.setup();

        CreateTemplateRequest request = new CreateTemplateRequest(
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
                                .content(objectMapper.writeValueAsString(request))
                ).andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(ApiResponseEnum.OK.getCode()))
                .andReturn().getResponse().getContentAsString();
        templateId = JsonPath.read(createResultString, "$.data.id");
        assert (templateId > 0);
    }

    @Test
    public void createNewValidSectionShouldSuccess() throws Exception {
        CreateSectionRequest request = new CreateSectionRequest(
                getUniqueName("Section "),
                "1",
                "1",
                "doctor"
        );
        long newSectionId = successfullyCreateNewSection(request);
        var newSection = phanMauRepository.findById(newSectionId).orElse(null);
        assertNotNull(newSection);
        assertEquals(request.title(), newSection.getTieuDe());
        assertEquals(request.order(), newSection.getThuTu());
        assertEquals(true, newSection.getBatBuoc());
        assertEquals(NguoiTraLoiType.BAC_SI, newSection.getNguoiTraLoi());
        deleteSection(newSectionId);
    }

    @Test
    public void cannotCreateSectionForATemplateThatDoesNotExist() throws Exception {
        CreateSectionRequest request = new CreateSectionRequest(
                getUniqueName("Section "),
                "1",
                "1",
                "doctor"
        );
        mockMvc.perform(
                post("/api/templates/{templateId}/sections", 99999)
                        .header("Authorization", "Bearer " + getTestDoctorJwtToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request))
        ).andExpect(jsonPath("$.code").value(ApiResponseEnum.NOT_FOUND.getCode()));
    }

    @Test
    public void cannotCreateTwoSectionsWithTheSameOrder() throws Exception {
        CreateSectionRequest request1 = new CreateSectionRequest(
                getUniqueName("Section "),
                "1",
                "1",
                "doctor"
        );
        CreateSectionRequest request2 = new CreateSectionRequest(
                getUniqueName("Section 2 "),
                "1",
                "1",
                "doctor"
        );
        long newSectionId = successfullyCreateNewSection(request1);
        createSection(request2).andExpect(
                jsonPath("$.code").value(ApiResponseEnum.INVALID_PARAMETER_VALUE.getCode())
        );
        deleteSection(newSectionId);
    }

    @Test
    public void validEditShouldBeSuccessful() throws Exception {
        CreateSectionRequest createRequest = new CreateSectionRequest(
                getUniqueName("Section "),
                "1",
                "1",
                "doctor"
        );
        CreateSectionRequest editRequest = new CreateSectionRequest(
                getUniqueName("Section 2 "),
                null,
                null,
                null
        );
        long newSectionId = successfullyCreateNewSection(createRequest);
        editSection(newSectionId, editRequest)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(ApiResponseEnum.OK.getCode()));
        var updatedSection = phanMauRepository.findById(newSectionId).orElse(null);
        assertNotNull(updatedSection);
        assertEquals(editRequest.title(), updatedSection.getTieuDe());
        deleteSection(newSectionId);
    }

    @Test
    public void sectionOrderCannotBeChangedToExistingOrder() throws Exception {
        CreateSectionRequest request1 = new CreateSectionRequest(
                getUniqueName("Section "),
                "1",
                "1",
                "doctor"
        );
        CreateSectionRequest request2 = new CreateSectionRequest(
                getUniqueName("Section 2 "),
                "2",
                "1",
                "doctor"
        );
        long firstSectionId = successfullyCreateNewSection(request1);
        long secondSectionId = successfullyCreateNewSection(request2);
        CreateSectionRequest editRequest = new CreateSectionRequest(null, "2", null, null);
        editSection(firstSectionId, editRequest)
                .andExpect(jsonPath("$.code").value(ApiResponseEnum.INVALID_PARAMETER_VALUE.getCode()));
        deleteSection(firstSectionId);
        deleteSection(secondSectionId);
    }

    public int successfullyCreateNewSection(CreateSectionRequest request) throws Exception {
        var responseString = createSection(request)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(ApiResponseEnum.OK.getCode()))
                .andExpect(jsonPath("$.data.sectionId").exists())
                .andReturn().getResponse().getContentAsString();
        return JsonPath.read(responseString, "$.data.sectionId");
    }

    public ResultActions createSection(CreateSectionRequest request) throws Exception {
        return mockMvc.perform(
                post("/api/templates/{templateId}/sections", templateId)
                        .header("Authorization", "Bearer " + getTestDoctorJwtToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request))
        );
    }

    public ResultActions editSection(Long sectionId, CreateSectionRequest request) throws Exception {
        return mockMvc.perform(
                put("/api/templates/sections/{sectionId}", sectionId)
                        .header("Authorization", "Bearer " + getTestDoctorJwtToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request))
        );
    }

    public void deleteSection(long sectionId) throws Exception {
        mockMvc.perform(delete("/api/templates/sections/{sectionId}", sectionId)
                                .header("Authorization", "Bearer " + getTestDoctorJwtToken())
                )
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(ApiResponseEnum.OK.getCode()));
    }

    @AfterAll
    public void teardown() throws Exception {
        mockMvc.perform(delete("/api/templates/{id}", templateId)
                                .header("Authorization", "Bearer " + getTestDoctorJwtToken())
                ).andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(ApiResponseEnum.OK.getCode()));

    }


}
