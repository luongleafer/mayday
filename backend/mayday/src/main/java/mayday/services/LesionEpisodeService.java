package mayday.services;

import jakarta.persistence.EntityManager;
import lombok.RequiredArgsConstructor;
import mayday.dto.requests.CreateLesionEpisodeRequestDto;
import mayday.dto.requests.EditLesionEpisodeRequestDto;
import mayday.dto.responses.ApiResponse;
import mayday.dto.responses.ApiResponseEnum;
import mayday.dto.responses.CreateLesionEpisodeResponseDto;
import mayday.dto.responses.LesionEpisodeItemDto;
import mayday.entities.lesion.DotTonThuongDa;
import mayday.entities.hosobenhan.HoSoBenhAn;
import mayday.entities.nguoi.BenhNhan;
import mayday.exceptions.api.ApiException;
import mayday.exceptions.api.NotFoundException;
import mayday.repositories.BenhNhanRepository;
import mayday.repositories.DotTonThuongDaRepository;
import mayday.repositories.HoSoBenhAnRepository;
import mayday.repositories.PhienKhamRepository;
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
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor

public class LesionEpisodeService {

    private final DotTonThuongDaRepository dotTonThuongDaRepository;
    private final HoSoBenhAnRepository hoSoBenhAnRepository;
    private final BenhNhanRepository benhNhanRepository;
    private final PhienKhamRepository phienKhamRepository;
    private final EntityManager entityManager;

    @Transactional
    @PreAuthorize("hasRole('patient')")
    public ApiResponse<CreateLesionEpisodeResponseDto> createLesionEpisode(
            CreateLesionEpisodeRequestDto request,
            Authentication authentication
    ) {
        Long patientId = resolveAuthenticatedPatientId(authentication);
        BenhNhan patient = benhNhanRepository.findById(patientId)
                .orElseThrow(() -> new NotFoundException("patient", patientId));

        Long medicalRecordId = parseMedicalRecordId(request.getMedicalRecordId());
        HoSoBenhAn medicalRecord = hoSoBenhAnRepository.findById(medicalRecordId)
                .orElseThrow(() -> new NotFoundException("medical record", medicalRecordId));

        if (!patientId.equals(medicalRecord.getMaBenhNhan())) {
            throw new ApiException(HttpStatus.FORBIDDEN,
                    ApiResponseEnum.UNAUTHORIZED, "Cannot create a lesion episode for another patient's record");
        }

        if (medicalRecord.getBenhAnMayDayMan() == null) {
            throw new ApiException(HttpStatus.BAD_REQUEST,
                    ApiResponseEnum.INVALID_PARAMETER_VALUE, "Lesion episodes currently require a chronic medical record");
        }

        if ("completed".equalsIgnoreCase(medicalRecord.getTrangThai())
                || "cancelled".equalsIgnoreCase(medicalRecord.getTrangThai())) {
            throw new ApiException(HttpStatus.BAD_REQUEST,
                    ApiResponseEnum.ACTION_DONE, "Medical record is closed");
        }

        String contextTag = normalizeContextTag(request.getContextTags());
        String contextOther = normalizeOptionalText(request.getContextOther());
        validateContext(contextTag, contextOther);

        DotTonThuongDa episode = DotTonThuongDa.builder()
                .benhNhan(patient)
                .benhAnMayDayMan(medicalRecord.getBenhAnMayDayMan())
                .tenDotTonThuongDa(request.getName().strip())
                .thoiDiemXuatHien(parseOccurredAt(request.getOccurredAt()))
                .hoanCanhXuatHien(contextTag)
                .hoanCanhXuatHienKhac(contextOther)
                .tenThuocDungGanThoiDiemXuatHien(request.getMedicationName())
                .thoiGianDungThuocTruocKhiXuatHien(request.getMedicationTakenAgo())
                .donViThoiGian(request.getMedicationUnit())
                .chiTietDotTonThuong(request.getDescription())
                .build();

        DotTonThuongDa saved = dotTonThuongDaRepository.saveAndFlush(episode);
        entityManager.refresh(saved);

        CreateLesionEpisodeResponseDto responseData = CreateLesionEpisodeResponseDto.builder()
                .episodeId(String.valueOf(saved.getMaDotTonThuongDa()))
                .medicalRecordId(String.valueOf(medicalRecordId))
                .patientId(String.valueOf(patientId))
                .name(saved.getTenDotTonThuongDa())
                .occurredAt(format(saved.getThoiDiemXuatHien()))
                .contextTags(request.getContextTags())
                .contextOther(saved.getHoanCanhXuatHienKhac())
                .medicationName(saved.getTenThuocDungGanThoiDiemXuatHien())
                .medicationTakenAgo(saved.getThoiGianDungThuocTruocKhiXuatHien())
                .medicationUnit(saved.getDonViThoiGian())
                .description(saved.getChiTietDotTonThuong())
                .createdAt(format(saved.getThoiDiemTao()))
                .updatedAt(format(saved.getThoiDiemCapNhat()))
                .build();

        return ApiResponseEnum.OK.withData(responseData);
    }

