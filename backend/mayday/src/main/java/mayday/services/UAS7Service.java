package mayday.services;

import lombok.RequiredArgsConstructor;
import mayday.dto.requests.UAS7CreateRequestDto;
import mayday.dto.requests.UAS7CycleCreateRequestDto;
import mayday.dto.responses.ApiResponse;
import mayday.dto.UAS7CycleItemDto;
import mayday.dto.UAS7EligibilityData;
import mayday.dto.UAS7ScoreItemDto;
import mayday.entities.ChuKyTheoDoiUAS7;
import mayday.entities.NhatKyUASHangNgay;
import mayday.exceptions.api.ApiException;
import mayday.exceptions.api.InvalidParameterValueException;
import mayday.exceptions.api.NotFoundException;
import mayday.dto.responses.ApiResponseEnum;
import mayday.repositories.BenhNhanRepository;
import mayday.repositories.ChuKyTheoDoiUAS7Repository;
import mayday.repositories.HoSoBenhAnRepository;
import mayday.repositories.NhatKyUASHangNgayRepository;
import mayday.utils.PersistenceUtils;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeParseException;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Optional;

@Service
@RequiredArgsConstructor
public class UAS7Service {
    private static final ZoneId SCORE_DATE_ZONE = ZoneId.of("Asia/Ho_Chi_Minh");

    private final HoSoBenhAnRepository hoSoBenhAnRepository;
    private final NhatKyUASHangNgayRepository nhatKyUASHangNgayRepository;
    private final ChuKyTheoDoiUAS7Repository chuKyTheoDoiUAS7Repository;
    private final BenhNhanRepository benhNhanRepository;

    // UAS701: Kiểm tra điều kiện chấm điểm
    @Transactional(readOnly = true)
    public ApiResponse<UAS7EligibilityData> checkUas7Eligibility(Long maBenhNhan) {
        Optional<Long> recordId = hoSoBenhAnRepository.findLatestEligibleUas7Record(maBenhNhan);
        return ApiResponse.ok(UAS7EligibilityData.builder()
                .eligible(Boolean.toString(recordId.isPresent()))
                .medicalRecordId(recordId.map(String::valueOf).orElse(null))
                .build());
    }

