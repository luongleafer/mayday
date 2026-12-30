package mayday.services;

import jakarta.persistence.EntityManager;
import lombok.RequiredArgsConstructor;
import mayday.dto.requests.CreateLesionLocationRequestDto;
import mayday.dto.requests.EditLesionLocationRequestDto;
import mayday.dto.responses.ApiResponse;
import mayday.dto.responses.ApiResponseEnum;
import mayday.dto.responses.CreateLesionLocationResponseDto;
import mayday.dto.responses.LesionLocationItemDto;
import mayday.entities.hosobenhan.HoSoBenhAn;
import mayday.entities.lesion.DotTonThuongDa;
import mayday.entities.lesion.ViTriTonThuong;
import mayday.exceptions.api.ApiException;
import mayday.exceptions.api.NotFoundException;
import mayday.repositories.BenhNhanRepository;
import mayday.repositories.DotTonThuongDaRepository;
import mayday.repositories.HoSoBenhAnRepository;
import mayday.repositories.PhienKhamRepository;
import mayday.repositories.ViTriTonThuongRepository;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.Map;
import java.util.List;

@Service
@RequiredArgsConstructor
public class LesionLocationService {

    private final ViTriTonThuongRepository viTriTonThuongRepository;
    private final DotTonThuongDaRepository dotTonThuongDaRepository;
    private final HoSoBenhAnRepository hoSoBenhAnRepository;
    private final BenhNhanRepository benhNhanRepository;
    private final PhienKhamRepository phienKhamRepository;
    private final EntityManager entityManager;