    @Transactional(readOnly = true)
    @PreAuthorize("hasAnyRole('patient','doctor')")
    public ApiResponse<List<LesionEpisodeItemDto>> getMyLesionEpisodes(
            String medicalRecordId,
            Authentication authentication
    ) {
        if (hasRole(authentication, "doctor")) {
            return getAssignedPatientLesionEpisodes(medicalRecordId, authentication);
        }
        if (!hasRole(authentication, "patient")) {
            throw new ApiException(HttpStatus.FORBIDDEN,
                    ApiResponseEnum.UNAUTHORIZED,
                    "Only the patient or assigned doctor may read lesion episodes");
        }
        Long patientId = resolveAuthenticatedPatientId(authentication);
        if (!benhNhanRepository.existsById(patientId)) {
            throw new NotFoundException("patient", patientId);
        }

        List<DotTonThuongDa> episodes;
        if (medicalRecordId != null && !medicalRecordId.isBlank()) {
            Long recordId = parseMedicalRecordId(medicalRecordId);
            HoSoBenhAn medicalRecord = hoSoBenhAnRepository.findById(recordId)
                    .orElseThrow(() -> new NotFoundException("medical record", recordId));

            if (!patientId.equals(medicalRecord.getMaBenhNhan())) {
                throw new ApiException(HttpStatus.FORBIDDEN,
                        ApiResponseEnum.UNAUTHORIZED, "Cannot access another patient's record");
            }

            if (medicalRecord.getBenhAnMayDayMan() == null || isClosed(medicalRecord)) {
                return ApiResponseEnum.NO_DATA.withData(null);
            }

            episodes = dotTonThuongDaRepository
                    .findByBenhNhan_MaBenhNhanAndBenhAnMayDayMan_MaHoSoOrderByThoiDiemTaoDescMaDotTonThuongDaDesc(
                            patientId, recordId);
        } else {
            boolean hasActiveChronicRecord = hoSoBenhAnRepository.findByBenhNhan_MaBenhNhan(patientId).stream()
                    .anyMatch(record -> record.getBenhAnMayDayMan() != null && !isClosed(record));
            if (!hasActiveChronicRecord) {
                return ApiResponseEnum.NO_DATA.withData(null);
            }

            episodes = dotTonThuongDaRepository
                    .findByBenhNhan_MaBenhNhanOrderByThoiDiemTaoDescMaDotTonThuongDaDesc(patientId);
        }

        if (episodes.isEmpty()) {
            return ApiResponseEnum.NO_DATA.withData(null);
        }

        List<LesionEpisodeItemDto> data = episodes.stream()
                .map(this::toLesionEpisodeItem)
                .toList();
        return ApiResponse.ok(data);
    }

    @Transactional(readOnly = true)
    @PreAuthorize("hasAnyRole('patient','doctor')")
    public ApiResponse<LesionEpisodeItemDto> getLesionEpisode(
            String episodeId,
            Authentication authentication
    ) {
        boolean patient = hasRole(authentication, "patient");
        boolean doctor = hasRole(authentication, "doctor");
        if (!patient && !doctor) {
            throw new ApiException(HttpStatus.FORBIDDEN,
                    ApiResponseEnum.UNAUTHORIZED,
                    "Only the patient or assigned doctor may read lesion episodes");
        }
        Long callerId = resolveAuthenticatedPersonId(authentication);
        Long parsedEpisodeId = parseEpisodeId(episodeId);

        DotTonThuongDa episode = dotTonThuongDaRepository.findById(parsedEpisodeId)
                .orElseThrow(() -> new NotFoundException("lesion episode", parsedEpisodeId));

        if (patient) {
            if (episode.getBenhNhan() == null
                    || !callerId.equals(episode.getBenhNhan().getMaBenhNhan())) {
                throw new ApiException(HttpStatus.FORBIDDEN,
                        ApiResponseEnum.UNAUTHORIZED, "Cannot access another patient's lesion episode");
            }
        } else {
            requireDoctorAssignedToEpisode(episode, callerId);
        }

        return ApiResponseEnum.OK.withData(toLesionEpisodeItem(episode));
    }

