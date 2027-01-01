package mayday.services.storage;

import com.google.cloud.storage.StorageException;
import jakarta.persistence.EntityManager;
import lombok.RequiredArgsConstructor;
import mayday.dto.AnswerImageContext;
import mayday.dto.requests.LinkAnswerImagesBatchRequest;
import mayday.dto.requests.LinkAnswerImageRequest;
import mayday.dto.responses.AnswerImagesBatchResponse;
import mayday.dto.responses.AnswerImageResponse;
import mayday.dto.responses.ApiResponseEnum;
import mayday.dto.responses.ImageAttachmentResponse;
import mayday.entities.hosobenhan.HoSoBenhAn;
import mayday.entities.lesion.AnswerImage;
import mayday.entities.lesion.TepDinhKem;
import mayday.entities.nguoi.TaiKhoan;
import mayday.exceptions.api.ApiException;
import mayday.repositories.AnswerContextRepository;
import mayday.repositories.AnswerImageRepository;
import mayday.repositories.HoSoBenhAnRepository;
import mayday.repositories.PhienKhamRepository;
import mayday.repositories.TaiKhoanRepository;
import mayday.repositories.TepDinhKemRepository;
import mayday.services.notifications.BusinessNotificationService;
import mayday.utils.PersistenceUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.hibernate.exception.ConstraintViolationException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.InvalidMediaTypeException;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.time.OffsetDateTime;

@Service
@RequiredArgsConstructor
public class ImageAttachmentService {

    private static final Logger LOGGER = LoggerFactory.getLogger(ImageAttachmentService.class);
    private static final String LESION_PHOTO_ATTACHMENT_FK = "fk_anhtonthuong_tepdinhkem";
    private static final int MAX_FILE_NAME_LENGTH = 255;
    private static final int MAX_MEDIA_TYPE_LENGTH = 50;
    private static final int MAX_CATEGORY_LENGTH = 100;
    private static final int MAX_IMAGES_PER_ANSWER = 10;

    private final GcsStorageService gcsStorageService;
    private final TepDinhKemRepository tepDinhKemRepository;
    private final AnswerImageRepository answerImageRepository;
    private final AnswerContextRepository answerContextRepository;
    private final TaiKhoanRepository taiKhoanRepository;
    private final HoSoBenhAnRepository hoSoBenhAnRepository;
    private final PhienKhamRepository phienKhamRepository;
    private final JdbcTemplate jdbcTemplate;
    private final EntityManager entityManager;

    @Autowired(required = false)
    private BusinessNotificationService businessNotificationService;