    @Transactional
    @PreAuthorize("hasRole('patient')")
    public ApiResponse<CreateLesionLocationResponseDto> createLesionLocation(
            CreateLesionLocationRequestDto request,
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
                    ApiResponseEnum.UNAUTHORIZED, "Cannot add a location to another patient's lesion episode");
        }

        if (episode.getBenhAnMayDayMan() == null) {
            throw new ApiException(HttpStatus.BAD_REQUEST,
                    ApiResponseEnum.INVALID_PARAMETER_VALUE, "Lesion episode must belong to a chronic medical record");
        }
        Long medicalRecordId = episode.getBenhAnMayDayMan().getMaHoSo();
        HoSoBenhAn medicalRecord = hoSoBenhAnRepository.findById(medicalRecordId)
                .orElseThrow(() -> new NotFoundException("medical record", medicalRecordId));
        if ("completed".equalsIgnoreCase(medicalRecord.getTrangThai())
                || "cancelled".equalsIgnoreCase(medicalRecord.getTrangThai())) {
            return ApiResponseEnum.ACTION_DONE.withData(null);
        }

        String contextTag = normalizeContextTag(request.getContextTags());
        String contextOther = normalizeOptionalText(request.getContextOther());
        validateContext(contextTag, contextOther);

        ViTriTonThuong location = ViTriTonThuong.builder()
                .dotTonThuongDa(episode)
                .viTriCoThe(request.getBodyPart().strip())
                .thoiDiemXuatHien(parseOccurredAt(request.getOccurredAt()))
                .hoanCanhXuatHien(contextTag)
                .hoanCanhXuatHienKhac(contextOther)
                .tenThuocLienQuan(normalizeOptionalText(request.getMedicationName()))
                .thoiGianDungThuocTruocKhiXuatHien(normalizeOptionalText(request.getMedicationTakenAgo()))
                .donViThoiGian(normalizeOptionalText(request.getMedicationUnit()))
                .build();

        ViTriTonThuong saved = viTriTonThuongRepository.saveAndFlush(location);
        entityManager.refresh(saved);

        CreateLesionLocationResponseDto responseData = CreateLesionLocationResponseDto.builder()
                .lesionLocationId(String.valueOf(saved.getMaViTriTonThuong()))
                .episodeId(String.valueOf(episodeId))
                .bodyPart(saved.getViTriCoThe())
                .occurredAt(format(saved.getThoiDiemXuatHien()))
                .contextTags(request.getContextTags())
                .contextOther(saved.getHoanCanhXuatHienKhac())
                .medicationName(saved.getTenThuocLienQuan())
                .medicationTakenAgo(saved.getThoiGianDungThuocTruocKhiXuatHien())
                .medicationUnit(saved.getDonViThoiGian())
                .createdAt(format(saved.getThoiDiemTao()))
                .updatedAt(format(saved.getThoiDiemCapNhat()))
                .build();

        return ApiResponseEnum.OK.withData(responseData);
    }

    @Transactional(readOnly = true)
    @PreAuthorize("hasAnyRole('patient','doctor')")
    public ApiResponse<List<LesionLocationItemDto>> getLesionLocationsByEpisode(
            String episodeIdValue,
            Authentication authentication
    ) {
        boolean patient = hasRole(authentication, "patient");
        boolean doctor = hasRole(authentication, "doctor");
        if (!patient && !doctor) {
            throw new ApiException(HttpStatus.FORBIDDEN,
                    ApiResponseEnum.UNAUTHORIZED,
                    "Only the patient or assigned doctor may read lesion locations");
        }
        Long callerId = resolveAuthenticatedPersonId(authentication);
        if (patient && !benhNhanRepository.existsById(callerId)) {
            throw new NotFoundException("patient", callerId);
        }

        Long episodeId = parsePositiveId(episodeIdValue, "episode_id");
        DotTonThuongDa episode = dotTonThuongDaRepository.findById(episodeId)
                .orElseThrow(() -> new NotFoundException("lesion episode", episodeId));

        if (patient) {
            if (episode.getBenhNhan() == null
                    || !callerId.equals(episode.getBenhNhan().getMaBenhNhan())) {
                throw new ApiException(HttpStatus.FORBIDDEN,
                        ApiResponseEnum.UNAUTHORIZED, "Cannot access another patient's lesion episode");
            }
        } else {
            requireDoctorAssignedToEpisode(episode, callerId);
        }

        List<LesionLocationItemDto> data = viTriTonThuongRepository
                .findByDotTonThuongDa_MaDotTonThuongDaOrderByThoiDiemTaoAscMaViTriTonThuongAsc(episodeId)
                .stream()
                .map(this::toLesionLocationItem)
                .toList();
        return ApiResponseEnum.OK.withData(data);
    }

    @Transactional
    @PreAuthorize("hasRole('patient')")
    public ApiResponse<LesionLocationItemDto> editLesionLocation(
            String locationIdValue,
            EditLesionLocationRequestDto request,
            Authentication authentication
    ) {
        Long patientId = resolveAuthenticatedPatientId(authentication);
        Long locationId = parsePositiveId(locationIdValue, "id");
        ViTriTonThuong location = viTriTonThuongRepository.findById(locationId)
                .orElseThrow(() -> new NotFoundException("lesion location", locationId));

        DotTonThuongDa episode = location.getDotTonThuongDa();
        if (episode == null || episode.getBenhNhan() == null
                || !patientId.equals(episode.getBenhNhan().getMaBenhNhan())) {
            throw new ApiException(HttpStatus.FORBIDDEN,
                    ApiResponseEnum.UNAUTHORIZED, "Cannot edit another patient's lesion location");
        }

        if (episode.getBenhAnMayDayMan() == null) {
            throw new ApiException(HttpStatus.BAD_REQUEST,
                    ApiResponseEnum.INVALID_PARAMETER_VALUE, "Lesion episode must belong to a chronic medical record");
        }
        Long medicalRecordId = episode.getBenhAnMayDayMan().getMaHoSo();
        HoSoBenhAn medicalRecord = hoSoBenhAnRepository.findById(medicalRecordId)
                .orElseThrow(() -> new NotFoundException("medical record", medicalRecordId));
        if ("completed".equalsIgnoreCase(medicalRecord.getTrangThai())
                || "cancelled".equalsIgnoreCase(medicalRecord.getTrangThai())) {
            return ApiResponseEnum.ACTION_DONE.withData(null);
        }

        boolean hasUpdate = request.getBodyPart() != null
                || request.getOccurredAt() != null
                || request.getContextTags() != null
                || request.getContextOther() != null
                || request.getMedicationName() != null
                || request.getMedicationTakenAgo() != null
                || request.getMedicationUnit() != null;
        if (!hasUpdate) {
            throw new ApiException(HttpStatus.BAD_REQUEST,
                    ApiResponseEnum.NOT_ENOUGH_PARAMETER, "At least one field is required");
        }

        if (request.getBodyPart() != null) {
            if (request.getBodyPart().isBlank()) {
                throw new ApiException(HttpStatus.BAD_REQUEST,
                        ApiResponseEnum.NOT_ENOUGH_PARAMETER, "body_part cannot be blank");
            }
            location.setViTriCoThe(request.getBodyPart().strip());
        }
        if (request.getOccurredAt() != null) {
            location.setThoiDiemXuatHien(parseOccurredAt(request.getOccurredAt()));
        }
        if (request.getMedicationName() != null) {
            location.setTenThuocLienQuan(normalizeOptionalText(request.getMedicationName()));
        }
        if (request.getMedicationTakenAgo() != null) {
            location.setThoiGianDungThuocTruocKhiXuatHien(
                    normalizeOptionalText(request.getMedicationTakenAgo()));
        }
        if (request.getMedicationUnit() != null) {
            location.setDonViThoiGian(normalizeOptionalText(request.getMedicationUnit()));
        }

        String contextTag = request.getContextTags() == null
                ? location.getHoanCanhXuatHien()
                : normalizeContextTag(request.getContextTags());
        String contextOther = request.getContextOther() == null
                ? location.getHoanCanhXuatHienKhac()
                : normalizeOptionalText(request.getContextOther());
        if (request.getContextTags() != null && !"Khac".equalsIgnoreCase(contextTag)
                && request.getContextOther() == null) {
            contextOther = null;
        }
        validateContext(contextTag, contextOther);
        location.setHoanCanhXuatHien(contextTag);
        location.setHoanCanhXuatHienKhac(contextOther);

        ViTriTonThuong saved = viTriTonThuongRepository.saveAndFlush(location);
        entityManager.refresh(saved);
        return ApiResponseEnum.OK.withData(toLesionLocationItem(saved));
    }

    @Transactional
    @PreAuthorize("hasRole('patient')")
    public ApiResponse<Map<String, Object>> deleteLesionLocation(
            String locationIdValue,
            Authentication authentication
    ) {
        Long patientId = resolveAuthenticatedPatientId(authentication);
        Long locationId = parsePositiveId(locationIdValue, "id");
        ViTriTonThuong location = viTriTonThuongRepository.findById(locationId)
                .orElseThrow(() -> new NotFoundException("lesion location", locationId));

        DotTonThuongDa episode = location.getDotTonThuongDa();
        if (episode == null || episode.getBenhNhan() == null
                || !patientId.equals(episode.getBenhNhan().getMaBenhNhan())) {
            throw new ApiException(HttpStatus.FORBIDDEN,
                    ApiResponseEnum.UNAUTHORIZED, "Cannot delete another patient's lesion location");
        }

        if (episode.getBenhAnMayDayMan() == null) {
            throw new ApiException(HttpStatus.BAD_REQUEST,
                    ApiResponseEnum.INVALID_PARAMETER_VALUE, "Lesion episode must belong to a chronic medical record");
        }
        Long medicalRecordId = episode.getBenhAnMayDayMan().getMaHoSo();
        HoSoBenhAn medicalRecord = hoSoBenhAnRepository.findById(medicalRecordId)
                .orElseThrow(() -> new NotFoundException("medical record", medicalRecordId));
        if ("completed".equalsIgnoreCase(medicalRecord.getTrangThai())
                || "cancelled".equalsIgnoreCase(medicalRecord.getTrangThai())) {
            return ApiResponseEnum.ACTION_DONE.withData(null);
        }

        viTriTonThuongRepository.delete(location);
        viTriTonThuongRepository.flush();
        return ApiResponseEnum.OK.withData(Map.of());
    }

    private void requireDoctorAssignedToEpisode(DotTonThuongDa episode, Long doctorId) {
        if (episode.getBenhAnMayDayMan() == null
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

    private OffsetDateTime parseOccurredAt(String occurredAt) {
        if (occurredAt == null || occurredAt.isBlank()) {
            return null;
        }
        String value = occurredAt.strip();
        try {
            return OffsetDateTime.parse(value);
        } catch (DateTimeParseException ignored) {
            try {
                String isoLocalDateTime = value.replaceFirst(" ", "T");
                return LocalDateTime.parse(isoLocalDateTime, DateTimeFormatter.ISO_LOCAL_DATE_TIME)
                        .atOffset(ZoneOffset.UTC);
            } catch (DateTimeParseException exception) {
                throw new ApiException(HttpStatus.BAD_REQUEST,
                        ApiResponseEnum.INVALID_PARAMETER_TYPE, "occurred_at has an invalid date-time format");
            }
        }
    }

    private String normalizeContextTag(String contextTags) {
        if (contextTags == null || contextTags.isBlank()) {
            return null;
        }
        String normalized = contextTags.strip();
        if (normalized.matches("(?i)^\\[\\s*\"Khac\"\\s*\\]$")) {
            return "Khac";
        }
        if (normalized.length() > 255) {
            throw new ApiException(HttpStatus.BAD_REQUEST,
                    ApiResponseEnum.INVALID_PARAMETER_VALUE, "context_tags exceeds the database column limit");
        }
        return normalized;
    }

    private String normalizeOptionalText(String value) {
        return value == null || value.isBlank() ? null : value.strip();
    }

    private void validateContext(String contextTag, String contextOther) {
        boolean otherTag = "Khac".equalsIgnoreCase(contextTag);
        if (otherTag && contextOther == null) {
            throw new ApiException(HttpStatus.BAD_REQUEST,
                    ApiResponseEnum.INVALID_PARAMETER_VALUE, "context_other is required when context_tags is Khac");
        }
        if (!otherTag && contextOther != null) {
            throw new ApiException(HttpStatus.BAD_REQUEST,
                    ApiResponseEnum.INVALID_PARAMETER_VALUE, "context_other is only allowed when context_tags is Khac");
        }
    }

    private String format(OffsetDateTime value) {
        return value == null ? null : value.toString();
    }

    private LesionLocationItemDto toLesionLocationItem(ViTriTonThuong location) {
        return LesionLocationItemDto.builder()
                .lesionLocationId(String.valueOf(location.getMaViTriTonThuong()))
                .episodeId(String.valueOf(location.getDotTonThuongDa().getMaDotTonThuongDa()))
                .bodyPart(location.getViTriCoThe())
                .occurredAt(format(location.getThoiDiemXuatHien()))
                .contextTags(formatContextTag(location.getHoanCanhXuatHien()))
                .contextOther(location.getHoanCanhXuatHienKhac())
                .medicationName(location.getTenThuocLienQuan())
                .medicationTakenAgo(location.getThoiGianDungThuocTruocKhiXuatHien())
                .medicationUnit(location.getDonViThoiGian())
                .createdAt(format(location.getThoiDiemTao()))
                .updatedAt(format(location.getThoiDiemCapNhat()))
                .build();
    }

    private String formatContextTag(String contextTag) {
        return "Khac".equalsIgnoreCase(contextTag) ? "[\"Khac\"]" : contextTag;
    }
}
