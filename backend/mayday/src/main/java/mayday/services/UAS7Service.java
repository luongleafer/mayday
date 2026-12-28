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
import mayday.entities.hosobenhan.HoSoBenhAn;
import mayday.dto.responses.ApiResponseEnum;
import mayday.repositories.BenhNhanRepository;
import mayday.repositories.ChuKyTheoDoiUAS7Repository;
import mayday.repositories.HoSoBenhAnRepository;
import mayday.repositories.NhatKyUASHangNgayRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Optional;

@Service
@RequiredArgsConstructor
public class UAS7Service {

    private final HoSoBenhAnRepository hoSoBenhAnRepository;
    private final NhatKyUASHangNgayRepository nhatKyUASHangNgayRepository;
    private final ChuKyTheoDoiUAS7Repository chuKyTheoDoiUAS7Repository;
    private final BenhNhanRepository benhNhanRepository;

    // UAS701: Kiểm tra điều kiện chấm điểm
    @Transactional(readOnly = true)
    public ApiResponse<UAS7EligibilityData> checkUas7Eligibility(Long maBenhNhan) {
        Optional<HoSoBenhAn> hoSoActive = hoSoBenhAnRepository.findActiveByMaBenhNhan(maBenhNhan);

        if (hoSoActive.isPresent()) {
            UAS7EligibilityData data = UAS7EligibilityData.builder()
                    .eligible("true")
                    .medicalRecordId(String.valueOf(hoSoActive.get().getMaHoSo()))
                    .build();
            return ApiResponse.ok(data);
        }

        UAS7EligibilityData data = UAS7EligibilityData.builder()
                .eligible("false")
                .medicalRecordId(null)
                .build();
        return ApiResponse.ok(data);
    }

    // UAS702: Khởi tạo điểm UAS7 hằng ngày
    @Transactional
    public ApiResponse<List<UAS7ScoreItemDto>> uas7DailyCreate(Long maBenhNhan, UAS7CreateRequestDto request) {
        // 1.
        LocalDate scoreDate;
        try {
            if (request.getScoreDate() == null) {
                return ApiResponseEnum.INVALID_PARAMETER_TYPE.withData(null);
            }
            scoreDate = LocalDate.parse(request.getScoreDate());
        } catch (Exception e) {
            return ApiResponseEnum.INVALID_PARAMETER_TYPE.withData(null);
        }

        // 2. Kiểm tra trùng ngày chấm điểm
        if (nhatKyUASHangNgayRepository.existsByMaBenhNhanAndNgayChamDiem(maBenhNhan, scoreDate)) {
            return ApiResponseEnum.ACTION_DONE.withData(null);
        }

        // 3.
        short iss7;
        try {
            if (request.getIss7() == null) {
                return ApiResponseEnum.INVALID_PARAMETER_VALUE.withData(null);
            }
            iss7 = Short.parseShort(request.getIss7());
            if (iss7 < 0 || iss7 > 3) {
                return ApiResponseEnum.INVALID_PARAMETER_VALUE.withData(null);
            }
        } catch (NumberFormatException e) {
            return ApiResponseEnum.INVALID_PARAMETER_VALUE.withData(null);
        }

        // 4.
        short hss7;
        try {
            if (request.getHss7() == null) {
                return ApiResponseEnum.INVALID_PARAMETER_VALUE.withData(null);
            }
            hss7 = Short.parseShort(request.getHss7());
            if (hss7 < 0 || hss7 > 3) {
                return ApiResponseEnum.INVALID_PARAMETER_VALUE.withData(null);
            }
        } catch (NumberFormatException e) {
            return ApiResponseEnum.INVALID_PARAMETER_VALUE.withData(null);
        }

        // 5. Parse medical_record_id
        Long maHoSoMan = null;
        if (request.getMedicalRecordId() != null && !request.getMedicalRecordId().isBlank()) {
            try {
                maHoSoMan = Long.parseLong(request.getMedicalRecordId());
            } catch (NumberFormatException e) {
                return ApiResponseEnum.NOT_FOUND.withData(null);
            }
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

        NhatKyUASHangNgay saved = nhatKyUASHangNgayRepository.save(entity);

        int dailyScore = iss7 + hss7;
        String nowStr = OffsetDateTime.now().toString();
        String updatedAtStr = saved.getThoiDiemCapNhat() != null
                ? saved.getThoiDiemCapNhat().toString()
                : nowStr;

        UAS7ScoreItemDto item = UAS7ScoreItemDto.builder()
                .patientId(String.valueOf(maBenhNhan))
                .medicalRecordId(maHoSoMan != null ? String.valueOf(maHoSoMan) : null)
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

    // UAS704: Truy xuất toàn bộ lịch sử điểm
    @Transactional(readOnly = true)
    public ApiResponse<List<UAS7ScoreItemDto>> getUas7HistoryByPatient(String maBenhNhanStr) {
        Long maBenhNhan;
        try {
            maBenhNhan = Long.parseLong(maBenhNhanStr);
        } catch (NumberFormatException e) {
            return ApiResponseEnum.NOT_FOUND.withData(null);
        }

        if (!benhNhanRepository.existsById(maBenhNhan)) {
            return ApiResponseEnum.NOT_FOUND.withData(null);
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

        Optional<HoSoBenhAn> hoSoActive = hoSoBenhAnRepository.findActiveByMaBenhNhan(maBenhNhan);
        if (hoSoActive.isEmpty()) {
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