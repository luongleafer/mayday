package mayday.services.lab;

import lombok.RequiredArgsConstructor;
import mayday.dto.requests.CreateLabRequestDto;
import mayday.dto.responses.ApiResponseEnum;
import mayday.dto.responses.CreateLabResponseDto;
import mayday.dto.responses.LabResultsResponseDto;
import mayday.entities.hosobenhan.HoSoBenhAn;
import mayday.entities.nguoi.NhanVien;
import mayday.entities.xetnghiem.ChiTietPhieuXetNghiem;
import mayday.entities.xetnghiem.KetQuaXetNghiem;
import mayday.entities.xetnghiem.PhieuYeuCauXetNghiem;
import mayday.exceptions.api.ApiException;
import mayday.repositories.HoSoBenhAnRepository;
import mayday.repositories.NhanVienRepository;
import mayday.repositories.PhienKhamRepository;
import mayday.repositories.PhieuYeuCauXetNghiemRepository;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.OffsetDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

@Service
@RequiredArgsConstructor
public class LabService {

    private final PhieuYeuCauXetNghiemRepository phieuYeuCauXetNghiemRepository;
    private final HoSoBenhAnRepository hoSoBenhAnRepository;
    private final PhienKhamRepository phienKhamRepository;
    private final NhanVienRepository nhanVienRepository;

    @Transactional
    @PreAuthorize("hasRole('doctor')")
    public CreateLabResponseDto createLabRequest(
            CreateLabRequestDto request,
            Authentication user
    ) {
        Long recordId = parseRecordId(request == null ? null : request.getMedicalRecordId());
        hoSoBenhAnRepository.findById(recordId)
                .orElseThrow(() -> new ApiException(
                        HttpStatus.NOT_FOUND, ApiResponseEnum.NOT_FOUND, "Medical record not found"));

        Long doctorId = resolveAuthenticatedId(user);
        ensureDoctorAssigned(recordId, doctorId);
        NhanVien doctor = nhanVienRepository.findById(doctorId)
                .orElseThrow(() -> new ApiException(
                        HttpStatus.FORBIDDEN, ApiResponseEnum.UNAUTHORIZED, "Doctor not found"));

        List<CreateLabRequestDto.LabRequestItemDto> requestItems = validateItems(request.getItems());

        PhieuYeuCauXetNghiem phieu = PhieuYeuCauXetNghiem.builder()
                .maHoSo(recordId)
                .bacSi(doctor)
                .trangThai("PENDING")
                .ghiChu(request.getNote())
                .thoiDiemTao(OffsetDateTime.now())
                .thoiDiemCapNhat(OffsetDateTime.now())
                .build();

        for (CreateLabRequestDto.LabRequestItemDto itemDto : requestItems) {
            ChiTietPhieuXetNghiem chiTiet = ChiTietPhieuXetNghiem.builder()
                    .tenXetNghiem(itemDto.getTestName().trim())
                    .moTaYeuCau(itemDto.getDescription())
                    .thoiDiemTao(OffsetDateTime.now())
                    .build();
            phieu.themChiTiet(chiTiet);
        }

        PhieuYeuCauXetNghiem saved = phieuYeuCauXetNghiemRepository.save(phieu);

        List<CreateLabResponseDto.LabRequestItemData> itemDataList = new ArrayList<>();
        for (ChiTietPhieuXetNghiem chiTiet : saved.getDanhSachChiTiet()) {
            itemDataList.add(CreateLabResponseDto.LabRequestItemData.builder()
                    .id(String.valueOf(chiTiet.getMaChiTietXn()))
                    .testName(chiTiet.getTenXetNghiem())
                    .description(chiTiet.getMoTaYeuCau())
                    .build());
        }

        CreateLabResponseDto.LabRequestData data = CreateLabResponseDto.LabRequestData.builder()
                .id(String.valueOf(saved.getMaPhieuXetNghiem()))
                .labRequestId(String.valueOf(saved.getMaPhieuXetNghiem()))
                .medicalRecordId(String.valueOf(saved.getMaHoSo()))
                .requestedBy(String.valueOf(saved.getBacSi().getMaNhanVien()))
                .status(saved.getTrangThai())
                .note(saved.getGhiChu())
                .items(itemDataList)
                .createdAt(saved.getThoiDiemTao().format(DateTimeFormatter.ISO_OFFSET_DATE_TIME))
                .build();

        return CreateLabResponseDto.builder()
                .data(data)
                .build();
    }

