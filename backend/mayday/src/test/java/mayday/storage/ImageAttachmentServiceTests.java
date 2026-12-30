package mayday.storage;

import com.google.cloud.storage.StorageException;
import jakarta.persistence.EntityManager;
import org.hibernate.exception.ConstraintViolationException;
import mayday.dto.AnswerImageContext;
import mayday.dto.requests.LinkAnswerImagesBatchRequest;
import mayday.dto.requests.LinkAnswerImageRequest;
import mayday.dto.responses.AnswerImagesBatchResponse;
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
import mayday.services.storage.GcsStorageService;
import mayday.services.storage.GcsUploadException;
import mayday.services.storage.ImageAttachmentService;
import mayday.services.storage.SignedReadUrl;
import mayday.services.storage.UnsupportedImageFormatException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.net.URL;
import java.sql.SQLException;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ImageAttachmentServiceTests {

    private static final long PERSON_ID = 100L;
    private static final long ACCOUNT_ID = 200L;
    private static final long ATTACHMENT_ID = 55L;
    private static final String OBJECT_KEY = "images/123e4567-e89b-12d3-a456-426614174000";

    @Mock
    private GcsStorageService gcsStorageService;
    @Mock
    private TepDinhKemRepository tepDinhKemRepository;
    @Mock
    private AnswerImageRepository answerImageRepository;
    @Mock
    private AnswerContextRepository answerContextRepository;
    @Mock
    private TaiKhoanRepository taiKhoanRepository;
    @Mock
    private HoSoBenhAnRepository hoSoBenhAnRepository;
    @Mock
    private PhienKhamRepository phienKhamRepository;
    @Mock
    private JdbcTemplate jdbcTemplate;
    @Mock
    private EntityManager entityManager;

    @InjectMocks
    private ImageAttachmentService service;

    private TaiKhoan account;
    private Authentication authentication;

    @BeforeEach
    void setUp() throws Exception {
        account = new TaiKhoan();
        account.setMaTaiKhoan(ACCOUNT_ID);
        account.setMaNguoi(PERSON_ID);
        authentication = new UsernamePasswordAuthenticationToken(
                String.valueOf(PERSON_ID), "ignored", List.of(new SimpleGrantedAuthority("ROLE_patient")));
        lenient().when(taiKhoanRepository.findByNguoi_MaNguoi(PERSON_ID)).thenReturn(Optional.of(account));
        lenient().when(gcsStorageService.createSignedReadUrl(OBJECT_KEY))
                .thenReturn(new SignedReadUrl(new URL("https://storage.example/private-signed-url"),
                        OffsetDateTime.parse("2026-12-28T01:15:00Z")));
    }

    @Test
    void uploadPersistsOwnerAndMetadataAndOnlyReturnsSignedUrl() throws Exception {
        when(gcsStorageService.uploadImage(any(byte[].class), eq("image/png"))).thenReturn(OBJECT_KEY);
        when(jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM public.cauhoi WHERE ma_cau_hoi = ?", Long.class, 17L))
                .thenReturn(1L);
        when(tepDinhKemRepository.saveAndFlush(any(TepDinhKem.class))).thenAnswer(invocation -> {
            TepDinhKem saved = invocation.getArgument(0);
            saved.setMaTepDinhKem(ATTACHMENT_ID);
            saved.setThoiDiemTao(OffsetDateTime.parse("2026-12-28T01:00:00Z"));
            return saved;
        });

        ImageAttachmentResponse response = service.upload(
                new MockMultipartFile("file", "patient.png", "image/png", new byte[]{1, 2, 3}),
                null,
                17L,
                null,
                "progress",
                "photo note",
                authentication
        );

        ArgumentCaptor<TepDinhKem> savedAttachment = ArgumentCaptor.forClass(TepDinhKem.class);
        verify(tepDinhKemRepository).saveAndFlush(savedAttachment.capture());
        TepDinhKem attachment = savedAttachment.getValue();
        assertEquals(ACCOUNT_ID, attachment.getTaiKhoan().getMaTaiKhoan());
        assertEquals(OBJECT_KEY, attachment.getDuongDanLuuTru());
        assertNull(attachment.getDuongDanUrl());
        assertEquals(17L, attachment.getMaCauHoi());
        assertEquals("image", attachment.getLoaiPhuongTien());
        assertEquals("image/png", attachment.getDinhDangTep());
        assertEquals("progress", attachment.getPhanLoaiMucDich());
        assertEquals("photo note", attachment.getMoTaTep());
        assertEquals("https://storage.example/private-signed-url", response.fileUrl());
        assertEquals(OffsetDateTime.parse("2026-12-28T01:15:00Z"), response.fileUrlExpiresAt());
        assertEquals(String.valueOf(PERSON_ID), response.userId());
        assertEquals("17", response.questionId());
    }

    @Test
    void missingAndOversizedUploadFilesReturnMergedCodesWithoutCallingStorage() {
        ApiException missing = assertThrows(ApiException.class,
                () -> service.upload(null, null, null, null, null, null, authentication));
        assertEquals(ApiResponseEnum.NOT_ENOUGH_PARAMETER, missing.getApiResponse());

        byte[] oversized = new byte[GcsStorageService.MAX_IMAGE_SIZE_BYTES + 1];
        ApiException tooLarge = assertThrows(ApiException.class, () -> service.upload(
                new MockMultipartFile("file", "large.png", "image/png", oversized),
                null, null, null, null, null, authentication));
        assertEquals(ApiResponseEnum.FILE_TOO_BIG, tooLarge.getApiResponse());
        verifyNoInteractions(gcsStorageService);
        verifyNoInteractions(tepDinhKemRepository);
    }

    @Test
    void uploadRejectsNonImageMediaTypeBeforeCallingStorage() {
        ApiException exception = assertThrows(ApiException.class, () -> service.upload(
                new MockMultipartFile("file", "clip.png", "image/png", new byte[]{1}),
                null, null, "video", null, null, authentication));

        assertEquals(ApiResponseEnum.INVALID_PARAMETER_VALUE, exception.getApiResponse());
        verifyNoInteractions(gcsStorageService);
    }

    @Test
    void unsupportedImageFormatUsesInvalidTypeCode() {
        when(gcsStorageService.uploadImage(any(byte[].class), eq("image/tiff")))
                .thenThrow(new UnsupportedImageFormatException("Unsupported image content type"));

        ApiException exception = assertThrows(ApiException.class, () -> service.upload(
                new MockMultipartFile("file", "patient.tiff", "image/tiff", new byte[]{1, 2, 3}),
                null, null, null, null, null, authentication));

        assertEquals(ApiResponseEnum.INVALID_PARAMETER_TYPE, exception.getApiResponse());
        assertEquals(400, exception.getStatus().value());
        verifyNoInteractions(tepDinhKemRepository);
    }

    @Test
    void malformedImageBytesUseInvalidTypeCode() {
        when(gcsStorageService.uploadImage(any(byte[].class), eq("image/png")))
                .thenThrow(new IllegalArgumentException("Invalid raster data"));

        ApiException exception = assertThrows(ApiException.class, () -> service.upload(
                new MockMultipartFile("file", "patient.png", "image/png", new byte[]{1, 2, 3}),
                null, null, null, null, null, authentication));

        assertEquals(ApiResponseEnum.INVALID_PARAMETER_TYPE, exception.getApiResponse());
        assertEquals(ApiResponseEnum.INVALID_PARAMETER_TYPE.getMessage(), exception.getMessage());
    }

    @Test
    void missingImageContentTypeUsesInvalidTypeCode() {
        ApiException exception = assertThrows(ApiException.class, () -> service.upload(
                new MockMultipartFile("file", "patient.png", null, new byte[]{1, 2, 3}),
                null, null, null, null, null, authentication));

        assertEquals(ApiResponseEnum.INVALID_PARAMETER_TYPE, exception.getApiResponse());
        verifyNoInteractions(gcsStorageService);
    }

    @Test
    void gcsUploadFailureUsesFileUploadFailedCode() {
        when(gcsStorageService.uploadImage(any(byte[].class), eq("image/png")))
                .thenThrow(new StorageException(503, "GCS unavailable"));

        ApiException exception = assertThrows(ApiException.class, () -> service.upload(
                new MockMultipartFile("file", "patient.png", "image/png", new byte[]{1, 2, 3}),
                null, null, null, null, null, authentication));

        assertEquals(ApiResponseEnum.FILE_UPLOAD_FAILED, exception.getApiResponse());
        assertEquals(ApiResponseEnum.FILE_UPLOAD_FAILED.getMessage(), exception.getMessage());
        assertEquals(500, exception.getStatus().value());
        verifyNoInteractions(tepDinhKemRepository);
    }

    @Test
    void wrappedGcsUploadFailureUsesFileUploadFailedCode() {
        when(gcsStorageService.uploadImage(any(byte[].class), eq("image/png")))
                .thenThrow(new GcsUploadException("GCS client unavailable", new IllegalStateException()));

        ApiException exception = assertThrows(ApiException.class, () -> service.upload(
                new MockMultipartFile("file", "patient.png", "image/png", new byte[]{1, 2, 3}),
                null, null, null, null, null, authentication));

        assertEquals(ApiResponseEnum.FILE_UPLOAD_FAILED, exception.getApiResponse());
        assertEquals(ApiResponseEnum.FILE_UPLOAD_FAILED.getMessage(), exception.getMessage());
    }

    @Test
    void uploadRollbackCleansGcsAndCleanupFailureDoesNotMaskDatabaseFailure() {
        when(gcsStorageService.uploadImage(any(byte[].class), eq("image/png"))).thenReturn(OBJECT_KEY);
        RuntimeException databaseFailure = new DataIntegrityViolationException("insert failed");
        RuntimeException cleanupFailure = new IllegalStateException("GCS delete failed");
        when(tepDinhKemRepository.saveAndFlush(any(TepDinhKem.class))).thenThrow(databaseFailure);
        doThrow(cleanupFailure).when(gcsStorageService).deleteImage(OBJECT_KEY);
        TransactionSynchronizationManager.initSynchronization();

        try {
            RuntimeException actual = assertThrows(RuntimeException.class, () -> service.upload(
                    new MockMultipartFile("file", "patient.png", "image/png", new byte[]{1, 2, 3}),
                    null, null, null, null, null, authentication));
            assertSame(databaseFailure, actual);
            verify(gcsStorageService, never()).deleteImage(OBJECT_KEY);

            TransactionSynchronization synchronization =
                    TransactionSynchronizationManager.getSynchronizations().getFirst();
            assertDoesNotThrow(() -> synchronization.afterCompletion(TransactionSynchronization.STATUS_ROLLED_BACK));

            verify(gcsStorageService).deleteImage(OBJECT_KEY);
        } finally {
            TransactionSynchronizationManager.clearSynchronization();
        }
    }

    @Test
    void userAttachmentListingRejectsOtherOwners() {
        when(taiKhoanRepository.existsByMaNguoi(999L)).thenReturn(true);
        ApiException exception = assertThrows(ApiException.class,
                () -> service.getUserAttachments(999L, authentication));

        assertEquals(ApiResponseEnum.UNAUTHORIZED, exception.getApiResponse());
        verify(tepDinhKemRepository, never()).findByTaiKhoan_MaTaiKhoanOrderByThoiDiemTaoDesc(any());
    }

    @Test
    void attachmentListReportsMissingUserBeforeOwnerMismatch() {
        when(taiKhoanRepository.existsByMaNguoi(999L)).thenReturn(false);

        ApiException exception = assertThrows(ApiException.class,
                () -> service.getUserAttachments(999L, authentication));

        assertEquals(ApiResponseEnum.NOT_FOUND, exception.getApiResponse());
        assertEquals("Post is not existed.", exception.getMessage());
    }

    @Test
    void assignedDoctorCanListPatientAttachmentsWithSignedUrls() {
        long doctorId = 300L;
        Authentication doctor = new UsernamePasswordAuthenticationToken(
                String.valueOf(doctorId), "ignored", List.of(new SimpleGrantedAuthority("ROLE_doctor")));
        TaiKhoan doctorAccount = new TaiKhoan();
        doctorAccount.setMaTaiKhoan(301L);
        doctorAccount.setMaNguoi(doctorId);
        when(taiKhoanRepository.findByNguoi_MaNguoi(doctorId)).thenReturn(Optional.of(doctorAccount));
        when(taiKhoanRepository.existsByMaNguoi(PERSON_ID)).thenReturn(true);
        when(phienKhamRepository.existsByHoSoBenhAn_MaBenhNhanAndMaBacSi(PERSON_ID, doctorId)).thenReturn(true);
        when(tepDinhKemRepository.findByTaiKhoan_MaTaiKhoanOrderByThoiDiemTaoDesc(ACCOUNT_ID))
                .thenReturn(List.of(attachment(null, null)));

        List<ImageAttachmentResponse> attachments = service.getUserAttachments(PERSON_ID, doctor);

        assertEquals(1, attachments.size());
        assertEquals("https://storage.example/private-signed-url", attachments.getFirst().fileUrl());
        assertEquals(OffsetDateTime.parse("2026-12-28T01:15:00Z"),
                attachments.getFirst().fileUrlExpiresAt());
        verify(phienKhamRepository)
                .existsByHoSoBenhAn_MaBenhNhanAndMaBacSi(PERSON_ID, doctorId);
    }

    @Test
    void unassignedDoctorCannotListPatientAttachments() {
        long doctorId = 300L;
        Authentication doctor = new UsernamePasswordAuthenticationToken(
                String.valueOf(doctorId), "ignored", List.of(new SimpleGrantedAuthority("ROLE_doctor")));
        TaiKhoan doctorAccount = new TaiKhoan();
        doctorAccount.setMaTaiKhoan(301L);
        doctorAccount.setMaNguoi(doctorId);
        when(taiKhoanRepository.findByNguoi_MaNguoi(doctorId)).thenReturn(Optional.of(doctorAccount));
        when(taiKhoanRepository.existsByMaNguoi(PERSON_ID)).thenReturn(true);
        when(phienKhamRepository.existsByHoSoBenhAn_MaBenhNhanAndMaBacSi(PERSON_ID, doctorId))
                .thenReturn(false);

        ApiException exception = assertThrows(ApiException.class,
                () -> service.getUserAttachments(PERSON_ID, doctor));

        assertEquals(ApiResponseEnum.UNAUTHORIZED, exception.getApiResponse());
        verify(tepDinhKemRepository, never()).findByTaiKhoan_MaTaiKhoanOrderByThoiDiemTaoDesc(any());
    }

    @Test
    void adminCannotListUserAttachments() {
        Authentication admin = new UsernamePasswordAuthenticationToken(
                String.valueOf(PERSON_ID), "ignored", List.of(new SimpleGrantedAuthority("ROLE_admin")));

        ApiException exception = assertThrows(ApiException.class,
                () -> service.getUserAttachments(PERSON_ID, admin));

        assertEquals(ApiResponseEnum.UNAUTHORIZED, exception.getApiResponse());
        verify(taiKhoanRepository, never()).existsByMaNguoi(any());
        verify(tepDinhKemRepository, never()).findByTaiKhoan_MaTaiKhoanOrderByThoiDiemTaoDesc(any());
    }

    @Test
    void attachmentManagementRequiresPatientRoleAndHasNoAdminBypass() {
        Authentication admin = new UsernamePasswordAuthenticationToken(
                String.valueOf(PERSON_ID), "ignored", List.of(new SimpleGrantedAuthority("ROLE_admin")));

        ApiException exception = assertThrows(ApiException.class,
                () -> service.upload(null, null, null, null, null, null, admin));

        assertEquals(ApiResponseEnum.UNAUTHORIZED, exception.getApiResponse());
        verifyNoInteractions(gcsStorageService);
    }

    @Test
    void duplicateAnswerImageIsRejectedBeforeSaving() {
        when(answerContextRepository.findAnswerContextForUpdate(70L))
                .thenReturn(Optional.of(new AnswerImageContext(PERSON_ID, null, 17L)));
        when(tepDinhKemRepository.findByMaTepDinhKemAndTaiKhoan_MaTaiKhoan(ATTACHMENT_ID, ACCOUNT_ID))
                .thenReturn(Optional.of(attachment(null, 17L)));
        when(answerImageRepository.existsByMaCauTraLoiAndTepDinhKem_MaTepDinhKem(70L, ATTACHMENT_ID))
                .thenReturn(true);

        ApiException exception = assertThrows(ApiException.class,
                () -> service.linkAnswerImage(new LinkAnswerImageRequest(70L, ATTACHMENT_ID, null), authentication));

        assertEquals(ApiResponseEnum.ACTION_DONE, exception.getApiResponse());
        assertEquals("Action has been done previously.", exception.getMessage());
        verify(answerImageRepository, never()).saveAndFlush(any());
    }

    @Test
    void singleLinkLocksAnswerAndEnforcesTenImageLimit() {
        when(answerContextRepository.findAnswerContextForUpdate(70L))
                .thenReturn(Optional.of(new AnswerImageContext(PERSON_ID, null, 17L)));
        when(tepDinhKemRepository.findByMaTepDinhKemAndTaiKhoan_MaTaiKhoan(ATTACHMENT_ID, ACCOUNT_ID))
                .thenReturn(Optional.of(attachment(null, 17L)));
        when(answerImageRepository.countByMaCauTraLoi(70L)).thenReturn(10L);

        ApiException exception = assertThrows(ApiException.class,
                () -> service.linkAnswerImage(new LinkAnswerImageRequest(70L, ATTACHMENT_ID, null), authentication));

        assertEquals(ApiResponseEnum.IMAGES_NUMBER_EXCEEDED, exception.getApiResponse());
        verify(answerContextRepository).findAnswerContextForUpdate(70L);
        verify(answerImageRepository, never()).saveAndFlush(any());
    }

    @Test
    void batchLinkCreatesLinksAndReturnsSheetDataWithStringTotal() {
        when(answerContextRepository.findAnswerContextForUpdate(70L))
                .thenReturn(Optional.of(new AnswerImageContext(PERSON_ID, null, 17L)));
        TepDinhKem first = attachment(null, 17L);
        TepDinhKem second = attachment(null, 17L);
        second.setMaTepDinhKem(56L);
        when(tepDinhKemRepository.findByMaTepDinhKemAndTaiKhoan_MaTaiKhoan(55L, ACCOUNT_ID))
                .thenReturn(Optional.of(first));
        when(tepDinhKemRepository.findByMaTepDinhKemAndTaiKhoan_MaTaiKhoan(56L, ACCOUNT_ID))
                .thenReturn(Optional.of(second));
        when(answerImageRepository.countByMaCauTraLoi(70L)).thenReturn(8L);
        when(answerImageRepository.saveAllAndFlush(any())).thenAnswer(invocation -> {
            List<AnswerImage> mappings = invocation.getArgument(0);
            for (int index = 0; index < mappings.size(); index++) {
                mappings.get(index).setId(91L + index);
                mappings.get(index).setCreatedAt(OffsetDateTime.parse("2026-12-28T01:00:00Z"));
            }
            return mappings;
        });
        LinkAnswerImagesBatchRequest request = new LinkAnswerImagesBatchRequest(70L, List.of(
                new LinkAnswerImagesBatchRequest.AttachmentReference(55L),
                new LinkAnswerImagesBatchRequest.AttachmentReference(56L)));

        AnswerImagesBatchResponse response = service.linkAnswerImagesBatch(request, authentication);

        assertEquals("2", response.total());
        assertEquals(List.of(
                        new AnswerImagesBatchResponse.DataItem("91", "70", "55"),
                        new AnswerImagesBatchResponse.DataItem("92", "70", "56")),
                response.data());
        verify(answerContextRepository).findAnswerContextForUpdate(70L);
    }

    @Test
    void batchLinkFailureDoesNotSaveAnyEarlierValidAttachment() {
        when(answerContextRepository.findAnswerContextForUpdate(70L))
                .thenReturn(Optional.of(new AnswerImageContext(PERSON_ID, null, 17L)));
        when(tepDinhKemRepository.findByMaTepDinhKemAndTaiKhoan_MaTaiKhoan(55L, ACCOUNT_ID))
                .thenReturn(Optional.of(attachment(null, 17L)));
        when(tepDinhKemRepository.findByMaTepDinhKemAndTaiKhoan_MaTaiKhoan(56L, ACCOUNT_ID))
                .thenReturn(Optional.empty());
        LinkAnswerImagesBatchRequest request = new LinkAnswerImagesBatchRequest(70L, List.of(
                new LinkAnswerImagesBatchRequest.AttachmentReference(55L),
                new LinkAnswerImagesBatchRequest.AttachmentReference(56L)));

        ApiException exception = assertThrows(ApiException.class,
                () -> service.linkAnswerImagesBatch(request, authentication));

        assertEquals(ApiResponseEnum.NOT_FOUND, exception.getApiResponse());
        verify(answerImageRepository, never()).saveAllAndFlush(any());
    }

    @Test
    void batchLinkRejectsDuplicateAttachmentIdsWithDuplicateCode() {
        when(answerContextRepository.findAnswerContextForUpdate(70L))
                .thenReturn(Optional.of(new AnswerImageContext(PERSON_ID, null, 17L)));
        LinkAnswerImagesBatchRequest request = new LinkAnswerImagesBatchRequest(70L, List.of(
                new LinkAnswerImagesBatchRequest.AttachmentReference(55L),
                new LinkAnswerImagesBatchRequest.AttachmentReference(55L)));

        ApiException exception = assertThrows(ApiException.class,
                () -> service.linkAnswerImagesBatch(request, authentication));

        assertEquals(ApiResponseEnum.ACTION_DONE, exception.getApiResponse());
        verify(tepDinhKemRepository, never())
                .findByMaTepDinhKemAndTaiKhoan_MaTaiKhoan(any(), any());
        verify(answerImageRepository, never()).saveAllAndFlush(any());
    }

    @Test
    void batchLinkRejectsRequestThatWouldExceedTenImages() {
        when(answerContextRepository.findAnswerContextForUpdate(70L))
                .thenReturn(Optional.of(new AnswerImageContext(PERSON_ID, null, 17L)));
        TepDinhKem first = attachment(null, 17L);
        TepDinhKem second = attachment(null, 17L);
        second.setMaTepDinhKem(56L);
        when(tepDinhKemRepository.findByMaTepDinhKemAndTaiKhoan_MaTaiKhoan(55L, ACCOUNT_ID))
                .thenReturn(Optional.of(first));
        when(tepDinhKemRepository.findByMaTepDinhKemAndTaiKhoan_MaTaiKhoan(56L, ACCOUNT_ID))
                .thenReturn(Optional.of(second));
        when(answerImageRepository.countByMaCauTraLoi(70L)).thenReturn(9L);
        LinkAnswerImagesBatchRequest request = new LinkAnswerImagesBatchRequest(70L, List.of(
                new LinkAnswerImagesBatchRequest.AttachmentReference(55L),
                new LinkAnswerImagesBatchRequest.AttachmentReference(56L)));

        ApiException exception = assertThrows(ApiException.class,
                () -> service.linkAnswerImagesBatch(request, authentication));

        assertEquals(ApiResponseEnum.IMAGES_NUMBER_EXCEEDED, exception.getApiResponse());
        verify(answerImageRepository, never()).saveAllAndFlush(any());
    }

    @Test
    void answerImageLinkPersistsTheAnswerAttachmentMapping() {
        when(answerContextRepository.findAnswerContextForUpdate(70L))
                .thenReturn(Optional.of(new AnswerImageContext(PERSON_ID, null, 17L)));
        when(tepDinhKemRepository.findByMaTepDinhKemAndTaiKhoan_MaTaiKhoan(ATTACHMENT_ID, ACCOUNT_ID))
                .thenReturn(Optional.of(attachment(null, 17L)));
        when(answerImageRepository.existsByMaCauTraLoiAndTepDinhKem_MaTepDinhKem(70L, ATTACHMENT_ID))
                .thenReturn(false);
        when(answerImageRepository.saveAndFlush(any(AnswerImage.class))).thenAnswer(invocation -> {
            AnswerImage saved = invocation.getArgument(0);
            saved.setId(91L);
            saved.setCreatedAt(OffsetDateTime.parse("2026-12-28T01:00:00Z"));
            return saved;
        });

        var response = service.linkAnswerImage(
                new LinkAnswerImageRequest(70L, ATTACHMENT_ID, "front_view"), authentication);

        ArgumentCaptor<AnswerImage> savedMapping = ArgumentCaptor.forClass(AnswerImage.class);
        verify(answerImageRepository).saveAndFlush(savedMapping.capture());
        assertEquals(70L, savedMapping.getValue().getMaCauTraLoi());
        assertEquals(ATTACHMENT_ID, savedMapping.getValue().getTepDinhKem().getMaTepDinhKem());
        assertEquals("front_view", savedMapping.getValue().getOptionValue());
        assertEquals("70", response.answerId());
        assertEquals("55", response.attachmentId());
        assertEquals("front_view", response.optionValue());
        assertEquals("55", response.attachment().attachmentId());
        assertEquals("https://storage.example/private-signed-url", response.attachment().fileUrl());
        assertEquals(OffsetDateTime.parse("2026-12-28T01:15:00Z"),
                response.attachment().fileUrlExpiresAt());
    }

    @Test
    void answerImageListReturnsPersistedOptionValue() {
        when(answerContextRepository.findAnswerContext(70L))
                .thenReturn(Optional.of(new AnswerImageContext(PERSON_ID, null, 17L)));
        AnswerImage mapping = new AnswerImage();
        mapping.setId(91L);
        mapping.setMaCauTraLoi(70L);
        mapping.setOptionValue("front_view");
        mapping.setTepDinhKem(attachment(null, 17L));
        when(answerImageRepository.findByMaCauTraLoiOrderByCreatedAtAsc(70L))
                .thenReturn(List.of(mapping));

        var responses = service.getAnswerImages(70L, authentication);

        assertEquals(1, responses.size());
        assertEquals("front_view", responses.getFirst().optionValue());
        assertEquals("55", responses.getFirst().attachmentId());
    }

    @Test
    void assignedDoctorCanReadAnswerImagesButCannotManageAttachments() {
        long doctorId = 300L;
        Authentication doctor = new UsernamePasswordAuthenticationToken(
                String.valueOf(doctorId), "ignored", List.of(new SimpleGrantedAuthority("ROLE_doctor")));
        TaiKhoan doctorAccount = new TaiKhoan();
        doctorAccount.setMaTaiKhoan(301L);
        doctorAccount.setMaNguoi(doctorId);
        when(taiKhoanRepository.findByNguoi_MaNguoi(doctorId)).thenReturn(Optional.of(doctorAccount));
        when(answerContextRepository.findAnswerContext(70L))
                .thenReturn(Optional.of(new AnswerImageContext(PERSON_ID, 80L, 17L, 90L)));
        when(hoSoBenhAnRepository.findById(80L)).thenReturn(Optional.of(medicalRecord(80L, "pending")));
        when(phienKhamRepository.existsByMaHoSoAndMaBacSi(80L, doctorId))
                .thenReturn(true);
        AnswerImage mapping = new AnswerImage();
        mapping.setId(91L);
        mapping.setMaCauTraLoi(70L);
        mapping.setTepDinhKem(attachment(null, 17L));
        when(answerImageRepository.findByMaCauTraLoiOrderByCreatedAtAsc(70L)).thenReturn(List.of(mapping));

        List<?> images = service.getAnswerImages(70L, doctor);

        assertEquals(1, images.size());
        ApiException exception = assertThrows(ApiException.class,
                () -> service.upload(null, null, null, null, null, null, doctor));
        assertEquals(ApiResponseEnum.UNAUTHORIZED, exception.getApiResponse());
    }

    @Test
    void adminCannotReadAnswerImages() {
        Authentication admin = new UsernamePasswordAuthenticationToken(
                String.valueOf(PERSON_ID), "ignored", List.of(new SimpleGrantedAuthority("ROLE_admin")));

        ApiException exception = assertThrows(ApiException.class,
                () -> service.getAnswerImages(70L, admin));

        assertEquals(ApiResponseEnum.UNAUTHORIZED, exception.getApiResponse());
        verifyNoInteractions(answerContextRepository);
        verify(answerImageRepository, never()).findByMaCauTraLoiOrderByCreatedAtAsc(70L);
    }

    @Test
    void unassignedDoctorCannotReadAnswerImages() {
        long doctorId = 300L;
        Authentication doctor = new UsernamePasswordAuthenticationToken(
                String.valueOf(doctorId), "ignored", List.of(new SimpleGrantedAuthority("ROLE_doctor")));
        TaiKhoan doctorAccount = new TaiKhoan();
        doctorAccount.setMaTaiKhoan(301L);
        doctorAccount.setMaNguoi(doctorId);
        when(taiKhoanRepository.findByNguoi_MaNguoi(doctorId)).thenReturn(Optional.of(doctorAccount));
        when(answerContextRepository.findAnswerContext(70L))
                .thenReturn(Optional.of(new AnswerImageContext(PERSON_ID, 80L, 17L, 90L)));
        when(hoSoBenhAnRepository.findById(80L)).thenReturn(Optional.of(medicalRecord(80L, "pending")));
        when(phienKhamRepository.existsByMaHoSoAndMaBacSi(80L, doctorId))
                .thenReturn(false);

        ApiException exception = assertThrows(ApiException.class, () -> service.getAnswerImages(70L, doctor));

        assertEquals(ApiResponseEnum.UNAUTHORIZED, exception.getApiResponse());
        verify(answerImageRepository, never()).findByMaCauTraLoiOrderByCreatedAtAsc(70L);
    }

    @Test
    void recordAssignedDoctorCanReadAnswerImagesWhenAnswerHasNoSession() {
        long doctorId = 300L;
        Authentication doctor = new UsernamePasswordAuthenticationToken(
                String.valueOf(doctorId), "ignored", List.of(new SimpleGrantedAuthority("ROLE_doctor")));
        TaiKhoan doctorAccount = new TaiKhoan();
        doctorAccount.setMaTaiKhoan(301L);
        doctorAccount.setMaNguoi(doctorId);
        when(taiKhoanRepository.findByNguoi_MaNguoi(doctorId)).thenReturn(Optional.of(doctorAccount));
        when(answerContextRepository.findAnswerContext(70L))
                .thenReturn(Optional.of(new AnswerImageContext(PERSON_ID, 80L, 17L, null)));
        when(hoSoBenhAnRepository.findById(80L)).thenReturn(Optional.of(medicalRecord(80L, "pending")));
        when(phienKhamRepository.existsByMaHoSoAndMaBacSi(80L, doctorId)).thenReturn(true);
        AnswerImage mapping = new AnswerImage();
        mapping.setId(91L);
        mapping.setMaCauTraLoi(70L);
        mapping.setTepDinhKem(attachment(null, 17L));
        when(answerImageRepository.findByMaCauTraLoiOrderByCreatedAtAsc(70L)).thenReturn(List.of(mapping));

        var images = service.getAnswerImages(70L, doctor);

        assertEquals(1, images.size());
        assertEquals("55", images.getFirst().attachmentId());
        verify(phienKhamRepository).existsByMaHoSoAndMaBacSi(80L, doctorId);
    }

    @Test
    void assignedDoctorCannotReadImageAttachedToAnotherPatient() {
        long doctorId = 300L;
        Authentication doctor = new UsernamePasswordAuthenticationToken(
                String.valueOf(doctorId), "ignored", List.of(new SimpleGrantedAuthority("ROLE_doctor")));
        TaiKhoan doctorAccount = new TaiKhoan();
        doctorAccount.setMaTaiKhoan(301L);
        doctorAccount.setMaNguoi(doctorId);
        TaiKhoan otherPatientAccount = new TaiKhoan();
        otherPatientAccount.setMaTaiKhoan(201L);
        otherPatientAccount.setMaNguoi(101L);
        when(taiKhoanRepository.findByNguoi_MaNguoi(doctorId)).thenReturn(Optional.of(doctorAccount));
        when(answerContextRepository.findAnswerContext(70L))
                .thenReturn(Optional.of(new AnswerImageContext(PERSON_ID, 80L, 17L, 90L)));
        when(hoSoBenhAnRepository.findById(80L)).thenReturn(Optional.of(medicalRecord(80L, "pending")));
        when(phienKhamRepository.existsByMaHoSoAndMaBacSi(80L, doctorId))
                .thenReturn(true);
        AnswerImage mapping = new AnswerImage();
        mapping.setId(91L);
        mapping.setMaCauTraLoi(70L);
        TepDinhKem foreignAttachment = attachment(null, 17L);
        foreignAttachment.setTaiKhoan(otherPatientAccount);
        mapping.setTepDinhKem(foreignAttachment);
        when(answerImageRepository.findByMaCauTraLoiOrderByCreatedAtAsc(70L)).thenReturn(List.of(mapping));

        ApiException exception = assertThrows(ApiException.class, () -> service.getAnswerImages(70L, doctor));

        assertEquals(ApiResponseEnum.UNAUTHORIZED, exception.getApiResponse());
        verify(gcsStorageService, never()).createSignedReadUrl(anyString());
    }

    @Test
    void answerImageOptionValueCannotExceedOneHundredCharacters() {
        ApiException exception = assertThrows(ApiException.class, () -> service.linkAnswerImage(
                new LinkAnswerImageRequest(70L, ATTACHMENT_ID, "x".repeat(101)),
                authentication));

        assertEquals(ApiResponseEnum.INVALID_PARAMETER_VALUE, exception.getApiResponse());
        verifyNoInteractions(answerContextRepository, answerImageRepository, tepDinhKemRepository);
    }

    @Test
    void answerImageLinkRejectsAnswerOwnedByAnotherPerson() {
        when(answerContextRepository.findAnswerContextForUpdate(70L))
                .thenReturn(Optional.of(new AnswerImageContext(999L, null, 17L)));

        ApiException exception = assertThrows(ApiException.class,
                () -> service.linkAnswerImage(new LinkAnswerImageRequest(70L, ATTACHMENT_ID, null), authentication));

        assertEquals(ApiResponseEnum.UNAUTHORIZED, exception.getApiResponse());
        verify(tepDinhKemRepository, never())
                .findByMaTepDinhKemAndTaiKhoan_MaTaiKhoan(ATTACHMENT_ID, ACCOUNT_ID);
    }

    @Test
    void attachmentOwnedByAnotherAccountReturnsAuthorizationCode() {
        when(tepDinhKemRepository.findByMaTepDinhKemAndTaiKhoan_MaTaiKhoan(ATTACHMENT_ID, ACCOUNT_ID))
                .thenReturn(Optional.empty());
        when(tepDinhKemRepository.existsById(ATTACHMENT_ID)).thenReturn(true);

        ApiException exception = assertThrows(ApiException.class,
                () -> service.deleteAttachment(ATTACHMENT_ID, authentication));

        assertEquals(ApiResponseEnum.UNAUTHORIZED, exception.getApiResponse());
        assertEquals(ApiResponseEnum.UNAUTHORIZED.getMessage(), exception.getMessage());
        verify(gcsStorageService, never()).deleteImage(anyString());
    }

    @Test
    void answerImageLinkRejectsDifferentMedicalRecordContext() {
        when(answerContextRepository.findAnswerContextForUpdate(70L))
                .thenReturn(Optional.of(new AnswerImageContext(PERSON_ID, 80L, 17L)));
        when(hoSoBenhAnRepository.findById(80L)).thenReturn(Optional.of(medicalRecord(80L, "pending")));
        when(tepDinhKemRepository.findByMaTepDinhKemAndTaiKhoan_MaTaiKhoan(ATTACHMENT_ID, ACCOUNT_ID))
                .thenReturn(Optional.of(attachment(81L, 17L)));

        ApiException exception = assertThrows(ApiException.class,
                () -> service.linkAnswerImage(new LinkAnswerImageRequest(70L, ATTACHMENT_ID, null), authentication));

        assertEquals(ApiResponseEnum.INVALID_PARAMETER_VALUE, exception.getApiResponse());
        verify(answerImageRepository, never()).saveAndFlush(any());
    }

    @Test
    void completedMedicalRecordCannotReceiveAnswerImageLink() {
        when(answerContextRepository.findAnswerContextForUpdate(70L))
                .thenReturn(Optional.of(new AnswerImageContext(PERSON_ID, 80L, 17L)));
        when(hoSoBenhAnRepository.findById(80L)).thenReturn(Optional.of(medicalRecord(80L, "completed")));
        when(tepDinhKemRepository.findByMaTepDinhKemAndTaiKhoan_MaTaiKhoan(ATTACHMENT_ID, ACCOUNT_ID))
                .thenReturn(Optional.of(attachment(80L, 17L)));

        ApiException exception = assertThrows(ApiException.class,
                () -> service.linkAnswerImage(new LinkAnswerImageRequest(70L, ATTACHMENT_ID, null), authentication));

        assertEquals(ApiResponseEnum.INVALID_PARAMETER_VALUE, exception.getApiResponse());
        verify(answerImageRepository, never()).saveAndFlush(any());
    }

    @Test
    void answerImageLinkRejectsDifferentQuestionOrRecordContext() {
        when(answerContextRepository.findAnswerContextForUpdate(70L))
                .thenReturn(Optional.of(new AnswerImageContext(PERSON_ID, null, 18L)));
        when(tepDinhKemRepository.findByMaTepDinhKemAndTaiKhoan_MaTaiKhoan(ATTACHMENT_ID, ACCOUNT_ID))
                .thenReturn(Optional.of(attachment(null, 17L)));

        ApiException exception = assertThrows(ApiException.class,
                () -> service.linkAnswerImage(new LinkAnswerImageRequest(70L, ATTACHMENT_ID, null), authentication));

        assertEquals(ApiResponseEnum.INVALID_PARAMETER_VALUE, exception.getApiResponse());
        verify(answerImageRepository, never()).saveAndFlush(any());
    }

    @Test
    void attachmentDeleteRespectsLesionPhotoReferenceBeforeGcsRemoval() {
        when(tepDinhKemRepository.findByMaTepDinhKemAndTaiKhoan_MaTaiKhoan(ATTACHMENT_ID, ACCOUNT_ID))
                .thenReturn(Optional.of(attachment(null, null)));
        when(jdbcTemplate.queryForObject(anyString(), eq(Long.class), eq(ATTACHMENT_ID))).thenReturn(1L);

        ApiException exception = assertThrows(ApiException.class,
                () -> service.deleteAttachment(ATTACHMENT_ID, authentication));

        assertEquals(409, exception.getStatus().value());
        verify(tepDinhKemRepository, never()).delete(any(TepDinhKem.class));
        verify(gcsStorageService, never()).deleteImage(anyString());
    }

    @Test
    void racedLesionPhotoForeignKeyFailureReturnsConflictAndKeepsObject() {
        when(tepDinhKemRepository.findByMaTepDinhKemAndTaiKhoan_MaTaiKhoan(ATTACHMENT_ID, ACCOUNT_ID))
                .thenReturn(Optional.of(attachment(null, null)));
        when(jdbcTemplate.queryForObject(anyString(), eq(Long.class), eq(ATTACHMENT_ID))).thenReturn(0L);
        ConstraintViolationException foreignKeyFailure = new ConstraintViolationException(
                "delete violates lesion photo FK",
                new SQLException("foreign key violation", "23503"),
                "fk_anhtonthuong_tepdinhkem");
        doThrow(new DataIntegrityViolationException("delete failed", foreignKeyFailure))
                .when(entityManager).flush();

        ApiException exception = assertThrows(ApiException.class,
                () -> service.deleteAttachment(ATTACHMENT_ID, authentication));

        assertEquals(409, exception.getStatus().value());
        verify(gcsStorageService, never()).deleteImage(anyString());
    }

    @Test
    void deletingMissingAttachmentUsesMergedNotFoundCode() {
        when(tepDinhKemRepository.findByMaTepDinhKemAndTaiKhoan_MaTaiKhoan(ATTACHMENT_ID, ACCOUNT_ID))
                .thenReturn(Optional.empty());

        ApiException exception = assertThrows(ApiException.class,
                () -> service.deleteAttachment(ATTACHMENT_ID, authentication));

        assertEquals(ApiResponseEnum.NOT_FOUND, exception.getApiResponse());
        assertEquals("Post is not existed.", exception.getMessage());
        verifyNoInteractions(gcsStorageService);
    }

    @Test
    void attachmentDeleteRemovesDatabaseRowAndStoredObject() {
        when(tepDinhKemRepository.findByMaTepDinhKemAndTaiKhoan_MaTaiKhoan(ATTACHMENT_ID, ACCOUNT_ID))
                .thenReturn(Optional.of(attachment(null, null)));
        when(jdbcTemplate.queryForObject(anyString(), eq(Long.class), eq(ATTACHMENT_ID))).thenReturn(0L);

        service.deleteAttachment(ATTACHMENT_ID, authentication);

        verify(tepDinhKemRepository).delete(any(TepDinhKem.class));
        verify(entityManager).flush();
        verify(gcsStorageService).deleteImage(OBJECT_KEY);
    }

    @Test
    void attachmentDeleteRemovesGcsObjectOnlyAfterDatabaseCommit() {
        when(tepDinhKemRepository.findByMaTepDinhKemAndTaiKhoan_MaTaiKhoan(ATTACHMENT_ID, ACCOUNT_ID))
                .thenReturn(Optional.of(attachment(null, null)));
        when(jdbcTemplate.queryForObject(anyString(), eq(Long.class), eq(ATTACHMENT_ID))).thenReturn(0L);
        TransactionSynchronizationManager.initSynchronization();

        try {
            service.deleteAttachment(ATTACHMENT_ID, authentication);
            verify(tepDinhKemRepository).delete(any(TepDinhKem.class));
            verify(entityManager).flush();
            verify(gcsStorageService, never()).deleteImage(OBJECT_KEY);

            TransactionSynchronizationManager.getSynchronizations().getFirst().afterCommit();

            verify(gcsStorageService).deleteImage(OBJECT_KEY);
        } finally {
            TransactionSynchronizationManager.clearSynchronization();
        }
    }

    @Test
    void gcsDeleteFailureAfterCommitIsSurfacedForReconciliation() {
        when(tepDinhKemRepository.findByMaTepDinhKemAndTaiKhoan_MaTaiKhoan(ATTACHMENT_ID, ACCOUNT_ID))
                .thenReturn(Optional.of(attachment(null, null)));
        when(jdbcTemplate.queryForObject(anyString(), eq(Long.class), eq(ATTACHMENT_ID))).thenReturn(0L);
        doThrow(new IllegalStateException("GCS unavailable"))
                .when(gcsStorageService).deleteImage(OBJECT_KEY);
        TransactionSynchronizationManager.initSynchronization();

        try {
            service.deleteAttachment(ATTACHMENT_ID, authentication);
            IllegalStateException failure = assertThrows(IllegalStateException.class,
                    () -> TransactionSynchronizationManager.getSynchronizations().getFirst().afterCommit());
            assertTrue(failure.getMessage().contains("reconciliation"));
            verify(tepDinhKemRepository).delete(any(TepDinhKem.class));
        } finally {
            TransactionSynchronizationManager.clearSynchronization();
        }
    }

    @Test
    void unlinkRemovesOnlyAnswerMappingAndKeepsAttachmentObject() {
        AnswerImage mapping = new AnswerImage();
        mapping.setId(91L);
        mapping.setMaCauTraLoi(70L);
        mapping.setTepDinhKem(attachment(null, null));
        when(answerImageRepository.findById(91L)).thenReturn(Optional.of(mapping));
        when(answerContextRepository.findAnswerContext(70L))
                .thenReturn(Optional.of(new AnswerImageContext(PERSON_ID, null, 17L)));

        service.unlinkAnswerImage(91L, authentication);

        verify(answerImageRepository).delete(mapping);
        verify(gcsStorageService, never()).deleteImage(anyString());
        assertTrue(mapping.getTepDinhKem().getDuongDanLuuTru().equals(OBJECT_KEY));
    }

    private TepDinhKem attachment(Long recordId, Long questionId) {
        TepDinhKem attachment = new TepDinhKem();
        attachment.setMaTepDinhKem(ATTACHMENT_ID);
        attachment.setMaHoSo(recordId);
        attachment.setMaCauHoi(questionId);
        attachment.setTaiKhoan(account);
        attachment.setDuongDanLuuTru(OBJECT_KEY);
        attachment.setTenTepGoc("patient.png");
        attachment.setLoaiPhuongTien("image/png");
        attachment.setDungLuongByte(3L);
        return attachment;
    }

    private HoSoBenhAn medicalRecord(Long recordId, String status) {
        HoSoBenhAn medicalRecord = new HoSoBenhAn();
        medicalRecord.setMaHoSo(recordId);
        medicalRecord.setMaBenhNhan(PERSON_ID);
        medicalRecord.setTrangThai(status);
        return medicalRecord;
    }
}