    // UAS702: Khởi tạo điểm UAS7 hằng ngày
    @Transactional
    public ApiResponse<List<UAS7ScoreItemDto>> uas7DailyCreate(Long maBenhNhan, UAS7CreateRequestDto request) {
        LocalDate scoreDate;
        try {
            scoreDate = LocalDate.parse(request.getScoreDate());
        } catch (DateTimeParseException e) {
            throw new ApiException(HttpStatus.BAD_REQUEST, ApiResponseEnum.INVALID_PARAMETER_TYPE,
                    "score_date must be a valid date in YYYY-MM-DD format");
        }
        if (scoreDate.isAfter(LocalDate.now(SCORE_DATE_ZONE))) {
            throw new InvalidParameterValueException("Không thể chấm điểm cho ngày trong tương lai.");
        }

        short iss7 = parseDailyScore("iss7", request.getIss7());
        short hss7 = parseDailyScore("hss7", request.getHss7());
        long maHoSoMan;
        try {
            maHoSoMan = Long.parseLong(request.getMedicalRecordId());
        } catch (NumberFormatException e) {
            throw new ApiException(HttpStatus.BAD_REQUEST, ApiResponseEnum.INVALID_PARAMETER_TYPE,
                    "medical_record_id must be a positive integer");
        }
        if (maHoSoMan <= 0) {
            throw new InvalidParameterValueException("medical_record_id must be a positive integer");
        }
        hoSoBenhAnRepository.lockEligibleUas7Record(maBenhNhan, maHoSoMan)
                .orElseThrow(() -> new InvalidParameterValueException(
                        "UAS7 requires an in-progress chronic medical record belonging to the patient"));

        if (nhatKyUASHangNgayRepository.existsByMaBenhNhanAndNgayChamDiem(maBenhNhan, scoreDate)) {
            throw duplicateDailyScore();
        }

        Optional<ChuKyTheoDoiUAS7> matchingCycle = chuKyTheoDoiUAS7Repository
                .findFirstByMaBenhNhanAndNgayBatDauLessThanEqualAndNgayKetThucGreaterThanEqualOrderByNgayBatDauDesc(
                        maBenhNhan, scoreDate, scoreDate);

        Long maChuKy = matchingCycle.map(ChuKyTheoDoiUAS7::getMaChuKy).orElse(null);
        Short ngayThuMay = matchingCycle
                .map(cycle -> (short) (ChronoUnit.DAYS.between(cycle.getNgayBatDau(), scoreDate) + 1))
                .orElse(null);

        NhatKyUASHangNgay entity = NhatKyUASHangNgay.builder()
                .maBenhNhan(maBenhNhan)
                .maChuKy(maChuKy)
                .ngayThuMayTrongChuKy(ngayThuMay)
                .maHoSoMan(maHoSoMan)
                .ngayChamDiem(scoreDate)
                .diemNguaIss(iss7)
                .diemSanPhuHss(hss7)
                .trangThaiNgay("HOP_LE")
                .build();

        NhatKyUASHangNgay saved;
        try {
            saved = nhatKyUASHangNgayRepository.saveAndFlush(entity);
        } catch (DataIntegrityViolationException e) {
            if (PersistenceUtils.isUniqueConstraintViolation(e)) {
                throw duplicateDailyScore();
            }
            throw e;
        }

        int dailyScore = iss7 + hss7;
        String nowStr = OffsetDateTime.now().toString();
        String updatedAtStr = saved.getThoiDiemCapNhat() != null
                ? saved.getThoiDiemCapNhat().toString()
                : nowStr;

        UAS7ScoreItemDto item = UAS7ScoreItemDto.builder()
                .patientId(String.valueOf(maBenhNhan))
                .medicalRecordId(String.valueOf(maHoSoMan))
                .scoreDate(scoreDate.toString())
                .iss7(String.valueOf(iss7))
                .hss7(String.valueOf(hss7))
                .dailyScore(String.valueOf(dailyScore))
                .note(request.getNote())
                .createdAt(nowStr)
                .updatedAt(updatedAtStr)
                .build();

        return ApiResponse.created(List.of(item));
    }

    private short parseDailyScore(String field, String value) {
        int score;
        try {
            score = Integer.parseInt(value);
        } catch (NumberFormatException e) {
            throw new ApiException(HttpStatus.BAD_REQUEST, ApiResponseEnum.INVALID_PARAMETER_TYPE,
                    field + " must be an integer");
        }
        if (score < 0 || score > 3) {
            throw new InvalidParameterValueException(field + " must be between 0 and 3");
        }
        return (short) score;
    }

    private ApiException duplicateDailyScore() {
        return new ApiException(HttpStatus.CONFLICT, ApiResponseEnum.ACTION_DONE,
                "A UAS7 score has already been recorded for this date");
    }

