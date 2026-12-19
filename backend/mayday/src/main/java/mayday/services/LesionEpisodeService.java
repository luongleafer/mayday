package mayday.services;

import jakarta.persistence.EntityManager;
import lombok.AllArgsConstructor;
import lombok.NoArgsConstructor;
import lombok.RequiredArgsConstructor;
import mayday.dto.requests.CreateLesionEpisodeRequestDto;
import mayday.dto.responses.ApiResponse;
import mayday.dto.responses.ApiResponseEnum;
import mayday.dto.responses.CreateLesionEpisodeResponseDto;
import mayday.entities.lesion.DotTonThuongDa;
import mayday.entities.hosobenhan.HoSoBenhAn;
import mayday.entities.nguoi.BenhNhan;
import mayday.exceptions.api.ApiException;
import mayday.exceptions.api.NotFoundException;
import mayday.repositories.BenhNhanRepository;
import mayday.repositories.DotTonThuongDaRepository;
import mayday.repositories.HoSoBenhAnRepository;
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

@Service
@RequiredArgsConstructor

public class LesionEpisodeService {

    private final DotTonThuongDaRepository dotTonThuongDaRepository;
    private final HoSoBenhAnRepository hoSoBenhAnRepository;
    private final BenhNhanRepository benhNhanRepository;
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

        return new ApiResponse<>("1001", "Tạo đợt tổn thương thành công", responseData);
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
}
