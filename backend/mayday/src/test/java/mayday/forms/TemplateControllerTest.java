package mayday.forms;

import com.jayway.jsonpath.JsonPath;
import mayday.DoctorFunctionalityBaseTest;
import mayday.dto.requests.CreateTemplateRequest;
import mayday.dto.requests.EditTemplateRequest;
import mayday.dto.responses.ApiResponseEnum;
import mayday.entities.bieumaukham.PhamViChiaSeType;
import mayday.entities.bieumaukham.TrangThaiMauType;
import mayday.repositories.MauBieuRepository;
import mayday.utils.TextUtils;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import tools.jackson.databind.ObjectMapper;

import java.time.Instant;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ContextConfiguration
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
public class TemplateControllerTest extends DoctorFunctionalityBaseTest {


    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private MauBieuRepository mauBieuRepository;

    @Autowired
    private ObjectMapper objectMapper;


    @Test
//    @WithMockUser(roles = "doctor")
    public void getAllTemplate() throws Exception {
        mockMvc.perform(
                        get("/api/templates/all").with(
                                jwt().jwt(this::buildJwtForDoctor)
                        )
                )
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(ApiResponseEnum.OK.getCode()));
    }

    @Test
    public void createAValidTemplateShouldBeSuccessful() throws Exception {
        CreateTemplateRequest request = new CreateTemplateRequest(
                getUniqueName("TMPL_TEST"),
                getUniqueName("Template mẫu "),
                getUniqueName("Template mẫu "),
                "1",
                "1",
                TrangThaiMauType.NHAP
        );
        int newTemplateId = successfullyCreatedTemplate(request);
        var newTemplateOpt = mauBieuRepository.findById((long) newTemplateId);
        assertTrue(newTemplateOpt.isPresent());
        var newTemplate = newTemplateOpt.get();
        assertEquals(request.codeTemplate(), newTemplate.getMaCode());
        assertEquals(request.name(), newTemplate.getTenMau());
        assertEquals(request.description(), newTemplate.getMoTa());
        assertEquals(request.version(), newTemplate.getPhienBan().toString());
        assertEquals(request.isActive(), newTemplate.getTrangThai().toString());
        assertEquals(PhamViChiaSeType.RIENG_TU, newTemplate.getPhamViChiaSe());

        deleteTemplate(newTemplateId);

    }

    @Test
    public void createATemplateWithEmptyVersionAndStatusShouldInitializeDefaultValue() throws Exception {
        CreateTemplateRequest request = new CreateTemplateRequest(
                getUniqueName("TMPL_TEST"),
                getUniqueName("Template mẫu "),
                null,
                null,
                null,
                null
        );
        int newTemplateId = successfullyCreatedTemplate(request);
        var newTemplateOpt = mauBieuRepository.findById((long) newTemplateId);
        assertTrue(newTemplateOpt.isPresent());
        var newTemplate = newTemplateOpt.get();
        assertEquals(request.codeTemplate(), newTemplate.getMaCode());
        assertEquals(request.name(), newTemplate.getTenMau());
        assertNull(newTemplate.getMoTa());
        assertEquals("1", newTemplate.getPhienBan().toString());
        assertEquals(TrangThaiMauType.NHAP, newTemplate.getTrangThai());
        assertEquals(PhamViChiaSeType.RIENG_TU, newTemplate.getPhamViChiaSe());

        deleteTemplate(newTemplateId);
    }

    @Test
    public void createATemplateWithExistingCodeAndVersionShouldFail() throws Exception {
        CreateTemplateRequest request1 = new CreateTemplateRequest(
                getUniqueName("TMPL_TEST"),
                getUniqueName("Template mẫu "),
                getUniqueName("Template mẫu "),
                "1",
                "1",
                TrangThaiMauType.NHAP
        );
        CreateTemplateRequest request2 = new CreateTemplateRequest(
                request1.codeTemplate(),
                getUniqueName("Template mẫu "),
                getUniqueName("Template mẫu "),
                "1",
                "1",
                TrangThaiMauType.NHAP
        );
        int template1Id = successfullyCreatedTemplate(request1);
        createTemplate(request2).andExpect(
                jsonPath("$.code").value(ApiResponseEnum.USER_EXISTED.getCode())
        );
        deleteTemplate(template1Id);
    }

    @Test
    public void createATemplateWithExistingCodeButDifferentVersionShouldBeAllowed() throws Exception {
        CreateTemplateRequest request1 = new CreateTemplateRequest(
                getUniqueName("TMPL_TEST"),
                getUniqueName("Template mẫu "),
                getUniqueName("Template mẫu "),
                "1",
                "1",
                TrangThaiMauType.NHAP
        );
        CreateTemplateRequest request2 = new CreateTemplateRequest(
                request1.codeTemplate(),
                getUniqueName("Template mẫu "),
                getUniqueName("Template mẫu "),
                "2",
                "1",
                TrangThaiMauType.NHAP
        );
        int template1Id = successfullyCreatedTemplate(request1);
        int template2Id = successfullyCreatedTemplate(request2);
        deleteTemplate(template1Id);
        deleteTemplate(template2Id);
    }

    @Test
    public void patientCannotCreateTemplate() throws Exception {
        CreateTemplateRequest request = new CreateTemplateRequest(
                getUniqueName("TMPL_TEST"),
                getUniqueName("Template mẫu "),
                getUniqueName("Template mẫu "),
                "1",
                "1",
                TrangThaiMauType.NHAP
        );
        mockMvc.perform(
                post("/api/templates")
                        .header("Authorization", "Bearer " + getTestPatientJwtToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request))
        ).andExpect(
                jsonPath("$.code").value(ApiResponseEnum.UNAUTHORIZED.getCode())
        );
    }

    @Test
    public void editTemplateMustChangeInformation() throws Exception {
        CreateTemplateRequest request = new CreateTemplateRequest(
                getUniqueName("TMPL_TEST"),
                getUniqueName("Template mẫu "),
                null,
                null,
                null,
                null
        );
        EditTemplateRequest editTemplateRequest = new EditTemplateRequest(
                getUniqueName("Template mẫu đã chỉnh sửa "),
                "Mô tả được chỉnh sửa",
                2,
                "DANG_DUNG"
        );
        int newTemplateId = successfullyCreatedTemplate(request);
        editTemplate((long) newTemplateId, editTemplateRequest)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(ApiResponseEnum.OK.getCode()));
        var newTemplateOpt = mauBieuRepository.findById((long) newTemplateId);
        assertTrue(newTemplateOpt.isPresent());
        var newTemplate = newTemplateOpt.get();
        assertEquals(editTemplateRequest.name(), newTemplate.getTenMau());
        assertEquals(editTemplateRequest.description(), newTemplate.getMoTa());
        assertEquals(editTemplateRequest.version(), newTemplate.getPhienBan());
        assertEquals(TrangThaiMauType.DANG_DUNG, newTemplate.getTrangThai());
        deleteTemplate(newTemplateId);
    }

    private int successfullyCreatedTemplate(CreateTemplateRequest request) throws Exception {
        var createResultString = createTemplate(request).andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(ApiResponseEnum.OK.getCode()))
                .andReturn().getResponse().getContentAsString();
        return JsonPath.read(createResultString, "$.data.id");
    }

    private ResultActions createTemplate(CreateTemplateRequest request) throws Exception {
        return mockMvc.perform(
                post("/api/templates")
                        .contentType(MediaType.APPLICATION_JSON)
                        .header("Authorization", "Bearer " + getTestDoctorJwtToken())
                        .content(objectMapper.writeValueAsString(request))
        );
    }

    private ResultActions editTemplate(Long templateId, EditTemplateRequest request) throws Exception {
        return mockMvc.perform(
                put("/api/templates/{id}", templateId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .header("Authorization", "Bearer " + getTestDoctorJwtToken())
                        .content(objectMapper.writeValueAsString(request))
        );
    }

    private void deleteTemplate(long templateId) throws Exception {
        mockMvc.perform(delete("/api/templates/{id}", templateId)
                                .header("Authorization", "Bearer " + getTestDoctorJwtToken())
                ).andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(ApiResponseEnum.OK.getCode()));
    }


    private void buildJwtForDoctor(Jwt.Builder builder) {
        builder.subject(getTestDoctorId().toString()).claim("role", "bac_si")
                .issuedAt(Instant.now());
    }

    private String getUniqueName(String prefix) {
        return TextUtils.getUniqueName(prefix);
    }

}
