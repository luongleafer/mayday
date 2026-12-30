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
import mayday.services.notifications.BusinessNotificationService;
import mayday.utils.PersistenceUtils;
import org.springframework.beans.factory.annotation.Autowired;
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

    @Autowired(required = false)
    private BusinessNotificationService businessNotificationService;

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
        if (businessNotificationService != null) {
            businessNotificationService.onUas7DailyScoreRecorded(maBenhNhan, maHoSoMan, scoreDate, dailyScore);
        }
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
    public ApiResponse<List<UAS7ScoreItemDto>> getUas7HistoryByPatient(
            String patientIdValue, String recordIdValue, Authentication viewer) {
        long patientId = requireHistoryPatient(patientIdValue, viewer);
        Long recordId = resolveHistoryRecord(recordIdValue, patientId);
        return ApiResponse.ok(findHistoryScores(patientId, recordId).stream().map(this::toHistoryScore).toList());
    }

    @Transactional(readOnly = true)
    public ApiResponse<List<UAS7CycleItemDto>> getPatientCycleSummaries(
            String patientIdValue, String recordIdValue, Authentication viewer) {
        long patientId = requireHistoryPatient(patientIdValue, viewer);
        Long recordId = resolveHistoryRecord(recordIdValue, patientId);
        List<NhatKyUASHangNgay> records = findHistoryScores(patientId, recordId);
        List<UAS7CycleItemDto> data = chuKyTheoDoiUAS7Repository.findByMaBenhNhanOrderByNgayBatDauDesc(patientId)
                .stream()
                .map(cycle -> summarizeCycle(cycle, records, recordId != null))
                .flatMap(Optional::stream)
                .toList();
        return ApiResponse.ok(data);
    }

    private long requireHistoryPatient(String patientIdValue, Authentication viewer) {
        long maBenhNhan = parseHistoryId(patientIdValue, "patient_id");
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
        return maBenhNhan;
    }

    private Long resolveHistoryRecord(String recordIdValue, long patientId) {
        if (recordIdValue == null) {
            return null;
        }
        long recordId = parseHistoryId(recordIdValue, "medical_record_id");
        if (!hoSoBenhAnRepository.existsByMaHoSoAndMaBenhNhan(recordId, patientId)) {
            throw new NotFoundException("Medical record", recordId);
        }
        return recordId;
    }

    private long parseHistoryId(String value, String parameter) {
        long id;
        try {
            id = Long.parseLong(value);
        } catch (NumberFormatException exception) {
            throw new ApiException(HttpStatus.BAD_REQUEST, ApiResponseEnum.INVALID_PARAMETER_TYPE,
                    parameter + " must be an integer");
        }
        if (id <= 0) {
            throw new InvalidParameterValueException(parameter + " must be a positive integer");
        }
        return id;
    }

    private List<NhatKyUASHangNgay> findHistoryScores(long patientId, Long recordId) {
        return recordId == null
                ? nhatKyUASHangNgayRepository.findByMaBenhNhanOrderByNgayChamDiemDesc(patientId)
                : nhatKyUASHangNgayRepository.findByMaBenhNhanAndMaHoSoManOrderByNgayChamDiemDesc(patientId, recordId);
    }

    private Optional<UAS7CycleItemDto> summarizeCycle(
            ChuKyTheoDoiUAS7 cycle, List<NhatKyUASHangNgay> records, boolean recordScoped) {
        List<NhatKyUASHangNgay> cycleRecords = records.stream()
                .filter(row -> isWithinCycle(cycle, row)
                        && (row.getMaChuKy() == null || cycle.getMaChuKy().equals(row.getMaChuKy())))
                .toList();
        if (recordScoped && cycleRecords.isEmpty()) {
            return Optional.empty();
        }
        List<NhatKyUASHangNgay> validRows = cycleRecords.stream()
                .filter(row -> "HOP_LE".equalsIgnoreCase(row.getTrangThaiNgay()))
                .toList();
        Integer total = validRows.size() == 7 ? validRows.stream().mapToInt(this::dailyScore).sum() : null;
        return Optional.of(toCycleItemDto(cycle, validRows.size(), total));
    }

    private boolean isWithinCycle(ChuKyTheoDoiUAS7 cycle, NhatKyUASHangNgay row) {
        return !row.getNgayChamDiem().isBefore(cycle.getNgayBatDau())
                && !row.getNgayChamDiem().isAfter(cycle.getNgayKetThuc());
    }

    private int dailyScore(NhatKyUASHangNgay row) {
        return row.getDiemUasNgay() != null ? row.getDiemUasNgay() : row.getDiemNguaIss() + row.getDiemSanPhuHss();
    }

    private UAS7ScoreItemDto toHistoryScore(NhatKyUASHangNgay row) {
        return UAS7ScoreItemDto.builder()
                .patientId(String.valueOf(row.getMaBenhNhan()))
                .medicalRecordId(row.getMaHoSoMan() != null ? String.valueOf(row.getMaHoSoMan()) : null)
                .scoreDate(row.getNgayChamDiem().toString())
                .iss7(String.valueOf(row.getDiemNguaIss()))
                .hss7(String.valueOf(row.getDiemSanPhuHss()))
                .dailyScore(String.valueOf(dailyScore(row)))
                .build();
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
                                    && isWithinCycle(cycle, r)))
                            .toList();
                    int validDays = (int) cycleRecords.stream()
                            .filter(r -> "HOP_LE".equalsIgnoreCase(r.getTrangThaiNgay()))
                            .count();
                    int totalScore = cycleRecords.stream()
                            .mapToInt(this::dailyScore)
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
        if (businessNotificationService != null) {
            businessNotificationService.onUas7CycleCreated(maBenhNhan, saved.getMaChuKy(), startDate, endDate);
        }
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
                        && isWithinCycle(cycle, r)))
                .map(this::toHistoryScore)
                .toList();

        return ApiResponse.ok(data);
    }

    private UAS7CycleItemDto toCycleItemDto(ChuKyTheoDoiUAS7 cycle, int validDays, Integer totalScore) {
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