    @Transactional
    @PreAuthorize("hasRole('patient')")
    public ApiResponse<LesionEpisodeItemDto> editLesionEpisode(
            String episodeId,
            EditLesionEpisodeRequestDto request,
            Authentication authentication
    ) {
        Long patientId = resolveAuthenticatedPatientId(authentication);
        Long parsedEpisodeId = parseEpisodeId(episodeId);

        DotTonThuongDa episode = dotTonThuongDaRepository.findById(parsedEpisodeId)
                .orElseThrow(() -> new NotFoundException("lesion episode", parsedEpisodeId));

        if (episode.getBenhNhan() == null
                || !patientId.equals(episode.getBenhNhan().getMaBenhNhan())) {
            throw new ApiException(HttpStatus.FORBIDDEN,
                    ApiResponseEnum.UNAUTHORIZED, "Cannot edit another patient's lesion episode");
        }

        if (episode.getBenhAnMayDayMan() == null) {
            throw new NotFoundException("chronic medical record", parsedEpisodeId);
        }
        HoSoBenhAn medicalRecord = hoSoBenhAnRepository.findById(
                        episode.getBenhAnMayDayMan().getMaHoSo())
                .orElseThrow(() -> new NotFoundException(
                        "medical record", episode.getBenhAnMayDayMan().getMaHoSo()));
        if (isClosed(medicalRecord)) {
            return ApiResponseEnum.ACTION_DONE.withData(null);
        }

        boolean hasUpdate = request.getName() != null
                || request.getOccurredAt() != null
                || request.getContextTags() != null
                || request.getContextOther() != null
                || request.getMedicationName() != null
                || request.getMedicationTakenAgo() != null
                || request.getMedicationUnit() != null
                || request.getDescription() != null;
        if (!hasUpdate) {
            throw new ApiException(HttpStatus.BAD_REQUEST,
                    ApiResponseEnum.NOT_ENOUGH_PARAMETER, "At least one field is required");
        }

        if (request.getName() != null) {
            if (request.getName().isBlank()) {
                throw new ApiException(HttpStatus.BAD_REQUEST,
                        ApiResponseEnum.NOT_ENOUGH_PARAMETER, "Episode name cannot be blank");
            }
            episode.setTenDotTonThuongDa(request.getName().strip());
        }
        if (request.getOccurredAt() != null) {
            episode.setThoiDiemXuatHien(parseOccurredAt(request.getOccurredAt()));
        }
        if (request.getMedicationName() != null) {
            episode.setTenThuocDungGanThoiDiemXuatHien(normalizeOptionalText(request.getMedicationName()));
        }
        if (request.getMedicationTakenAgo() != null) {
            episode.setThoiGianDungThuocTruocKhiXuatHien(normalizeOptionalText(request.getMedicationTakenAgo()));
        }
        if (request.getMedicationUnit() != null) {
            episode.setDonViThoiGian(normalizeOptionalText(request.getMedicationUnit()));
        }
        if (request.getDescription() != null) {
            episode.setChiTietDotTonThuong(normalizeOptionalText(request.getDescription()));
        }

        String contextTag = request.getContextTags() == null
                ? episode.getHoanCanhXuatHien()
                : normalizeContextTag(request.getContextTags());
        String contextOther = request.getContextOther() == null
                ? episode.getHoanCanhXuatHienKhac()
                : normalizeOptionalText(request.getContextOther());
        if (request.getContextTags() != null && !"Khac".equalsIgnoreCase(contextTag)
                && request.getContextOther() == null) {
            contextOther = null;
        }
        validateContext(contextTag, contextOther);
        episode.setHoanCanhXuatHien(contextTag);
        episode.setHoanCanhXuatHienKhac(contextOther);

        DotTonThuongDa saved = dotTonThuongDaRepository.saveAndFlush(episode);
        entityManager.refresh(saved);
        return ApiResponseEnum.OK.withData(toLesionEpisodeItem(saved));
    }

    @Transactional
    @PreAuthorize("hasRole('patient')")
    public ApiResponse<Map<String, Object>> deleteLesionEpisode(
            String episodeId,
            Authentication authentication
    ) {
        Long patientId = resolveAuthenticatedPatientId(authentication);
        Long parsedEpisodeId = parseEpisodeId(episodeId);

        DotTonThuongDa episode = dotTonThuongDaRepository.findById(parsedEpisodeId)
                .orElseThrow(() -> new NotFoundException("lesion episode", parsedEpisodeId));

        if (episode.getBenhNhan() == null
                || !patientId.equals(episode.getBenhNhan().getMaBenhNhan())) {
            throw new ApiException(HttpStatus.FORBIDDEN,
                    ApiResponseEnum.UNAUTHORIZED, "Cannot delete another patient's lesion episode");
        }

        dotTonThuongDaRepository.delete(episode);
        dotTonThuongDaRepository.flush();
        return ApiResponseEnum.OK.withData(Map.of());
    }

