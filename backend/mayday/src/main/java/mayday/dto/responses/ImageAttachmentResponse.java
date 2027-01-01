package mayday.dto.responses;

import com.fasterxml.jackson.annotation.JsonProperty;

import java.time.OffsetDateTime;

public record ImageAttachmentResponse(
        @JsonProperty("attachment_id") String attachmentId,
        @JsonProperty("user_id") String userId,
        @JsonProperty("medical_record_id") String medicalRecordId,
        @JsonProperty("question_id") String questionId,
        @JsonProperty("file_name") String fileName,
        @JsonProperty("file_type") String fileType,
        @JsonProperty("file_url") String fileUrl,
        @JsonProperty("media_type") String mediaType,
        @JsonProperty("category") String category,
        @JsonProperty("description") String description,
        @JsonProperty("file_size") String fileSize,
        @JsonProperty("created_at") String createdAt,
        @JsonProperty("file_url_expires_at") OffsetDateTime fileUrlExpiresAt,
        @JsonProperty("is_voided") boolean isVoided,
        @JsonProperty("void_reason") String voidReason
) {
}
