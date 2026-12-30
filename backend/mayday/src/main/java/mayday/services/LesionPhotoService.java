package mayday.services;

import jakarta.persistence.EntityManager;
import lombok.RequiredArgsConstructor;
import mayday.dto.requests.CreateLesionPhotoRequestDto;
import mayday.dto.requests.EditLesionPhotoMilestoneRequestDto;
import mayday.dto.responses.ApiResponse;
import mayday.dto.responses.ApiResponseEnum;
import mayday.dto.responses.CreateLesionPhotoResponseDto;
import mayday.dto.responses.LesionPhotoItemDto;
import mayday.entities.hosobenhan.HoSoBenhAn;
import mayday.entities.lesion.AnhChupTonThuong;
import mayday.entities.lesion.DotTonThuongDa;
import mayday.entities.lesion.TepDinhKem;
import mayday.entities.lesion.ViTriTonThuong;
import mayday.exceptions.api.ApiException;
import mayday.exceptions.api.NotFoundException;
import mayday.repositories.AnhChupTonThuongRepository;
import mayday.repositories.BenhNhanRepository;
import mayday.repositories.DotTonThuongDaRepository;
import mayday.repositories.HoSoBenhAnRepository;
import mayday.repositories.PhienKhamRepository;
import mayday.repositories.TepDinhKemRepository;
import mayday.repositories.ViTriTonThuongRepository;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.Locale;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class LesionPhotoService {

    private final AnhChupTonThuongRepository anhChupTonThuongRepository;
    private final DotTonThuongDaRepository dotTonThuongDaRepository;
    private final ViTriTonThuongRepository viTriTonThuongRepository;
    private final TepDinhKemRepository tepDinhKemRepository;
    private final HoSoBenhAnRepository hoSoBenhAnRepository;
    private final BenhNhanRepository benhNhanRepository;
    private final PhienKhamRepository phienKhamRepository;
    private final EntityManager entityManager;

    @Transactional
    @PreAuthorize("hasRole('patient')")
    public ApiResponse<CreateLesionPhotoResponseDto> createLesionPhoto(
            CreateLesionPhotoRequestDto request,
            Authentication authentication
    ) {
        Long patientId = resolveAuthenticatedPatientId(authentication);
        if (!benhNhanRepository.existsById(patientId)) {
            throw new NotFoundException("patient", patientId);
        }

        Long episodeId = parsePositiveId(request.getEpisodeId(), "episode_id");
        DotTonThuongDa episode = dotTonThuongDaRepository.findById(episodeId)
                .orElseThrow(() -> new NotFoundException("lesion episode", episodeId));
        if (episode.getBenhNhan() == null
                || !patientId.equals(episode.getBenhNhan().getMaBenhNhan())) {
            throw new ApiException(HttpStatus.FORBIDDEN,
                    ApiResponseEnum.UNAUTHORIZED, "Cannot add a photo to another patient's lesion episode");
        }

        if (episode.getBenhAnMayDayMan() == null) {
            throw new ApiException(HttpStatus.BAD_REQUEST,
                    ApiResponseEnum.INVALID_PARAMETER_VALUE,
                    "Lesion episode must belong to a chronic medical record");
        }
        Long medicalRecordId = episode.getBenhAnMayDayMan().getMaHoSo();
        HoSoBenhAn medicalRecord = hoSoBenhAnRepository.findById(medicalRecordId)
                .orElseThrow(() -> new NotFoundException("medical record", medicalRecordId));
        if ("completed".equalsIgnoreCase(medicalRecord.getTrangThai())
                || "cancelled".equalsIgnoreCase(medicalRecord.getTrangThai())) {
            return ApiResponseEnum.ACTION_DONE.withData(null);
        }

        Long attachmentId = parsePositiveId(request.getAttachmentId(), "attachment_id");
        TepDinhKem attachment = tepDinhKemRepository.findById(attachmentId)
                .orElseThrow(() -> new NotFoundException("attachment", attachmentId));
        if (attachment.getHoSoBenhAn() == null
                || !medicalRecordId.equals(attachment.getHoSoBenhAn().getMaHoSo())) {
            throw new ApiException(HttpStatus.FORBIDDEN,
                    ApiResponseEnum.UNAUTHORIZED, "Attachment does not belong to this medical record");
        }

        ViTriTonThuong location = null;
        Long locationId = null;
        if (request.getLocationId() != null && !request.getLocationId().isBlank()) {
            Long parsedLocationId = parsePositiveId(request.getLocationId(), "location_id");
            locationId = parsedLocationId;
            location = viTriTonThuongRepository.findById(parsedLocationId)
                    .orElseThrow(() -> new NotFoundException("lesion location", parsedLocationId));
            if (location.getDotTonThuongDa() == null
                    || !episodeId.equals(location.getDotTonThuongDa().getMaDotTonThuongDa())) {
                throw new ApiException(HttpStatus.BAD_REQUEST,
                        ApiResponseEnum.INVALID_PARAMETER_VALUE,
                        "location_id must belong to episode_id");
            }
        }

        OffsetDateTime takenAt = request.getTakenAt() == null || request.getTakenAt().isBlank()
                ? OffsetDateTime.now()
                : parseDateTime(request.getTakenAt(), "taken_at");

        AnhChupTonThuong photo = AnhChupTonThuong.builder()
                .tepDinhKem(attachment)
                .dotTonThuongDa(episode)
                .viTriTonThuong(location)
                .thoiDiemChup(takenAt)
                .mocTienTrien(request.getMilestone().strip().toLowerCase(Locale.ROOT))
                .diemNguaNrs(parseScore(request.getItchScore(), "itch_score"))
                .diemDauNrs(parseScore(request.getPainScore(), "pain_score"))
                .diemBongRatNrs(parseScore(request.getBurnScore(), "burn_score"))
                .soLuongNotSan(parseHivesCount(request.getHivesCount()))
                .chiSoAuasCucBo(parseLocalAuas(request.getLocalAuas()))
                .urlAnh(normalizeOptionalText(request.getAnnotatedUrl()))
                .build();

        AnhChupTonThuong saved = anhChupTonThuongRepository.saveAndFlush(photo);
        entityManager.refresh(saved);

        CreateLesionPhotoResponseDto responseData = CreateLesionPhotoResponseDto.builder()
                .photoId(String.valueOf(saved.getMaAnh()))
                .episodeId(String.valueOf(episodeId))
                .locationId(locationId == null ? null : String.valueOf(locationId))
                .attachmentId(String.valueOf(attachmentId))
                .takenAt(format(saved.getThoiDiemChup()))
                .milestone(saved.getMocTienTrien())
                .itchScore(format(saved.getDiemNguaNrs()))
                .painScore(format(saved.getDiemDauNrs()))
                .burnScore(format(saved.getDiemBongRatNrs()))
                .hivesCount(format(saved.getSoLuongNotSan()))
                .localAuas(format(saved.getChiSoAuasCucBo()))
                .annotatedUrl(saved.getUrlAnh())
                .createdAt(format(saved.getThoiDiemTao()))
                .updatedAt(format(saved.getThoiDiemCapNhat()))
                .build();

        return ApiResponseEnum.OK.withData(responseData);
    }

    @Transactional(readOnly = true)
    @PreAuthorize("hasAnyRole('patient','doctor')")
    public ApiResponse<List<LesionPhotoItemDto>> getLesionPhotosByLocation(
            String locationIdValue,
            Authentication authentication
    ) {
        boolean patient = hasRole(authentication, "patient");
        boolean doctor = hasRole(authentication, "doctor");
        if (!patient && !doctor) {
            throw new ApiException(HttpStatus.FORBIDDEN,
                    ApiResponseEnum.UNAUTHORIZED,
                    "Only the patient or assigned doctor may read lesion photos");
        }
        Long callerId = resolveAuthenticatedPersonId(authentication);
        if (patient && !benhNhanRepository.existsById(callerId)) {
            throw new NotFoundException("patient", callerId);
        }

        Long locationId = parsePositiveId(locationIdValue, "location_id");
        ViTriTonThuong location = viTriTonThuongRepository.findById(locationId)
                .orElseThrow(() -> new NotFoundException("lesion location", locationId));
        DotTonThuongDa episode = location.getDotTonThuongDa();
        if (patient) {
            if (episode == null || episode.getBenhNhan() == null
                    || !callerId.equals(episode.getBenhNhan().getMaBenhNhan())) {
                throw new ApiException(HttpStatus.FORBIDDEN,
                        ApiResponseEnum.UNAUTHORIZED, "Cannot access another patient's lesion photos");
            }
        } else {
            requireDoctorAssignedToEpisode(episode, callerId);
        }

        List<LesionPhotoItemDto> data = anhChupTonThuongRepository
                .findByViTriTonThuong_MaViTriTonThuongOrderByThoiDiemChupAscMaAnhAsc(locationId)
                .stream()
                .map(this::toLesionPhotoItem)
                .toList();
        return ApiResponseEnum.OK.withData(data);
    }

    @Transactional
    @PreAuthorize("hasRole('patient')")
    public ApiResponse<CreateLesionPhotoResponseDto> editLesionPhotoMilestone(
            String photoIdValue,
            EditLesionPhotoMilestoneRequestDto request,
            Authentication authentication
    ) {
        Long patientId = resolveAuthenticatedPatientId(authentication);
        Long photoId = parsePositiveId(photoIdValue, "id");
        AnhChupTonThuong photo = anhChupTonThuongRepository.findById(photoId)
                .orElseThrow(() -> new NotFoundException("lesion photo", photoId));

        DotTonThuongDa episode = photo.getDotTonThuongDa();
        if (episode == null || episode.getBenhNhan() == null
                || !patientId.equals(episode.getBenhNhan().getMaBenhNhan())) {
            throw new ApiException(HttpStatus.FORBIDDEN,
                    ApiResponseEnum.UNAUTHORIZED, "Cannot edit another patient's lesion photo");
        }
        if (episode.getBenhAnMayDayMan() == null) {
            throw new ApiException(HttpStatus.BAD_REQUEST,
                    ApiResponseEnum.INVALID_PARAMETER_VALUE,
                    "Lesion episode must belong to a chronic medical record");
        }

        Long medicalRecordId = episode.getBenhAnMayDayMan().getMaHoSo();
        HoSoBenhAn medicalRecord = hoSoBenhAnRepository.findById(medicalRecordId)
                .orElseThrow(() -> new NotFoundException("medical record", medicalRecordId));
        if ("completed".equalsIgnoreCase(medicalRecord.getTrangThai())
                || "cancelled".equalsIgnoreCase(medicalRecord.getTrangThai())) {
            return ApiResponseEnum.ACTION_DONE.withData(null);
        }

        boolean hasUpdate = request.getMilestone() != null
                || request.getItchScore() != null
                || request.getPainScore() != null
                || request.getBurnScore() != null
                || request.getHivesCount() != null
                || request.getLocalAuas() != null
                || request.getAnnotatedUrl() != null;
        if (!hasUpdate) {
            throw new ApiException(HttpStatus.BAD_REQUEST,
                    ApiResponseEnum.NOT_ENOUGH_PARAMETER, "At least one field is required");
        }

        if (request.getMilestone() != null) {
            photo.setMocTienTrien(request.getMilestone().strip().toLowerCase(Locale.ROOT));
        }
        if (request.getItchScore() != null) {
            photo.setDiemNguaNrs(parseScore(request.getItchScore(), "itch_score"));
        }
        if (request.getPainScore() != null) {
            photo.setDiemDauNrs(parseScore(request.getPainScore(), "pain_score"));
        }
        if (request.getBurnScore() != null) {
            photo.setDiemBongRatNrs(parseScore(request.getBurnScore(), "burn_score"));
        }
        if (request.getHivesCount() != null) {
            photo.setSoLuongNotSan(parseHivesCount(request.getHivesCount()));
        }
        if (request.getLocalAuas() != null) {
            photo.setChiSoAuasCucBo(parseLocalAuas(request.getLocalAuas()));
        }
        if (request.getAnnotatedUrl() != null) {
            photo.setUrlAnh(normalizeOptionalText(request.getAnnotatedUrl()));
        }

        AnhChupTonThuong saved = anhChupTonThuongRepository.saveAndFlush(photo);
        entityManager.refresh(saved);

        CreateLesionPhotoResponseDto responseData = CreateLesionPhotoResponseDto.builder()
                .photoId(String.valueOf(saved.getMaAnh()))
                .episodeId(String.valueOf(episode.getMaDotTonThuongDa()))
                .locationId(saved.getViTriTonThuong() == null
                        ? null : String.valueOf(saved.getViTriTonThuong().getMaViTriTonThuong()))
                .attachmentId(saved.getTepDinhKem() == null
                        ? null : String.valueOf(saved.getTepDinhKem().getMaTepDinhKem()))
                .takenAt(format(saved.getThoiDiemChup()))
                .milestone(saved.getMocTienTrien())
                .itchScore(format(saved.getDiemNguaNrs()))
                .painScore(format(saved.getDiemDauNrs()))
                .burnScore(format(saved.getDiemBongRatNrs()))
                .hivesCount(format(saved.getSoLuongNotSan()))
                .localAuas(format(saved.getChiSoAuasCucBo()))
                .annotatedUrl(saved.getUrlAnh())
                .createdAt(format(saved.getThoiDiemTao()))
                .updatedAt(format(saved.getThoiDiemCapNhat()))
                .build();
        return ApiResponseEnum.OK.withData(responseData);
    }

    @Transactional
    @PreAuthorize("hasRole('patient')")
    public ApiResponse<Map<String, Object>> deleteLesionPhoto(
            String photoIdValue,
            Authentication authentication
    ) {
        Long patientId = resolveAuthenticatedPatientId(authentication);
        Long photoId = parsePositiveId(photoIdValue, "id");
        AnhChupTonThuong photo = anhChupTonThuongRepository.findById(photoId)
                .orElseThrow(() -> new NotFoundException("lesion photo", photoId));

        DotTonThuongDa episode = photo.getDotTonThuongDa();
        if (episode == null || episode.getBenhNhan() == null
                || !patientId.equals(episode.getBenhNhan().getMaBenhNhan())) {
            throw new ApiException(HttpStatus.FORBIDDEN,
                    ApiResponseEnum.UNAUTHORIZED, "Cannot delete another patient's lesion photo");
        }
        if (episode.getBenhAnMayDayMan() == null) {
            throw new ApiException(HttpStatus.BAD_REQUEST,
                    ApiResponseEnum.INVALID_PARAMETER_VALUE,
                    "Lesion episode must belong to a chronic medical record");
        }

        Long medicalRecordId = episode.getBenhAnMayDayMan().getMaHoSo();
        HoSoBenhAn medicalRecord = hoSoBenhAnRepository.findById(medicalRecordId)
                .orElseThrow(() -> new NotFoundException("medical record", medicalRecordId));
        if ("completed".equalsIgnoreCase(medicalRecord.getTrangThai())
                || "cancelled".equalsIgnoreCase(medicalRecord.getTrangThai())) {
            return ApiResponseEnum.ACTION_DONE.withData(null);
        }

        anhChupTonThuongRepository.delete(photo);
        anhChupTonThuongRepository.flush();
        return ApiResponseEnum.OK.withData(Map.of());
    }

    private void requireDoctorAssignedToEpisode(DotTonThuongDa episode, Long doctorId) {
        if (episode == null || episode.getBenhAnMayDayMan() == null
                || !phienKhamRepository.existsByMaHoSoAndMaBacSi(
                        episode.getBenhAnMayDayMan().getMaHoSo(), doctorId)) {
            throw new ApiException(HttpStatus.FORBIDDEN,
                    ApiResponseEnum.UNAUTHORIZED, "Doctor is not assigned to this lesion episode");
        }
    }

    private boolean hasRole(Authentication authentication, String role) {
        return authentication != null && authentication.getAuthorities() != null
                && authentication.getAuthorities().stream()
                .anyMatch(authority -> ("ROLE_" + role).equals(authority.getAuthority()));
    }

    private Long resolveAuthenticatedPersonId(Authentication authentication) {
        if (authentication == null || authentication.getName() == null || authentication.getName().isBlank()) {
            throw new ApiException(HttpStatus.FORBIDDEN,
                    ApiResponseEnum.UNAUTHORIZED, "Cannot identify authenticated user");
        }
        try {
            return Long.parseLong(authentication.getName());
        } catch (NumberFormatException exception) {
            throw new ApiException(HttpStatus.FORBIDDEN,
                    ApiResponseEnum.UNAUTHORIZED, "Cannot identify authenticated user");
        }
    }

    private Long resolveAuthenticatedPatientId(Authentication authentication) {
        if (authentication == null || authentication.getName() == null || authentication.getName().isBlank()) {
            throw new ApiException(HttpStatus.FORBIDDEN,
                    ApiResponseEnum.UNAUTHORIZED, "Cannot identify authenticated patient");
        }
        try {
            return Long.parseLong(authentication.getName());
        } catch (NumberFormatException exception) {
            throw new ApiException(HttpStatus.FORBIDDEN,
                    ApiResponseEnum.UNAUTHORIZED, "Cannot identify authenticated patient");
        }
    }

    private Long parsePositiveId(String value, String fieldName) {
        if (value == null || value.isBlank()) {
            throw new ApiException(HttpStatus.BAD_REQUEST,
                    ApiResponseEnum.NOT_ENOUGH_PARAMETER, fieldName + " is required");
        }
        try {
            long id = Long.parseLong(value.strip());
            if (id <= 0) {
                throw new NumberFormatException("ID must be positive");
            }
            return id;
        } catch (NumberFormatException exception) {
            throw new ApiException(HttpStatus.BAD_REQUEST,
                    ApiResponseEnum.INVALID_PARAMETER_TYPE, fieldName + " must be a positive number");
        }
    }

    private Short parseScore(String value, String fieldName) {
        if (value == null || value.isBlank()) {
            return null;
        }
        try {
            short score = Short.parseShort(value.strip());
            if (score < 0 || score > 10) {
                throw new NumberFormatException("Score outside supported range");
            }
            return score;
        } catch (NumberFormatException exception) {
            throw new ApiException(HttpStatus.BAD_REQUEST,
                    ApiResponseEnum.INVALID_PARAMETER_VALUE, fieldName + " must be between 0 and 10");
        }
    }

    private Integer parseHivesCount(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        try {
            int count = Integer.parseInt(value.strip());
            if (count < 0) {
                throw new NumberFormatException("Count must be non-negative");
            }
            return count;
        } catch (NumberFormatException exception) {
            throw new ApiException(HttpStatus.BAD_REQUEST,
                    ApiResponseEnum.INVALID_PARAMETER_VALUE, "hives_count must be a non-negative integer");
        }
    }

    private BigDecimal parseLocalAuas(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        try {
            BigDecimal score = new BigDecimal(value.strip());
            if (score.scale() > 2 || score.precision() > 5 || score.signum() < 0) {
                throw new NumberFormatException("local_auas outside supported range");
            }
            return score;
        } catch (NumberFormatException exception) {
            throw new ApiException(HttpStatus.BAD_REQUEST,
                    ApiResponseEnum.INVALID_PARAMETER_VALUE, "local_auas must be a non-negative number with at most 2 decimals");
        }
    }

    private OffsetDateTime parseDateTime(String value, String fieldName) {
        try {
            return OffsetDateTime.parse(value.strip());
        } catch (DateTimeParseException ignored) {
            try {
                String isoLocalDateTime = value.strip().replaceFirst(" ", "T");
                return LocalDateTime.parse(isoLocalDateTime, DateTimeFormatter.ISO_LOCAL_DATE_TIME)
                        .atOffset(ZoneOffset.UTC);
            } catch (DateTimeParseException exception) {
                throw new ApiException(HttpStatus.BAD_REQUEST,
                        ApiResponseEnum.INVALID_PARAMETER_TYPE, fieldName + " has an invalid date-time format");
            }
        }
    }

    private String normalizeOptionalText(String value) {
        return value == null || value.isBlank() ? null : value.strip();
    }

    private String format(OffsetDateTime value) {
        return value == null ? null : value.toString();
    }

    private String format(Short value) {
        return value == null ? null : value.toString();
    }

    private String format(Integer value) {
        return value == null ? null : value.toString();
    }

    private String format(BigDecimal value) {
        return value == null ? null : value.stripTrailingZeros().toPlainString();
    }

    private LesionPhotoItemDto toLesionPhotoItem(AnhChupTonThuong photo) {
        TepDinhKem attachment = photo.getTepDinhKem();
        Long episodeId = photo.getDotTonThuongDa() == null
                ? null : photo.getDotTonThuongDa().getMaDotTonThuongDa();
        Long locationId = photo.getViTriTonThuong() == null
                ? null : photo.getViTriTonThuong().getMaViTriTonThuong();

        return LesionPhotoItemDto.builder()
                .photoId(String.valueOf(photo.getMaAnh()))
                .episodeId(episodeId == null ? null : String.valueOf(episodeId))
                .locationId(locationId == null ? null : String.valueOf(locationId))
                .attachmentId(attachment == null ? null : String.valueOf(attachment.getMaTepDinhKem()))
                .takenAt(format(photo.getThoiDiemChup()))
                .milestone(photo.getMocTienTrien())
                .itchScore(format(photo.getDiemNguaNrs()))
                .painScore(format(photo.getDiemDauNrs()))
                .burnScore(format(photo.getDiemBongRatNrs()))
                .hivesCount(format(photo.getSoLuongNotSan()))
                .localAuas(format(photo.getChiSoAuasCucBo()))
                .annotatedUrl(photo.getUrlAnh())
                .createdAt(format(photo.getThoiDiemTao()))
                .updatedAt(format(photo.getThoiDiemCapNhat()))
                .attachment(attachment == null ? null : LesionPhotoItemDto.AttachmentItemDto.builder()
                        .attachmentId(String.valueOf(attachment.getMaTepDinhKem()))
                        .fileUrl(attachment.getDuongDanUrl())
                        .build())
                .build();
    }
}
