package mayday.controllers;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import mayday.dto.requests.LinkAnswerImagesBatchRequest;
import mayday.dto.requests.LinkAnswerImageRequest;
import mayday.dto.requests.VoidAttachmentRequest;
import mayday.dto.responses.AnswerImagesBatchResponse;
import mayday.dto.responses.AnswerImageResponse;
import mayday.dto.responses.ApiResponse;
import mayday.dto.responses.ApiResponseEnum;
import mayday.dto.responses.ImageAttachmentResponse;
import mayday.services.storage.ImageAttachmentService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

@RestController
@RequestMapping("/api/v1")
@RequiredArgsConstructor
public class ImageAttachmentController {

    private final ImageAttachmentService imageAttachmentService;

    @PostMapping("/image-attachments/upload")
    public ResponseEntity<ApiResponse<ImageAttachmentResponse>> upload(
            @RequestParam(value = "file", required = false) MultipartFile file,
            @RequestParam(value = "medical_record_id", required = false) Long medicalRecordId,
            @RequestParam(value = "question_id", required = false) Long questionId,
            @RequestParam(value = "media_type", required = false) String mediaType,
            @RequestParam(value = "category", required = false) String category,
            @RequestParam(value = "description", required = false) String description,
            @RequestParam(value = "patient_id", required = false) Long patientId,
            Authentication authentication
    ) {
        ImageAttachmentResponse response = imageAttachmentService.upload(
                file, medicalRecordId, questionId, mediaType, category, description, patientId, authentication);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponseEnum.OK.withData(response));
    }

    @GetMapping("/image-attachments/user/{user_id}")
    public ResponseEntity<ApiResponse<List<ImageAttachmentResponse>>> getUserAttachments(
            @PathVariable("user_id") Long userId,
            Authentication authentication
    ) {
        return ResponseEntity.ok(ApiResponse.ok(imageAttachmentService.getUserAttachments(userId, authentication)));
    }

    @PostMapping("/image-attachments/{id}/void")
    public ResponseEntity<ApiResponse<ImageAttachmentResponse>> voidAttachment(
            @PathVariable("id") Long attachmentId,
            @RequestBody(required = false) VoidAttachmentRequest request,
            Authentication authentication
    ) {
        ImageAttachmentResponse response = imageAttachmentService.voidAttachment(
                attachmentId, request == null ? null : request.reason(), authentication);
        return ResponseEntity.ok(ApiResponseEnum.OK.withData(response));
    }

    @DeleteMapping("/image-attachments/{id}")
    public ResponseEntity<ApiResponse<Void>> deleteAttachment(
            @PathVariable("id") Long attachmentId,
            Authentication authentication
    ) {
        imageAttachmentService.deleteAttachment(attachmentId, authentication);
        return ResponseEntity.ok(ApiResponseEnum.OK.getResponse());
    }

    @PostMapping("/answer-images")
    public ResponseEntity<ApiResponse<AnswerImageResponse>> linkAnswerImage(
            @Valid @RequestBody LinkAnswerImageRequest request,
            Authentication authentication
    ) {
        AnswerImageResponse response = imageAttachmentService.linkAnswerImage(request, authentication);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponseEnum.OK.withData(response));
    }

    @PostMapping("/answer-images/batch")
    public ResponseEntity<ApiResponse<AnswerImagesBatchResponse>> linkAnswerImagesBatch(
            @Valid @RequestBody LinkAnswerImagesBatchRequest request,
            Authentication authentication
    ) {
        AnswerImagesBatchResponse response =
                imageAttachmentService.linkAnswerImagesBatch(request, authentication);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponseEnum.OK.withData(response));
    }

    @GetMapping("/answer-images/{answer_id}")
    public ResponseEntity<ApiResponse<List<AnswerImageResponse>>> getAnswerImages(
            @PathVariable("answer_id") Long answerId,
            Authentication authentication
    ) {
        return ResponseEntity.ok(ApiResponse.ok(imageAttachmentService.getAnswerImages(answerId, authentication)));
    }

    @DeleteMapping("/answer-images/{id}")
    public ResponseEntity<ApiResponse<Void>> unlinkAnswerImage(
            @PathVariable("id") Long answerImageId,
            Authentication authentication
    ) {
        imageAttachmentService.unlinkAnswerImage(answerImageId, authentication);
        return ResponseEntity.ok(ApiResponseEnum.OK.getResponse());
    }
}