    // UAS704: Truy xuất toàn bộ lịch sử điểm
    @Transactional(readOnly = true)
    public ApiResponse<List<UAS7ScoreItemDto>> getUas7HistoryByPatient(String maBenhNhanStr, Authentication viewer) {
        long maBenhNhan;
        try {
            maBenhNhan = Long.parseLong(maBenhNhanStr);
        } catch (NumberFormatException e) {
            throw new ApiException(HttpStatus.BAD_REQUEST, ApiResponseEnum.INVALID_PARAMETER_TYPE,
                    "patient_id must be an integer");
        }
        if (maBenhNhan <= 0) {
            throw new InvalidParameterValueException("patient_id must be a positive integer");
        }

        boolean canReadHistory = viewer.getAuthorities().stream().anyMatch(authority -> {
            String role = authority.getAuthority();
            return "ROLE_ADMIN".equalsIgnoreCase(role) || "ROLE_DOCTOR".equalsIgnoreCase(role)
                    || ("ROLE_PATIENT".equalsIgnoreCase(role) && Long.toString(maBenhNhan).equals(viewer.getName()));
        });
        if (!canReadHistory) {
            throw new AccessDeniedException("Cannot access this patient's UAS7 history");
        }
        if (!benhNhanRepository.existsById(maBenhNhan)) {
            throw new NotFoundException("Patient", maBenhNhan);
        }

        List<NhatKyUASHangNgay> records = nhatKyUASHangNgayRepository
                .findByMaBenhNhanOrderByNgayChamDiemDesc(maBenhNhan);

        List<UAS7ScoreItemDto> data = records.stream()
                .map(r -> UAS7ScoreItemDto.builder()
                        .patientId(String.valueOf(r.getMaBenhNhan()))
                        .medicalRecordId(r.getMaHoSoMan() != null ? String.valueOf(r.getMaHoSoMan()) : null)
                        .scoreDate(r.getNgayChamDiem().toString())
                        .iss7(String.valueOf(r.getDiemNguaIss()))
                        .hss7(String.valueOf(r.getDiemSanPhuHss()))
                        .dailyScore(String.valueOf(r.getDiemUasNgay() != null
                                                           ? r.getDiemUasNgay()
                                                           : r.getDiemNguaIss() + r.getDiemSanPhuHss()))
                        .note(null)
                        .build())
                .toList();

        return ApiResponse.ok(data);
    }

    // UAS705: Danh sách đợt chấm điểm UAS7 của bệnh nhân
    @Transactional(readOnly = true)
    public ApiResponse<List<UAS7CycleItemDto>> getMyUas7Cycles(Long maBenhNhan) {
        if (!benhNhanRepository.existsById(maBenhNhan)) {
            return ApiResponseEnum.NOT_FOUND.withData(null);
        }

        List<ChuKyTheoDoiUAS7> cycles = chuKyTheoDoiUAS7Repository
                .findByMaBenhNhanOrderByNgayBatDauDesc(maBenhNhan);
        List<NhatKyUASHangNgay> records = nhatKyUASHangNgayRepository
                .findByMaBenhNhanOrderByNgayChamDiemDesc(maBenhNhan);

        List<UAS7CycleItemDto> data = cycles.stream()
                .map(cycle -> {
                    List<NhatKyUASHangNgay> cycleRecords = records.stream()
                            .filter(r -> cycle.getMaChuKy().equals(r.getMaChuKy())
                                    || (r.getMaChuKy() == null
                                    && !r.getNgayChamDiem().isBefore(cycle.getNgayBatDau())
                                    && !r.getNgayChamDiem().isAfter(cycle.getNgayKetThuc())))
                            .toList();
                    int validDays = (int) cycleRecords.stream()
                            .filter(r -> "HOP_LE".equalsIgnoreCase(r.getTrangThaiNgay()))
                            .count();
                    int totalScore = cycleRecords.stream()
                            .mapToInt(r -> r.getDiemUasNgay() != null
                                    ? r.getDiemUasNgay()
                                    : r.getDiemNguaIss() + r.getDiemSanPhuHss())
                            .sum();
                    return toCycleItemDto(cycle, validDays, totalScore);
                })
                .toList();

        return ApiResponse.ok(data);
    }

    // UAS706: Tạo đợt chấm điểm UAS7 mới (chu kỳ 7 ngày) cho bệnh nhân
    @Transactional
    public ApiResponse<UAS7CycleItemDto> createUas7Cycle(Long maBenhNhan, UAS7CycleCreateRequestDto request) {
        if (!benhNhanRepository.existsById(maBenhNhan)) {
            return ApiResponseEnum.NOT_FOUND.withData(null);
        }

        if (hoSoBenhAnRepository.findLatestEligibleUas7Record(maBenhNhan).isEmpty()) {
            return ApiResponseEnum.NOT_FOUND.withData(null);
        }

        LocalDate startDate;
        try {
            if (request == null || request.getStartDate() == null || request.getStartDate().isBlank()) {
                return ApiResponseEnum.INVALID_PARAMETER_TYPE.withData(null);
            }
            startDate = LocalDate.parse(request.getStartDate().strip());
        } catch (Exception e) {
            return ApiResponseEnum.INVALID_PARAMETER_TYPE.withData(null);
        }

        LocalDate endDate = startDate.plusDays(6);

        if (chuKyTheoDoiUAS7Repository.existsByMaBenhNhanAndNgayBatDauLessThanEqualAndNgayKetThucGreaterThanEqual(
                maBenhNhan, endDate, startDate)) {
            return ApiResponseEnum.ACTION_DONE.withData(null);
        }

        ChuKyTheoDoiUAS7 cycle = ChuKyTheoDoiUAS7.builder()
                .maBenhNhan(maBenhNhan)
                .ngayBatDau(startDate)
                .ngayKetThuc(endDate)
                .trangThaiChuKy("DANG_THEO_DOI")
                .build();

        ChuKyTheoDoiUAS7 saved = chuKyTheoDoiUAS7Repository.save(cycle);
        return ApiResponse.created(toCycleItemDto(saved, 0, 0));
    }