    @Transactional
    public ImageAttachmentResponse upload(
            MultipartFile file,
            Long medicalRecordId,
            Long questionId,
            String mediaType,
            String category,
            String description,
            Long patientId,
            Authentication authentication
    ) {
        TaiKhoan owner = requirePatient(authentication);
        if (patientId != null && patientId <= 0) {
            throw apiError(HttpStatus.BAD_REQUEST, ApiResponseEnum.INVALID_PARAMETER_VALUE,
                    "patient_id must be a positive number");
        }
        if (patientId != null && !patientId.equals(owner.getMaNguoi())) {
            throw apiError(HttpStatus.FORBIDDEN, ApiResponseEnum.UNAUTHORIZED,
                    "Cannot upload an attachment for another user");
        }
        if (file == null || file.isEmpty()) {
            throw apiError(HttpStatus.BAD_REQUEST, ApiResponseEnum.NOT_ENOUGH_PARAMETER,
                    "A non-empty image file is required");
        }
        if (file.getSize() > GcsStorageService.MAX_IMAGE_SIZE_BYTES) {
            throw apiError(HttpStatus.PAYLOAD_TOO_LARGE, ApiResponseEnum.FILE_TOO_BIG,
                    "Image must not exceed 10 MiB");
        }
        if (questionId != null && questionId <= 0) {
            throw apiError(HttpStatus.BAD_REQUEST, ApiResponseEnum.INVALID_PARAMETER_VALUE,
                    "question_id must be a positive number");
        }
        if (medicalRecordId != null && medicalRecordId <= 0) {
            throw apiError(HttpStatus.BAD_REQUEST, ApiResponseEnum.INVALID_PARAMETER_VALUE,
                    "medical_record_id must be a positive number");
        }
        if (questionId != null) {
            Long questionCount = jdbcTemplate.queryForObject(
                    "SELECT COUNT(*) FROM public.cauhoi WHERE ma_cau_hoi = ?",
                    Long.class,
                    questionId
            );
            if (questionCount == null || questionCount == 0) {
                throw apiError(HttpStatus.BAD_REQUEST, ApiResponseEnum.INVALID_PARAMETER_VALUE,
                        "question_id does not identify an existing question");
            }
        }
        HoSoBenhAn medicalRecord = null;
        if (medicalRecordId != null) {
            medicalRecord = hoSoBenhAnRepository.findById(medicalRecordId)
                    .orElseThrow(() -> apiError(HttpStatus.NOT_FOUND, ApiResponseEnum.NOT_FOUND,
                            "Medical record not found"));
            if (medicalRecord.getMaBenhNhan() == null || !owner.getMaNguoi().equals(medicalRecord.getMaBenhNhan())) {
                throw apiError(HttpStatus.FORBIDDEN, ApiResponseEnum.UNAUTHORIZED,
                        "Cannot link an attachment to another user's medical record");
            }
            if ("completed".equalsIgnoreCase(medicalRecord.getTrangThai())
                    || "cancelled".equalsIgnoreCase(medicalRecord.getTrangThai())) {
                throw apiError(HttpStatus.BAD_REQUEST, ApiResponseEnum.INVALID_PARAMETER_VALUE,
                        "Medical record is closed");
            }
        }

        String originalFileName = normalizeFileName(file.getOriginalFilename());
        String normalizedMediaType = normalizeText(mediaType);
        if (normalizedMediaType == null) {
            normalizedMediaType = "image";
        }
        if (!"image".equalsIgnoreCase(normalizedMediaType)) {
            throw apiError(HttpStatus.BAD_REQUEST, ApiResponseEnum.INVALID_PARAMETER_VALUE,
                    "Only image media_type is supported");
        }
        String fileType = normalizeFileType(file.getContentType());
        validateMetadata(originalFileName, fileType, category);

        byte[] imageBytes;
        try {
            imageBytes = file.getBytes();
        } catch (IOException exception) {
            throw apiError(HttpStatus.INTERNAL_SERVER_ERROR, ApiResponseEnum.EXCEPTION,
                    "Unable to read image file");
        }
        if (imageBytes.length > GcsStorageService.MAX_IMAGE_SIZE_BYTES) {
            throw apiError(HttpStatus.PAYLOAD_TOO_LARGE, ApiResponseEnum.FILE_TOO_BIG,
                    "Image must not exceed 10 MiB");
        }

        String objectKey;
        try {
            objectKey = gcsStorageService.uploadImage(imageBytes, fileType);
        } catch (UnsupportedImageFormatException exception) {
            throw apiError(HttpStatus.BAD_REQUEST, ApiResponseEnum.INVALID_PARAMETER_TYPE,
                    exception.getMessage());
        } catch (StorageException exception) {
            LOGGER.error("GCS image upload failed", exception);
            throw apiError(HttpStatus.INTERNAL_SERVER_ERROR, ApiResponseEnum.FILE_UPLOAD_FAILED,
                    "GCS image upload failed");
        } catch (GcsUploadException exception) {
            LOGGER.error("GCS image upload failed", exception);
            throw apiError(HttpStatus.INTERNAL_SERVER_ERROR, ApiResponseEnum.FILE_UPLOAD_FAILED,
                    "GCS image upload failed");
        } catch (IllegalArgumentException exception) {
            throw apiError(HttpStatus.BAD_REQUEST, ApiResponseEnum.INVALID_PARAMETER_TYPE,
                    "Image bytes are malformed or do not match the declared image type");
        }
        boolean cleanupOnRollbackRegistered = registerUploadCleanupOnRollback(objectKey);
        try {
            TepDinhKem attachment = new TepDinhKem();
            attachment.setHoSoBenhAn(medicalRecord);
            attachment.setMaHoSo(medicalRecordId);
            attachment.setTaiKhoan(owner);
            attachment.setTenTepGoc(originalFileName);
            attachment.setDuongDanLuuTru(objectKey);
            attachment.setDinhDangTep(fileType);
            attachment.setLoaiPhuongTien("image");
            attachment.setDungLuongByte((long) imageBytes.length);
            attachment.setPhanLoaiMucDich(normalizeText(category));
            attachment.setMoTaTep(normalizeText(description));
            attachment.setMaCauHoi(questionId);
            attachment.setTrangThaiAnh("ACTIVE");
            TepDinhKem saved = tepDinhKemRepository.saveAndFlush(attachment);
            return toAttachmentResponse(saved);
        } catch (RuntimeException exception) {
            if (!cleanupOnRollbackRegistered) {
                cleanupGcsObject(objectKey, exception);
            }
            throw exception;
        }
    }

    @Transactional(readOnly = true)
    public List<ImageAttachmentResponse> getUserAttachments(Long userId, Authentication authentication) {
        boolean isPatient = hasRole(authentication, "patient");
        boolean isDoctor = hasRole(authentication, "doctor");
        if (!isPatient && !isDoctor) {
            throw apiError(HttpStatus.FORBIDDEN, ApiResponseEnum.UNAUTHORIZED,
                    "Only patients or doctors may read image attachments");
        }
        TaiKhoan caller = resolveOwner(authentication);
        if (userId == null || userId <= 0) {
            throw apiError(HttpStatus.BAD_REQUEST, ApiResponseEnum.INVALID_PARAMETER_VALUE,
                    "user_id must be a positive number");
        }
        if (isPatient) {
            requireSameOwner(userId, caller.getMaNguoi());
            TaiKhoan target = taiKhoanRepository.findByNguoi_MaNguoi(userId)
                    .orElseThrow(() -> apiError(HttpStatus.NOT_FOUND, ApiResponseEnum.NOT_FOUND, "User not found"));
            return tepDinhKemRepository.findByTaiKhoan_MaTaiKhoanOrderByThoiDiemTaoDesc(target.getMaTaiKhoan())
                    .stream()
                    .filter(attachment -> !isVoided(attachment))
                    .map(this::toAttachmentResponse)
                    .toList();
        }
        if (!taiKhoanRepository.existsByMaNguoi(userId)) {
            throw apiError(HttpStatus.NOT_FOUND, ApiResponseEnum.NOT_FOUND, "User not found");
        }
        if (!phienKhamRepository.existsByHoSoBenhAn_MaBenhNhanAndMaBacSi(userId, caller.getMaNguoi())) {
            throw apiError(HttpStatus.FORBIDDEN, ApiResponseEnum.UNAUTHORIZED,
                    "Doctor is not assigned to this patient");
        }
        TaiKhoan target = taiKhoanRepository.findByNguoi_MaNguoi(userId)
                .orElseThrow(() -> apiError(HttpStatus.NOT_FOUND, ApiResponseEnum.NOT_FOUND, "User not found"));
        Long doctorId = caller.getMaNguoi();
        return tepDinhKemRepository.findByTaiKhoan_MaTaiKhoanOrderByThoiDiemTaoDesc(target.getMaTaiKhoan())
                .stream()
                .filter(attachment -> !isVoided(attachment))
                .filter(attachment -> {
                    Long attachmentRecordId = attachment.getMaHoSo();
                    if (attachmentRecordId == null && attachment.getHoSoBenhAn() != null) {
                        attachmentRecordId = attachment.getHoSoBenhAn().getMaHoSo();
                    }
                    return attachmentRecordId != null
                            && phienKhamRepository.existsByMaHoSoAndMaBacSi(attachmentRecordId, doctorId);
                })
                .map(this::toAttachmentResponse)
                .toList();
    }