    @Transactional(readOnly = true)
    @PreAuthorize("hasAnyRole('doctor', 'patient')")
    public LabResultsResponseDto getLabResults(Long recordId, Authentication user) {
        if (recordId == null || recordId <= 0) {
            throw new ApiException(HttpStatus.BAD_REQUEST,
                    ApiResponseEnum.INVALID_PARAMETER_TYPE, "Medical record id must be a positive number");
        }

        HoSoBenhAn record = hoSoBenhAnRepository.findById(recordId)
                .orElseThrow(() -> new ApiException(
                        HttpStatus.NOT_FOUND, ApiResponseEnum.NOT_FOUND, "Medical record not found"));

        Long callerId = resolveAuthenticatedId(user);
        if (hasRole(user, "patient")) {
            if (record.getMaBenhNhan() == null || !record.getMaBenhNhan().equals(callerId)) {
                throw new ApiException(HttpStatus.FORBIDDEN,
                        ApiResponseEnum.UNAUTHORIZED, "Cannot access another user's data");
            }
        } else {
            ensureDoctorAssigned(recordId, callerId);
        }

        List<PhieuYeuCauXetNghiem> requests =
                phieuYeuCauXetNghiemRepository.findByMaHoSoOrderByThoiDiemTaoDesc(recordId);

        List<LabResultsResponseDto.LabRequestDetailData> requestDataList = new ArrayList<>();
        for (PhieuYeuCauXetNghiem request : requests) {
            List<LabResultsResponseDto.LabResultItemDetailData> itemDetailList = new ArrayList<>();
            for (ChiTietPhieuXetNghiem chiTiet : request.getDanhSachChiTiet()) {
                KetQuaXetNghiem ketQua = chiTiet.getKetQua();
                itemDetailList.add(LabResultsResponseDto.LabResultItemDetailData.builder()
                        .id(String.valueOf(chiTiet.getMaChiTietXn()))
                        .testName(chiTiet.getTenXetNghiem())
                        .resultId(ketQua != null && ketQua.getMaKetQuaXn() != null
                                ? String.valueOf(ketQua.getMaKetQuaXn()) : null)
                        .resultValue(ketQua != null ? ketQua.getGiaTriKetQua() : null)
                        .concludedBy(ketQua != null && ketQua.getBacSiKetLuan() != null
                                ? String.valueOf(ketQua.getBacSiKetLuan().getMaNhanVien()) : null)
                        .resultNote(ketQua != null ? ketQua.getGhiChuKetQua() : null)
                        .build());
            }

            requestDataList.add(LabResultsResponseDto.LabRequestDetailData.builder()
                    .id(String.valueOf(request.getMaPhieuXetNghiem()))
                    .requestedBy(String.valueOf(request.getBacSi().getMaNhanVien()))
                    .status(request.getTrangThai())
                    .note(request.getGhiChu())
                    .items(itemDetailList)
                    .createdAt(request.getThoiDiemTao().format(DateTimeFormatter.ISO_OFFSET_DATE_TIME))
                    .build());
        }

        return LabResultsResponseDto.builder()
                .data(requestDataList)
                .build();
    }

    private Long parseRecordId(String medicalRecordId) {
        if (isBlank(medicalRecordId)) {
            throw new ApiException(HttpStatus.BAD_REQUEST,
                    ApiResponseEnum.NOT_ENOUGH_PARAMETER, "Medical record id is required");
        }
        try {
            return Long.parseLong(medicalRecordId.trim());
        } catch (NumberFormatException exception) {
            throw new ApiException(HttpStatus.BAD_REQUEST,
                    ApiResponseEnum.INVALID_PARAMETER_TYPE, "Medical record id must be a number");
        }
    }

    private Long resolveAuthenticatedId(Authentication user) {
        if (user == null || isBlank(user.getName())) {
            throw new ApiException(HttpStatus.FORBIDDEN,
                    ApiResponseEnum.UNAUTHORIZED, "Cannot identify user");
        }
        try {
            return Long.parseLong(user.getName());
        } catch (NumberFormatException exception) {
            throw new ApiException(HttpStatus.FORBIDDEN,
                    ApiResponseEnum.UNAUTHORIZED, "Cannot identify user");
        }
    }

    private boolean hasRole(Authentication user, String role) {
        return user.getAuthorities().stream()
                .anyMatch(authority -> ("ROLE_" + role).equals(authority.getAuthority()));
    }

    private void ensureDoctorAssigned(Long recordId, Long doctorId) {
        if (phienKhamRepository.existsByMaHoSo(recordId)
                && !phienKhamRepository.existsByMaHoSoAndMaBacSi(recordId, doctorId)) {
            throw new ApiException(HttpStatus.FORBIDDEN,
                    ApiResponseEnum.UNAUTHORIZED, "Doctor not assigned");
        }
    }

    private List<CreateLabRequestDto.LabRequestItemDto> validateItems(
            List<CreateLabRequestDto.LabRequestItemDto> items) {
        if (items == null || items.isEmpty()) {
            throw new ApiException(HttpStatus.BAD_REQUEST,
                    ApiResponseEnum.NOT_ENOUGH_PARAMETER, "Lab tests list cannot be empty");
        }
        for (CreateLabRequestDto.LabRequestItemDto item : items) {
            if (item == null || isBlank(item.getTestName())) {
                throw new ApiException(HttpStatus.BAD_REQUEST,
                        ApiResponseEnum.NOT_ENOUGH_PARAMETER, "Test name required");
            }
        }
        return items;
    }

    private boolean isBlank(String value) {
        return value == null || value.trim().isEmpty();
    }
}