    // UAS707: Chi tiết điểm từng ngày trong một đợt chấm điểm của bệnh nhân
    @Transactional(readOnly = true)
    public ApiResponse<List<UAS7ScoreItemDto>> getMyUas7CycleScores(Long maBenhNhan, String cycleIdStr) {
        Long maChuKy;
        try {
            maChuKy = Long.parseLong(cycleIdStr);
        } catch (NumberFormatException e) {
            return ApiResponseEnum.NOT_FOUND.withData(null);
        }

        Optional<ChuKyTheoDoiUAS7> cycleOpt = chuKyTheoDoiUAS7Repository
                .findByMaChuKyAndMaBenhNhan(maChuKy, maBenhNhan);
        if (cycleOpt.isEmpty()) {
            return ApiResponseEnum.NOT_FOUND.withData(null);
        }

        ChuKyTheoDoiUAS7 cycle = cycleOpt.get();
        List<NhatKyUASHangNgay> records = nhatKyUASHangNgayRepository
                .findByMaBenhNhanOrderByNgayChamDiemDesc(maBenhNhan);

        List<UAS7ScoreItemDto> data = records.stream()
                .filter(r -> maChuKy.equals(r.getMaChuKy())
                        || (r.getMaChuKy() == null
                        && !r.getNgayChamDiem().isBefore(cycle.getNgayBatDau())
                        && !r.getNgayChamDiem().isAfter(cycle.getNgayKetThuc())))
                .map(r -> UAS7ScoreItemDto.builder()
                        .patientId(String.valueOf(r.getMaBenhNhan()))
                        .medicalRecordId(r.getMaHoSoMan() != null ? String.valueOf(r.getMaHoSoMan()) : null)
                        .scoreDate(r.getNgayChamDiem().toString())
                        .iss7(String.valueOf(r.getDiemNguaIss()))
                        .hss7(String.valueOf(r.getDiemSanPhuHss()))
                        .dailyScore(String.valueOf(r.getDiemUasNgay() != null
                                ? r.getDiemUasNgay()
                                : r.getDiemNguaIss() + r.getDiemSanPhuHss()))
                        .note(null)
                        .build())
                .toList();

        return ApiResponse.ok(data);
    }

    private UAS7CycleItemDto toCycleItemDto(ChuKyTheoDoiUAS7 cycle, int validDays, int totalScore) {
        return UAS7CycleItemDto.builder()
                .cycleId(String.valueOf(cycle.getMaChuKy()))
                .patientId(String.valueOf(cycle.getMaBenhNhan()))
                .startDate(cycle.getNgayBatDau().toString())
                .endDate(cycle.getNgayKetThuc().toString())
                .status(cycle.getTrangThaiChuKy() != null ? cycle.getTrangThaiChuKy() : "DANG_THEO_DOI")
                .validDays(validDays)
                .totalScore(totalScore)
                .createdAt(cycle.getThoiDiemTao() != null ? cycle.getThoiDiemTao().toString() : null)
                .updatedAt(cycle.getThoiDiemCapNhat() != null ? cycle.getThoiDiemCapNhat().toString() : null)
                .build();
    }
}
