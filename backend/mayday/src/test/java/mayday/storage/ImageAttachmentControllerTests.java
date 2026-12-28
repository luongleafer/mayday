package mayday.storage;

import mayday.dto.requests.LinkAnswerImageRequest;
import mayday.dto.responses.AnswerImageResponse;
import mayday.dto.responses.ApiResponseEnum;
import mayday.dto.responses.ImageAttachmentResponse;
import mayday.services.storage.ImageAttachmentService;
import mayday.controllers.ImageAttachmentController;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith(MockitoExtension.class)
class ImageAttachmentControllerTests {

    @Mock
    private ImageAttachmentService imageAttachmentService;

    @InjectMocks
    private ImageAttachmentController controller;

    @Test
    void uploadRouteReturnsApiEnvelopeAndSuccessCode() throws Exception {
        Authentication authentication = new UsernamePasswordAuthenticationToken("100", "ignored");
        MockMultipartFile file = new MockMultipartFile("file", "photo.png", "image/png", new byte[]{1});
        ImageAttachmentResponse response = new ImageAttachmentResponse(
                "55", "100", null, null, "photo.png", "image/png", "https://storage.example/signed", "image",
                null, null, "1", "2026-12-28T01:00:00Z");
        when(imageAttachmentService.upload(file, null, null, null, null, null, authentication))
                .thenReturn(response);

        MockMvc mockMvc = MockMvcBuilders.standaloneSetup(controller).build();

        mockMvc.perform(multipart("/api/v1/image-attachments/upload")
                        .file(file)
                        .principal(authentication))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.code").value(ApiResponseEnum.OK.getCodeAsString()))
                .andExpect(jsonPath("$.data.attachment_id").value("55"))
                .andExpect(jsonPath("$.data.file_url").value("https://storage.example/signed"));
        verify(imageAttachmentService).upload(file, null, null, null, null, null, authentication);
    }

    @Test
    void answerImageRouteAcceptsAndReturnsOptionValue() throws Exception {
        Authentication authentication = new UsernamePasswordAuthenticationToken("100", "ignored");
        ImageAttachmentResponse attachment = new ImageAttachmentResponse(
                "55", "100", null, null, "photo.png", "image/png", "https://storage.example/signed", "image",
                null, null, "1", "2026-12-28T01:00:00Z");
        AnswerImageResponse response = new AnswerImageResponse(
                "91", "70", "55", "front_view", attachment, "2026-12-28T01:00:00Z");
        LinkAnswerImageRequest request = new LinkAnswerImageRequest(70L, 55L, "front_view");
        when(imageAttachmentService.linkAnswerImage(request, authentication)).thenReturn(response);
        MockMvc mockMvc = MockMvcBuilders.standaloneSetup(controller).build();

        mockMvc.perform(post("/api/v1/answer-images")
                        .principal(authentication)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "answer_id": 70,
                                  "attachment_id": 55,
                                  "option_value": "front_view"
                                }
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.code").value(ApiResponseEnum.OK.getCodeAsString()))
                .andExpect(jsonPath("$.data.option_value").value("front_view"))
                .andExpect(jsonPath("$.data.attachment_id").value("55"));
        verify(imageAttachmentService).linkAnswerImage(request, authentication);
    }
}