    @Transactional
    public void deleteAttachment(Long attachmentId, Authentication authentication) {
        TaiKhoan caller = requirePatient(authentication);
        requirePositiveId(attachmentId, "attachment_id");
        TepDinhKem attachment = findAttachmentById(attachmentId);
        requireAttachmentOwner(attachment, caller);
        if (isVoided(attachment)) {
            throw apiError(HttpStatus.CONFLICT, ApiResponseEnum.ACTION_DONE, "Attachment has been voided");
        }
        Long deleteRecordId = attachment.getMaHoSo();
        if (deleteRecordId == null && attachment.getHoSoBenhAn() != null) deleteRecordId = attachment.getHoSoBenhAn().getMaHoSo();
        if (deleteRecordId != null) {
            HoSoBenhAn rec = hoSoBenhAnRepository.findById(deleteRecordId).orElse(null);
            if (rec != null && ("completed".equalsIgnoreCase(rec.getTrangThai()) || "cancelled".equalsIgnoreCase(rec.getTrangThai()))) {
                throw apiError(HttpStatus.BAD_REQUEST, ApiResponseEnum.INVALID_PARAMETER_VALUE, "Medical record is closed");
            }
            if (attachment.getHoSoBenhAn() != null && ("completed".equalsIgnoreCase(attachment.getHoSoBenhAn().getTrangThai()) || "cancelled".equalsIgnoreCase(attachment.getHoSoBenhAn().getTrangThai()))) {
                throw apiError(HttpStatus.BAD_REQUEST, ApiResponseEnum.INVALID_PARAMETER_VALUE, "Medical record is closed");
            }
        }
        Long lesionPhotoCount = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM public.anhchuptonthuong WHERE ma_tep_dinh_kem = ?",
                Long.class,
                attachmentId
        );
        if (lesionPhotoCount != null && lesionPhotoCount > 0) {
            throw apiError(HttpStatus.CONFLICT, ApiResponseEnum.INVALID_PARAMETER_VALUE,
                    "Attachment is referenced by a lesion photo");
        }

