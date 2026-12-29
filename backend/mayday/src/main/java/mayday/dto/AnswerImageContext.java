package mayday.dto;

public record AnswerImageContext(Long ownerId, Long medicalRecordId, Long questionId, Long sessionId) {
    public AnswerImageContext(Long ownerId, Long medicalRecordId, Long questionId) {
        this(ownerId, medicalRecordId, questionId, null);
    }
}