    private ApiResponse<List<LesionEpisodeItemDto>> getAssignedPatientLesionEpisodes(
            String medicalRecordId,
            Authentication authentication
    ) {
        Long doctorId = resolveAuthenticatedPersonId(authentication);
        Long recordId = parseMedicalRecordId(medicalRecordId);
        HoSoBenhAn medicalRecord = hoSoBenhAnRepository.findById(recordId)
                .orElseThrow(() -> new NotFoundException("medical record", recordId));
        if (!phienKhamRepository.existsByMaHoSoAndMaBacSi(recordId, doctorId)) {
            throw new ApiException(HttpStatus.FORBIDDEN,
                    ApiResponseEnum.UNAUTHORIZED, "Doctor is not assigned to this medical record");
        }
        if (medicalRecord.getBenhAnMayDayMan() == null) {
            return ApiResponseEnum.NO_DATA.withData(null);
        }

        List<DotTonThuongDa> episodes = dotTonThuongDaRepository
                .findByBenhAnMayDayMan_MaHoSoOrderByThoiDiemTaoDescMaDotTonThuongDaDesc(recordId);
        if (episodes.isEmpty()) {
            return ApiResponseEnum.NO_DATA.withData(null);
        }

        List<LesionEpisodeItemDto> data = episodes.stream()
                .map(this::toLesionEpisodeItem)
                .toList();
        return ApiResponse.ok(data);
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

    private Long parseMedicalRecordId(String medicalRecordId) {
        if (medicalRecordId == null || medicalRecordId.isBlank()) {
            throw new ApiException(HttpStatus.BAD_REQUEST,
                    ApiResponseEnum.NOT_ENOUGH_PARAMETER, "Medical record id is required");
        }
        try {
            long id = Long.parseLong(medicalRecordId.strip());
            if (id <= 0) {
                throw new NumberFormatException("ID must be positive");
            }
            return id;
        } catch (NumberFormatException exception) {
            throw new ApiException(HttpStatus.BAD_REQUEST,
                    ApiResponseEnum.INVALID_PARAMETER_TYPE, "Medical record id must be a positive number");
        }
    }

    private Long parseEpisodeId(String episodeId) {
        if (episodeId == null || episodeId.isBlank()) {
            throw new ApiException(HttpStatus.BAD_REQUEST,
                    ApiResponseEnum.NOT_ENOUGH_PARAMETER, "Episode id is required");
        }
        try {
            long id = Long.parseLong(episodeId.strip());
            if (id <= 0) {
                throw new NumberFormatException("ID must be positive");
            }
            return id;
        } catch (NumberFormatException exception) {
            throw new ApiException(HttpStatus.BAD_REQUEST,
                    ApiResponseEnum.INVALID_PARAMETER_TYPE, "Episode id must be a positive number");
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

    private boolean isClosed(HoSoBenhAn medicalRecord) {
        return "completed".equalsIgnoreCase(medicalRecord.getTrangThai())
                || "cancelled".equalsIgnoreCase(medicalRecord.getTrangThai());
    }

    private LesionEpisodeItemDto toLesionEpisodeItem(DotTonThuongDa episode) {
        return LesionEpisodeItemDto.builder()
                .episodeId(String.valueOf(episode.getMaDotTonThuongDa()))
                .medicalRecordId(episode.getBenhAnMayDayMan() == null
                        ? null : String.valueOf(episode.getBenhAnMayDayMan().getMaHoSo()))
                .patientId(String.valueOf(episode.getBenhNhan().getMaBenhNhan()))
                .name(episode.getTenDotTonThuongDa())
                .occurredAt(format(episode.getThoiDiemXuatHien()))
                .contextTags(formatContextTag(episode.getHoanCanhXuatHien()))
                .contextOther(episode.getHoanCanhXuatHienKhac())
                .medicationName(episode.getTenThuocDungGanThoiDiemXuatHien())
                .medicationTakenAgo(episode.getThoiGianDungThuocTruocKhiXuatHien())
                .medicationUnit(episode.getDonViThoiGian())
                .description(episode.getChiTietDotTonThuong())
                .createdAt(format(episode.getThoiDiemTao()))
                .updatedAt(format(episode.getThoiDiemCapNhat()))
                .build();
    }

    private String formatContextTag(String contextTag) {
        return "Khac".equalsIgnoreCase(contextTag) ? "[\"Khac\"]" : contextTag;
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
}