        gcsStorageService.requireBucket();
        String objectKey = attachment.getDuongDanLuuTru();
        try {
            tepDinhKemRepository.delete(attachment);
            entityManager.flush();
        } catch (DataIntegrityViolationException exception) {
            if (isLesionPhotoForeignKeyViolation(exception)) {
                throw apiError(HttpStatus.CONFLICT, ApiResponseEnum.INVALID_PARAMETER_VALUE,
                        "Attachment is referenced by a lesion photo");
            }
            throw exception;
        }
        deleteGcsObjectAfterCommit(attachmentId, objectKey);
    }

    @Transactional
    public ImageAttachmentResponse voidAttachment(Long attachmentId, String reason, Authentication authentication) {
        TaiKhoan caller = requirePatient(authentication);
        requirePositiveId(attachmentId, "attachment_id");
        String validatedReason = validateVoidReason(reason);
        TepDinhKem attachment = findAttachmentById(attachmentId);
        requireAttachmentOwner(attachment, caller);
        if (isVoided(attachment)) {
            throw apiError(HttpStatus.CONFLICT, ApiResponseEnum.ACTION_DONE, "Attachment has been voided");
        }
        Long voidRecordId = attachment.getMaHoSo();
        if (voidRecordId == null && attachment.getHoSoBenhAn() != null) voidRecordId = attachment.getHoSoBenhAn().getMaHoSo();
        if (voidRecordId != null) {
            String st = null;
            HoSoBenhAn rec = hoSoBenhAnRepository.findById(voidRecordId).orElse(null);
            if (rec != null) st = rec.getTrangThai();
            else if (attachment.getHoSoBenhAn() != null) st = attachment.getHoSoBenhAn().getTrangThai();
            if (st != null && ("completed".equalsIgnoreCase(st) || "cancelled".equalsIgnoreCase(st))) {
                throw apiError(HttpStatus.FORBIDDEN, ApiResponseEnum.UNAUTHORIZED, "Medical record is closed");
            }
        }
        attachment.setTrangThaiAnh("VOIDED");
        attachment.setLyDoHuyAnh(validatedReason);
        attachment.setMaNguoiHuyAnh(caller.getMaNguoi());
        attachment.setThoiDiemHuyAnh(OffsetDateTime.now());
        TepDinhKem saved = tepDinhKemRepository.saveAndFlush(attachment);
        return toAttachmentResponse(saved);
    }

    @Transactional
    public AnswerImageResponse linkAnswerImage(
            LinkAnswerImageRequest request,
            Authentication authentication
    ) {
        if (request == null || request.answerId() == null || request.attachmentId() == null) {
            throw apiError(HttpStatus.BAD_REQUEST, ApiResponseEnum.NOT_ENOUGH_PARAMETER,
                    "answer_id and attachment_id are required");
        }
        if (request.answerId() <= 0 || request.attachmentId() <= 0) {
            throw apiError(HttpStatus.BAD_REQUEST, ApiResponseEnum.INVALID_PARAMETER_VALUE,
                    "answer_id and attachment_id must be positive numbers");
        }
        if (request.optionValue() != null && request.optionValue().length() > 100) {
            throw apiError(HttpStatus.BAD_REQUEST, ApiResponseEnum.INVALID_PARAMETER_VALUE,
                    "option_value must not exceed 100 characters");
        }
        TaiKhoan caller = requirePatient(authentication);
        AnswerImageContext answer = requireAnswerForUpdate(request.answerId());
        requireOwnedAnswer(answer, caller.getMaNguoi());
        requirePreVisitEditableAnswer(answer);
        TaiKhoan answerOwner = caller;
        TepDinhKem attachment = findAttachmentById(request.attachmentId());
        requireAttachmentOwner(attachment, answerOwner);
        if (isVoided(attachment)) {
            throw apiError(HttpStatus.BAD_REQUEST, ApiResponseEnum.INVALID_PARAMETER_VALUE,
                    "Attachment has been voided");
        }
        ensureAnswerImageContextMatches(answer, attachment, answer.ownerId());

        if (answerImageRepository.existsByMaCauTraLoiAndTepDinhKem_MaTepDinhKem(
                request.answerId(), request.attachmentId())) {
            throw apiError(HttpStatus.CONFLICT, ApiResponseEnum.ACTION_DONE,
                    "This image is already linked to the answer");
        }
        if (answerImageRepository.countByMaCauTraLoi(request.answerId()) >= MAX_IMAGES_PER_ANSWER) {
            throw apiError(HttpStatus.CONFLICT, ApiResponseEnum.IMAGES_NUMBER_EXCEEDED,
                    "Answer image limit exceeded");
        }

        AnswerImage mapping = new AnswerImage();
        mapping.setMaCauTraLoi(request.answerId());
        mapping.setTepDinhKem(attachment);
        mapping.setOptionValue(request.optionValue());
        AnswerImage saved;
        try {
            saved = answerImageRepository.saveAndFlush(mapping);
        } catch (DataIntegrityViolationException exception) {
            if (PersistenceUtils.isUniqueConstraintViolation(exception)) {
                throw apiError(HttpStatus.CONFLICT, ApiResponseEnum.ACTION_DONE,
                        "This image is already linked to the answer");
            }
            throw exception;
        }
        if (businessNotificationService != null) {
            businessNotificationService.onAnswerImageChanged(
                    answer.medicalRecordId(), answer.sessionId(), request.answerId(), true, 1);
        }
        return toAnswerImageResponse(saved, attachment);
    }

    @Transactional
    public AnswerImagesBatchResponse linkAnswerImagesBatch(
            LinkAnswerImagesBatchRequest request,
            Authentication authentication
    ) {
        if (request == null || request.answerId() == null || request.attachments() == null
                || request.attachments().isEmpty()) {
            throw apiError(HttpStatus.BAD_REQUEST, ApiResponseEnum.NOT_ENOUGH_PARAMETER,
                    "answer_id and a non-empty attachments array are required");
        }
        if (request.answerId() <= 0) {
            throw apiError(HttpStatus.BAD_REQUEST, ApiResponseEnum.INVALID_PARAMETER_VALUE,
                    "answer_id must be a positive number");
        }
        if (request.attachments().size() > MAX_IMAGES_PER_ANSWER) {
            throw apiError(HttpStatus.CONFLICT, ApiResponseEnum.IMAGES_NUMBER_EXCEEDED,
                    "Answer image limit exceeded");
        }
        TaiKhoan caller = requirePatient(authentication);
        AnswerImageContext answer = requireAnswerForUpdate(request.answerId());
        requireOwnedAnswer(answer, caller.getMaNguoi());
        requirePreVisitEditableAnswer(answer);
        TaiKhoan answerOwner = caller;

        List<Long> attachmentIds = new ArrayList<>(request.attachments().size());
        Set<Long> uniqueAttachmentIds = new HashSet<>();
        for (LinkAnswerImagesBatchRequest.AttachmentReference reference : request.attachments()) {
            if (reference == null || reference.attachmentId() == null) {
                throw apiError(HttpStatus.BAD_REQUEST, ApiResponseEnum.NOT_ENOUGH_PARAMETER,
                        "Every attachment must include attachment_id");
            }
            Long attachmentId = reference.attachmentId();
            if (attachmentId <= 0) {
                throw apiError(HttpStatus.BAD_REQUEST, ApiResponseEnum.INVALID_PARAMETER_VALUE,
                        "attachment_id must be a positive number");
            }
            if (!uniqueAttachmentIds.add(attachmentId)) {
                throw apiError(HttpStatus.CONFLICT, ApiResponseEnum.ACTION_DONE,
                        "This image is already linked to the answer");
            }
            attachmentIds.add(attachmentId);
        }

        List<TepDinhKem> attachments = new ArrayList<>(attachmentIds.size());
        for (Long attachmentId : attachmentIds) {
            TepDinhKem attachment = findAttachmentById(attachmentId);
            requireAttachmentOwner(attachment, answerOwner);
            if (isVoided(attachment)) {
                throw apiError(HttpStatus.BAD_REQUEST, ApiResponseEnum.INVALID_PARAMETER_VALUE,
                        "Attachment has been voided");
            }
            ensureAnswerImageContextMatches(answer, attachment, answer.ownerId());
            if (answerImageRepository.existsByMaCauTraLoiAndTepDinhKem_MaTepDinhKem(
                    request.answerId(), attachmentId)) {
                throw apiError(HttpStatus.CONFLICT, ApiResponseEnum.ACTION_DONE,
                        "This image is already linked to the answer");
            }
            attachments.add(attachment);
        }
        if (answerImageRepository.countByMaCauTraLoi(request.answerId()) + attachments.size()
                > MAX_IMAGES_PER_ANSWER) {
            throw apiError(HttpStatus.CONFLICT, ApiResponseEnum.IMAGES_NUMBER_EXCEEDED,
                    "Answer image limit exceeded");
        }

        List<AnswerImage> mappings = attachments.stream().map(attachment -> {
            AnswerImage mapping = new AnswerImage();
            mapping.setMaCauTraLoi(request.answerId());
            mapping.setTepDinhKem(attachment);
            return mapping;
        }).toList();
        List<AnswerImage> savedMappings;
        try {
            savedMappings = answerImageRepository.saveAllAndFlush(mappings);
        } catch (DataIntegrityViolationException exception) {
            if (PersistenceUtils.isUniqueConstraintViolation(exception)) {
                throw apiError(HttpStatus.CONFLICT, ApiResponseEnum.ACTION_DONE,
                        "This image is already linked to the answer");
            }
            throw exception;
        }
        List<AnswerImagesBatchResponse.DataItem> responses = savedMappings.stream()
                .map(mapping -> new AnswerImagesBatchResponse.DataItem(
                        String.valueOf(mapping.getId()),
                        String.valueOf(mapping.getMaCauTraLoi()),
                        String.valueOf(mapping.getTepDinhKem().getMaTepDinhKem())))
                .toList();
        if (businessNotificationService != null) {
            businessNotificationService.onAnswerImageChanged(
                    answer.medicalRecordId(), answer.sessionId(), request.answerId(), true, responses.size());
        }
        return new AnswerImagesBatchResponse(String.valueOf(responses.size()), responses);
    }

    @Transactional(readOnly = true)
    public List<AnswerImageResponse> getAnswerImages(Long answerId, Authentication authentication) {
        boolean isPatient = hasRole(authentication, "patient");
        boolean isDoctor = hasRole(authentication, "doctor");
        if (!isPatient && !isDoctor) {
            throw apiError(HttpStatus.FORBIDDEN, ApiResponseEnum.UNAUTHORIZED,
                    "Only the patient or assigned doctor may read answer images");
        }
        TaiKhoan caller = resolveOwner(authentication);
        AnswerImageContext answer = requireAnswer(answerId);
        if (isPatient) {
            requireOwnedAnswer(answer, caller.getMaNguoi());
        } else {
            requireDoctorAssignedToAnswer(answer, caller.getMaNguoi());
        }
        return answerImageRepository.findByMaCauTraLoiOrderByCreatedAtAsc(answerId)
                .stream()
                .filter(mapping -> !isVoided(mapping.getTepDinhKem()))
                .map(mapping -> {
                    if (isPatient) {
                        requireAttachmentOwner(mapping.getTepDinhKem(), caller);
                    } else {
                        requireAttachmentPersonOwner(mapping.getTepDinhKem(), answer.ownerId());
                    }
                    return toAnswerImageResponse(mapping, mapping.getTepDinhKem());
                })
                .toList();
    }

    @Transactional
    public void unlinkAnswerImage(Long answerImageId, Authentication authentication) {
        TaiKhoan caller = requirePatient(authentication);
        requirePositiveId(answerImageId, "id");
        AnswerImage mapping = answerImageRepository.findById(answerImageId)
                .orElseThrow(this::attachmentNotFound);
        AnswerImageContext answer = requireAnswer(mapping.getMaCauTraLoi());
        requireOwnedAnswer(answer, caller.getMaNguoi());
        requirePreVisitEditableAnswer(answer);
        requireAttachmentOwner(mapping.getTepDinhKem(), caller);
        answerImageRepository.delete(mapping);
        if (businessNotificationService != null) {
            businessNotificationService.onAnswerImageChanged(
                    answer.medicalRecordId(), answer.sessionId(), mapping.getMaCauTraLoi(), false, 1);
        }
    }

    private TaiKhoan resolveOwner(Authentication authentication) {
        if (authentication == null || authentication.getName() == null) {
            throw apiError(HttpStatus.FORBIDDEN, ApiResponseEnum.UNAUTHORIZED, "Cannot identify user");
        }
        long userId;
        try {
            userId = Long.parseLong(authentication.getName());
        } catch (NumberFormatException exception) {
            throw apiError(HttpStatus.FORBIDDEN, ApiResponseEnum.UNAUTHORIZED, "Cannot identify user");
        }
        return taiKhoanRepository.findByNguoi_MaNguoi(userId)
                .orElseThrow(() -> apiError(HttpStatus.NOT_FOUND, ApiResponseEnum.NOT_FOUND,
                        "Authenticated user not found"));
    }

    private void requireSameOwner(Long requestedUserId, Long ownerId) {
        if (requestedUserId == null || !requestedUserId.equals(ownerId)) {
            throw apiError(HttpStatus.FORBIDDEN, ApiResponseEnum.UNAUTHORIZED,
                    "Cannot access another user's attachments");
        }
    }

    private TaiKhoan requirePatient(Authentication authentication) {
        TaiKhoan owner = resolveOwner(authentication);
        if (!hasRole(authentication, "patient")) {
            throw apiError(HttpStatus.FORBIDDEN, ApiResponseEnum.UNAUTHORIZED,
                    "Only patients may manage their image attachments");
        }
        return owner;
    }

    private boolean hasRole(Authentication authentication, String role) {
        return authentication != null && authentication.getAuthorities().stream()
                .anyMatch(authority -> ("ROLE_" + role).equals(authority.getAuthority()));
    }

    private HoSoBenhAn requireOwnedOpenMedicalRecord(Long medicalRecordId, Long ownerId) {
        HoSoBenhAn record = hoSoBenhAnRepository.findById(medicalRecordId)
                .orElseThrow(() -> apiError(HttpStatus.NOT_FOUND, ApiResponseEnum.NOT_FOUND,
                        "Medical record not found"));
        if (record.getMaBenhNhan() == null || !ownerId.equals(record.getMaBenhNhan())) {
            throw apiError(HttpStatus.FORBIDDEN, ApiResponseEnum.UNAUTHORIZED,
                    "Cannot link an attachment to another user's medical record");
        }
        if ("completed".equalsIgnoreCase(record.getTrangThai())) {
            throw apiError(HttpStatus.BAD_REQUEST, ApiResponseEnum.INVALID_PARAMETER_VALUE,
                    "Completed medical records cannot be linked");
        }
        if ("cancelled".equalsIgnoreCase(record.getTrangThai())) {
            throw apiError(HttpStatus.BAD_REQUEST, ApiResponseEnum.INVALID_PARAMETER_VALUE,
                    "Cancelled medical records cannot be linked");
        }
        return record;
    }

    private AnswerImageContext requireAnswer(Long answerId) {
        if (answerId == null || answerId <= 0) {
            throw apiError(HttpStatus.BAD_REQUEST, ApiResponseEnum.INVALID_PARAMETER_VALUE,
                    "answer_id must be a positive number");
        }
        return answerContextRepository.findAnswerContext(answerId).orElseThrow(this::answerNotFound);
    }

    private void requireOwnedAnswer(AnswerImageContext answer, Long ownerId) {
        if (answer.ownerId() == null || !ownerId.equals(answer.ownerId())) {
            throw apiError(HttpStatus.FORBIDDEN, ApiResponseEnum.UNAUTHORIZED,
                    "Cannot access another user's answer");
        }
        validateAnswerMedicalRecord(answer);
    }

    private void requirePreVisitEditableAnswer(AnswerImageContext answer) {
        Long recordId = answer.medicalRecordId();
        if (recordId == null && answer.sessionId() != null) {
            recordId = phienKhamRepository.findById(answer.sessionId())
                    .map(session -> session.getMaHoSo() != null ? session.getMaHoSo()
                            : (session.getHoSoBenhAn() == null ? null : session.getHoSoBenhAn().getMaHoSo()))
                    .orElse(null);
        }
        if (recordId == null) {
            throw apiError(HttpStatus.FORBIDDEN, ApiResponseEnum.UNAUTHORIZED,
                    "Form images can only be changed before the visit");
        }
        HoSoBenhAn record = hoSoBenhAnRepository.findById(recordId).orElse(null);
        if (record == null) {
            throw apiError(HttpStatus.FORBIDDEN, ApiResponseEnum.UNAUTHORIZED,
                    "Form images can only be changed before the visit");
        }
        String status = record.getTrangThai();
        if (!("pending".equalsIgnoreCase(status) || "draft".equalsIgnoreCase(status))) {
            throw apiError(HttpStatus.FORBIDDEN, ApiResponseEnum.UNAUTHORIZED,
                    "Form images can only be changed before the visit");
        }
    }

    private void requireDoctorAssignedToAnswer(AnswerImageContext answer, Long doctorId) {
        validateAnswerMedicalRecord(answer);
        boolean assigned = false;
        if (answer.sessionId() != null && answer.medicalRecordId() != null) {
            assigned = phienKhamRepository.existsByMaPhienKhamAndMaHoSoAndMaBacSi(
                    answer.sessionId(), answer.medicalRecordId(), doctorId);
        } else if (answer.medicalRecordId() != null) {
            assigned = phienKhamRepository.existsByMaHoSoAndMaBacSi(answer.medicalRecordId(), doctorId);
        } else if (answer.sessionId() != null) {
            assigned = phienKhamRepository.existsByMaPhienKhamAndMaBacSi(answer.sessionId(), doctorId);
        }
        if (!assigned) {
            throw apiError(HttpStatus.FORBIDDEN, ApiResponseEnum.UNAUTHORIZED,
                    "Doctor is not assigned to this answer's medical record or session");
        }
    }

    private AnswerImageContext requireAnswerForUpdate(Long answerId) {
        if (answerId == null || answerId <= 0) {
            throw apiError(HttpStatus.BAD_REQUEST, ApiResponseEnum.INVALID_PARAMETER_VALUE,
                    "answer_id must be a positive number");
        }
        return answerContextRepository.findAnswerContextForUpdate(answerId).orElseThrow(this::answerNotFound);
    }

    private TepDinhKem findAttachmentById(Long attachmentId) {
        requirePositiveId(attachmentId, "attachment_id");
        return tepDinhKemRepository.findById(attachmentId).orElseThrow(this::attachmentNotFound);
    }

    private boolean isVoided(TepDinhKem attachment) {
        return attachment != null && "VOIDED".equalsIgnoreCase(attachment.getTrangThaiAnh());
    }

    private String validateVoidReason(String reason) {
        if (reason == null || reason.isBlank()) {
            throw apiError(HttpStatus.BAD_REQUEST, ApiResponseEnum.NOT_ENOUGH_PARAMETER,
                    "Void reason is required");
        }
        String trimmed = reason.strip();
        if (trimmed.length() > 500) {
            throw apiError(HttpStatus.BAD_REQUEST, ApiResponseEnum.INVALID_PARAMETER_VALUE,
                    "Void reason must not exceed 500 characters");
        }
        return trimmed;
    }

    private void validateAnswerMedicalRecord(AnswerImageContext answer) {
        if (answer.ownerId() == null) {
            throw apiError(HttpStatus.BAD_REQUEST, ApiResponseEnum.INVALID_PARAMETER_VALUE,
                    "Answer has no patient owner");
        }
        if (answer.medicalRecordId() != null) {
            HoSoBenhAn record = hoSoBenhAnRepository.findById(answer.medicalRecordId())
                    .orElseThrow(() -> apiError(HttpStatus.NOT_FOUND, ApiResponseEnum.NOT_FOUND,
                            "Medical record not found"));
            if (record.getMaBenhNhan() == null || !answer.ownerId().equals(record.getMaBenhNhan())) {
                throw apiError(HttpStatus.BAD_REQUEST, ApiResponseEnum.INVALID_PARAMETER_VALUE,
                        "Answer is linked to an inconsistent medical record");
            }
        }
    }

    private void requireAttachmentOwner(TepDinhKem attachment, TaiKhoan owner) {
        if (attachment.getTaiKhoan() == null || attachment.getTaiKhoan().getMaTaiKhoan() == null
                || !owner.getMaTaiKhoan().equals(attachment.getTaiKhoan().getMaTaiKhoan())) {
            throw apiError(HttpStatus.FORBIDDEN, ApiResponseEnum.UNAUTHORIZED,
                    "Cannot access another user's attachment");
        }
    }

    private void requireAttachmentPersonOwner(TepDinhKem attachment, Long ownerPersonId) {
        if (ownerPersonId == null || attachment.getTaiKhoan() == null
                || attachment.getTaiKhoan().getMaNguoi() == null
                || !ownerPersonId.equals(attachment.getTaiKhoan().getMaNguoi())) {
            throw apiError(HttpStatus.FORBIDDEN, ApiResponseEnum.UNAUTHORIZED,
                    "Answer image attachment does not belong to the patient");
        }
    }

    private void requirePositiveId(Long id, String parameterName) {
        if (id == null || id <= 0) {
            throw apiError(HttpStatus.BAD_REQUEST, ApiResponseEnum.INVALID_PARAMETER_VALUE,
                    parameterName + " must be a positive number");
        }
    }

    private void ensureAnswerImageContextMatches(
            AnswerImageContext answer,
            TepDinhKem attachment,
            Long ownerId
    ) {
        Long attachmentRecordId = attachment.getMaHoSo();
        if (attachmentRecordId == null && attachment.getHoSoBenhAn() != null) {
            attachmentRecordId = attachment.getHoSoBenhAn().getMaHoSo();
        }
        if (attachment.getMaCauHoi() != null
                && !attachment.getMaCauHoi().equals(answer.questionId())) {
            throw apiError(HttpStatus.BAD_REQUEST, ApiResponseEnum.INVALID_PARAMETER_VALUE,
                    "Attachment question_id does not match the answer question");
        }
        if (attachmentRecordId != null && !attachmentRecordId.equals(answer.medicalRecordId())) {
            throw apiError(HttpStatus.BAD_REQUEST, ApiResponseEnum.INVALID_PARAMETER_VALUE,
                    "Attachment medical_record_id does not match the answer's medical record");
        }
        if (answer.medicalRecordId() != null) {
            requireOwnedOpenMedicalRecord(answer.medicalRecordId(), ownerId);
        }
    }

    private ImageAttachmentResponse toAttachmentResponse(TepDinhKem attachment) {
        SignedReadUrl signedUrl = isVoided(attachment)
                ? null : gcsStorageService.createSignedReadUrl(attachment.getDuongDanLuuTru());
        Long medicalRecordId = attachment.getMaHoSo();
        if (medicalRecordId == null && attachment.getHoSoBenhAn() != null) {
            medicalRecordId = attachment.getHoSoBenhAn().getMaHoSo();
        }
        return new ImageAttachmentResponse(
                String.valueOf(attachment.getMaTepDinhKem()),
                attachment.getTaiKhoan() == null
                        ? null : stringValue(attachment.getTaiKhoan().getMaNguoi()),
                stringValue(medicalRecordId),
                stringValue(attachment.getMaCauHoi()),
                attachment.getTenTepGoc(),
                attachment.getDinhDangTep(),
                signedUrl == null ? null : signedUrl.url().toString(),
                attachment.getLoaiPhuongTien(),
                attachment.getPhanLoaiMucDich(),
                attachment.getMoTaTep(),
                stringValue(attachment.getDungLuongByte()),
                format(attachment.getThoiDiemTao()),
                signedUrl == null ? null : signedUrl.expiresAt(),
                isVoided(attachment),
                attachment.getLyDoHuyAnh()
        );
    }

    private AnswerImageResponse toAnswerImageResponse(AnswerImage mapping, TepDinhKem attachment) {
        return new AnswerImageResponse(
                String.valueOf(mapping.getId()),
                String.valueOf(mapping.getMaCauTraLoi()),
                String.valueOf(attachment.getMaTepDinhKem()),
                mapping.getOptionValue(),
                toAttachmentResponse(attachment),
                format(mapping.getCreatedAt())
        );
    }

    private void validateMetadata(String fileName, String mediaType, String category) {
        if (fileName.length() > MAX_FILE_NAME_LENGTH
                || mediaType.length() > MAX_MEDIA_TYPE_LENGTH
                || category != null && category.length() > MAX_CATEGORY_LENGTH) {
            throw apiError(HttpStatus.BAD_REQUEST, ApiResponseEnum.INVALID_PARAMETER_VALUE,
                    "Image metadata exceeds the supported field length");
        }
    }

    private String normalizeFileName(String fileName) {
        if (fileName == null || fileName.isBlank()) {
            return "image";
        }
        String basename = fileName.replace('\\', '/');
        basename = basename.substring(basename.lastIndexOf('/') + 1).strip();
        return basename.isEmpty() ? "image" : basename;
    }

    private String normalizeText(String value) {
        return value == null || value.isBlank() ? null : value.strip();
    }

    private boolean registerUploadCleanupOnRollback(String objectKey) {
        if (!TransactionSynchronizationManager.isSynchronizationActive()) {
            return false;
        }
        try {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCompletion(int status) {
                    if (status != STATUS_COMMITTED) {
                        cleanupGcsObject(objectKey, null);
                    }
                }
            });
            return true;
        } catch (RuntimeException exception) {
            cleanupGcsObject(objectKey, exception);
            throw exception;
        }
    }

    private void cleanupGcsObject(String objectKey, RuntimeException transactionFailure) {
        try {
            gcsStorageService.deleteImage(objectKey);
        } catch (RuntimeException cleanupFailure) {
            if (transactionFailure != null) {
                transactionFailure.addSuppressed(cleanupFailure);
            }
            LOGGER.error("GCS upload cleanup failed for object key {}", objectKey, cleanupFailure);
        }
    }

    private void deleteGcsObjectAfterCommit(Long attachmentId, String objectKey) {
        if (!TransactionSynchronizationManager.isSynchronizationActive()) {
            deleteGcsObject(attachmentId, objectKey);
            return;
        }
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                deleteGcsObject(attachmentId, objectKey);
            }
        });
    }

    private void deleteGcsObject(Long attachmentId, String objectKey) {
        try {
            gcsStorageService.deleteImage(objectKey);
        } catch (RuntimeException exception) {
            LOGGER.error(
                    "Attachment {} was deleted from the database, but GCS object {} remains; reconciliation is required",
                    attachmentId,
                    objectKey,
                    exception
            );
            throw new IllegalStateException(
                    "Attachment row was committed, but GCS object deletion failed; operational reconciliation is required",
                    exception
            );
        }
    }

    private boolean isLesionPhotoForeignKeyViolation(Throwable exception) {
        Throwable current = exception;
        while (current != null) {
            if (current instanceof ConstraintViolationException violation
                    && LESION_PHOTO_ATTACHMENT_FK.equalsIgnoreCase(violation.getConstraintName())) {
                return true;
            }
            if (current instanceof SQLException sqlException
                    && "23503".equals(sqlException.getSQLState())
                    && sqlException.getMessage() != null
                    && sqlException.getMessage().toLowerCase(Locale.ROOT)
                    .contains(LESION_PHOTO_ATTACHMENT_FK)) {
                return true;
            }
            current = current.getCause();
        }
        return false;
    }

    private String normalizeFileType(String value) {
        if (value == null || value.isBlank()) {
            throw apiError(HttpStatus.BAD_REQUEST, ApiResponseEnum.INVALID_PARAMETER_TYPE,
                    "Image content type is required");
        }
        MediaType parsed;
        try {
            parsed = MediaType.parseMediaType(value);
        } catch (InvalidMediaTypeException exception) {
            throw apiError(HttpStatus.BAD_REQUEST, ApiResponseEnum.INVALID_PARAMETER_TYPE,
                    "Image content type is invalid");
        }
        return (parsed.getType() + "/" + parsed.getSubtype()).toLowerCase(Locale.ROOT);
    }

    private String stringValue(Long value) {
        return value == null ? null : String.valueOf(value);
    }

    private String format(java.time.OffsetDateTime value) {
        return value == null ? null : value.toString();
    }

    private ApiException attachmentNotFound() {
        return apiError(HttpStatus.NOT_FOUND, ApiResponseEnum.NOT_FOUND, "Image attachment not found");
    }

    private ApiException answerNotFound() {
        return apiError(HttpStatus.NOT_FOUND, ApiResponseEnum.NOT_FOUND, "Answer not found");
    }

    private ApiException apiError(HttpStatus status, ApiResponseEnum code, String message) {
        // Slide 8 fixes response messages; keep its message text independent from internal details.
        String responseMessage = switch (code) {
            case NOT_FOUND -> "Post is not existed.";
            case ACTION_DONE -> "Action has been done previously.";
            default -> code.getMessage();
        };
        return new ApiException(status, code, responseMessage);
    }
}
