package mayday.services.lab;

import lombok.RequiredArgsConstructor;
import mayday.dto.requests.CreateLabRequestDto;
import mayday.dto.responses.ApiResponseEnum;
import mayday.dto.responses.CreateLabResponseDto;
import mayday.dto.responses.LabResultsResponseDto;
import mayday.entities.hosobenhan.HoSoBenhAn;
import mayday.entities.nguoi.NhanVien;
import mayday.entities.phienkham.PhienKham;
import mayday.entities.xetnghiem.ChiTietPhieuXetNghiem;
import mayday.entities.xetnghiem.KetQuaXetNghiem;
import mayday.entities.xetnghiem.PhieuYeuCauXetNghiem;
import mayday.exceptions.api.ApiException;
import mayday.repositories.HoSoBenhAnRepository;
import mayday.repositories.NhanVienRepository;
import mayday.repositories.PhienKhamRepository;
import mayday.repositories.PhieuYeuCauXetNghiemRepository;
import mayday.services.notifications.BusinessNotificationService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.OffsetDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class LabService {

    private static final List<Map<String, String>> LAB_CATALOG = List.of(
            Map.of("test_code", "CBC", "test_name", "Công thức máu toàn phần (CBC)"),
            Map.of("test_code", "IGE_TOTAL", "test_name", "Định lượng IgE toàn phần"),
            Map.of("test_code", "CRP", "test_name", "Định lượng CRP (C-Reactive Protein)"),
            Map.of("test_code", "ESR", "test_name", "Tốc độ máu lắng (ESR)"),
            Map.of("test_code", "TSH", "test_name", "Định lượng TSH (Tuyến giáp)"),
            Map.of("test_code", "FT4", "test_name", "Định lượng FT4 (Tuyến giáp)"),
            Map.of("test_code", "AST_ALT", "test_name", "Chức năng gan (AST / ALT)"),
            Map.of("test_code", "CREA", "test_name", "Chức năng thận (Creatinine / Urê)"),
            Map.of("test_code", "URINALYSIS", "test_name", "Tổng phân tích nước tiểu"),
            Map.of("test_code", "ASST", "test_name", "Test huyết thanh tự thân (ASST)"),
            Map.of("test_code", "SKIN_PRICK", "test_name", "Test lẩy da (Skin Prick Test)"),
            Map.of("test_code", "ANA", "test_name", "Kháng thể kháng nhân (ANA)")
    );

    private final PhieuYeuCauXetNghiemRepository phieuYeuCauXetNghiemRepository;
    private final HoSoBenhAnRepository hoSoBenhAnRepository;
    private final PhienKhamRepository phienKhamRepository;
    private final NhanVienRepository nhanVienRepository;

    @Autowired(required = false)
    private BusinessNotificationService businessNotificationService;

    public List<Map<String, String>> getLabCatalog() {
        return LAB_CATALOG;
    }

    @Transactional
    @PreAuthorize("hasRole('doctor')")
    public CreateLabResponseDto createLabRequest(
            CreateLabRequestDto request,
            Authentication user
    ) {
        Long recordId = parseRecordId(request == null ? null : request.getMedicalRecordId());
        HoSoBenhAn record = hoSoBenhAnRepository.findById(recordId)
                .orElseThrow(() -> new ApiException(
                        HttpStatus.NOT_FOUND, ApiResponseEnum.NOT_FOUND, "Medical record not found"));
        ensureRecordInProgress(record);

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
        if (businessNotificationService != null) {
            businessNotificationService.onLabRequestCreated(
                    recordId, saved.getMaPhieuXetNghiem(), record.getMaBenhNhan());
        }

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
            ensureDoctorParticipated(recordId, callerId);
        }

        List<PhieuYeuCauXetNghiem> requests =
                phieuYeuCauXetNghiemRepository.findByMaHoSoOrderByThoiDiemTaoDesc(recordId);

        List<LabResultsResponseDto.LabRequestDetailData> requestDataList = new ArrayList<>();
        for (PhieuYeuCauXetNghiem request : requests) {
            List<LabResultsResponseDto.LabResultItemDetailData> itemDetailList = new ArrayList<>();
            for (ChiTietPhieuXetNghiem chiTiet : request.getDanhSachChiTiet()) {
                KetQuaXetNghiem ketQua = chiTiet.getKetQua();
                NhanVien concludedDoctor = ketQua != null ? ketQua.getBacSiKetLuan() : null;
                itemDetailList.add(LabResultsResponseDto.LabResultItemDetailData.builder()
                        .id(String.valueOf(chiTiet.getMaChiTietXn()))
                        .testName(chiTiet.getTenXetNghiem())
                        .resultId(ketQua != null && ketQua.getMaKetQuaXn() != null
                                ? String.valueOf(ketQua.getMaKetQuaXn()) : null)
                        .resultValue(ketQua != null ? ketQua.getGiaTriKetQua() : null)
                        .concludedBy(concludedDoctor != null && concludedDoctor.getMaNhanVien() != null
                                ? String.valueOf(concludedDoctor.getMaNhanVien()) : null)
                        .concludedByName(resolveDoctorName(concludedDoctor))
                        .resultNote(ketQua != null ? ketQua.getGhiChuKetQua() : null)
                        .build());
            }

            NhanVien requestedDoctor = request.getBacSi();
            requestDataList.add(LabResultsResponseDto.LabRequestDetailData.builder()
                    .id(String.valueOf(request.getMaPhieuXetNghiem()))
                    .requestedBy(requestedDoctor != null && requestedDoctor.getMaNhanVien() != null
                            ? String.valueOf(requestedDoctor.getMaNhanVien()) : null)
                    .requestedByName(resolveDoctorName(requestedDoctor))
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

    @Transactional
    @PreAuthorize("hasAnyRole('doctor', 'admin', 'receptionist')")
    public Map<String, Object> updateLabRequestStatus(Long labRequestId, String rawStatus, Authentication user) {
        PhieuYeuCauXetNghiem request = phieuYeuCauXetNghiemRepository.findById(labRequestId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, ApiResponseEnum.NOT_FOUND, "Lab request not found"));
        if (isBlank(rawStatus)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, ApiResponseEnum.NOT_ENOUGH_PARAMETER, "status is required");
        }
        String normalized = rawStatus.trim().toLowerCase(java.util.Locale.ROOT);
        if (!List.of("pending", "in_progress", "completed", "cancelled").contains(normalized)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, ApiResponseEnum.INVALID_PARAMETER_VALUE, "Invalid lab request status");
        }
        request.setTrangThai(normalized);
        request.setThoiDiemCapNhat(OffsetDateTime.now());
        phieuYeuCauXetNghiemRepository.save(request);

        Long recordId = request.getMaHoSo();
        Long patientId = hoSoBenhAnRepository.findById(recordId).map(HoSoBenhAn::getMaBenhNhan).orElse(null);
        Long orderingDoctorId = request.getBacSi() != null ? request.getBacSi().getMaNhanVien() : null;
        Long actorId = resolveAuthenticatedId(user);
        if (businessNotificationService != null) {
            if ("in_progress".equals(normalized)) {
                businessNotificationService.onLabRequestInProgress(recordId, labRequestId, patientId);
            } else if ("cancelled".equals(normalized)) {
                boolean cancelledByOther = orderingDoctorId != null && !orderingDoctorId.equals(actorId);
                businessNotificationService.onLabRequestCancelled(recordId, labRequestId, patientId, orderingDoctorId, cancelledByOther);
            }
        }
        return Map.of("lab_request_id", labRequestId, "status", normalized);
    }

    @Transactional
    @PreAuthorize("hasAnyRole('doctor', 'admin')")
    public Map<String, Object> recordLabResults(
            Long labRequestId,
            List<Map<String, Object>> items,
            Boolean abnormalFlag,
            Authentication user
    ) {
        PhieuYeuCauXetNghiem labRequest = phieuYeuCauXetNghiemRepository.findById(labRequestId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, ApiResponseEnum.NOT_FOUND, "Lab request not found"));
        if (items == null || items.isEmpty()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, ApiResponseEnum.NOT_ENOUGH_PARAMETER, "Lab result items are required");
        }

        Long actorId = resolveAuthenticatedId(user);
        NhanVien actor = nhanVienRepository.findById(actorId).orElse(null);
        boolean hasAbnormal = Boolean.TRUE.equals(abnormalFlag);

        for (Map<String, Object> item : items) {
            Object rawItemId = item.get("item_id");
            if (rawItemId == null) {
                throw new ApiException(HttpStatus.BAD_REQUEST, ApiResponseEnum.NOT_ENOUGH_PARAMETER, "item_id is required");
            }
            Long itemId = Long.parseLong(String.valueOf(rawItemId).strip());
            ChiTietPhieuXetNghiem chiTiet = labRequest.getDanhSachChiTiet().stream()
                    .filter(c -> itemId.equals(c.getMaChiTietXn()))
                    .findFirst()
                    .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, ApiResponseEnum.NOT_FOUND, "Lab request item not found"));
            String resultValue = item.get("result_value") == null ? null : String.valueOf(item.get("result_value"));
            String resultNote = item.get("result_note") == null ? null : String.valueOf(item.get("result_note"));
            if (Boolean.TRUE.equals(item.get("abnormal"))) {
                hasAbnormal = true;
            }
            if (resultNote != null && resultNote.toLowerCase(java.util.Locale.ROOT).contains("bất thường")) {
                hasAbnormal = true;
            }

            KetQuaXetNghiem ketQua = chiTiet.getKetQua();
            if (ketQua == null) {
                ketQua = KetQuaXetNghiem.builder()
                        .chiTietPhieuXetNghiem(chiTiet)
                        .thoiDiemTao(OffsetDateTime.now())
                        .build();
                chiTiet.setKetQua(ketQua);
            }
            ketQua.setGiaTriKetQua(resultValue);
            ketQua.setGhiChuKetQua(resultNote);
            ketQua.setBacSiKetLuan(actor);
            ketQua.setThoiDiemCapNhat(OffsetDateTime.now());
        }

        boolean completedAll = labRequest.getDanhSachChiTiet().stream().allMatch(c -> c.getKetQua() != null);
        labRequest.setTrangThai(completedAll ? "completed" : "in_progress");
        labRequest.setThoiDiemCapNhat(OffsetDateTime.now());
        phieuYeuCauXetNghiemRepository.save(labRequest);

        Long recordId = labRequest.getMaHoSo();
        Long patientId = hoSoBenhAnRepository.findById(recordId).map(HoSoBenhAn::getMaBenhNhan).orElse(null);
        Long orderingDoctorId = labRequest.getBacSi() != null ? labRequest.getBacSi().getMaNhanVien() : null;
        if (businessNotificationService != null) {
            businessNotificationService.onLabResultsRecorded(
                    recordId, labRequestId, patientId, orderingDoctorId, completedAll, hasAbnormal);
        }
        return Map.of("lab_request_id", labRequestId, "status", labRequest.getTrangThai(), "abnormal", hasAbnormal);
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

    private void ensureRecordInProgress(HoSoBenhAn record) {
        if (!"in_progress".equals(record.getTrangThai())) {
            throw new ApiException(HttpStatus.BAD_REQUEST,
                    ApiResponseEnum.INVALID_PARAMETER_VALUE,
                    "Medical record must be in progress");
        }
    }

    private void ensureDoctorAssigned(Long recordId, Long doctorId) {
        PhienKham latestSession = phienKhamRepository
                .findFirstByMaHoSoOrderByLanKhamThuDescMaPhienKhamDesc(recordId)
                .orElseThrow(() -> new ApiException(HttpStatus.FORBIDDEN,
                        ApiResponseEnum.UNAUTHORIZED, "Doctor not assigned"));
        if (!doctorId.equals(latestSession.getMaBacSi())) {
            throw new ApiException(HttpStatus.FORBIDDEN,
                    ApiResponseEnum.UNAUTHORIZED, "Doctor not assigned");
        }
    }

    private void ensureDoctorParticipated(Long recordId, Long doctorId) {
        if (!phienKhamRepository.existsByMaHoSoAndMaBacSi(recordId, doctorId)) {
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
            if (item == null) {
                throw new ApiException(HttpStatus.BAD_REQUEST,
                        ApiResponseEnum.NOT_ENOUGH_PARAMETER, "Test name required");
            }
            if (isBlank(item.getTestName()) && !isBlank(item.getTestCode())) {
                String code = item.getTestCode().trim();
                String resolvedName = LAB_CATALOG.stream()
                        .filter(entry -> code.equalsIgnoreCase(entry.get("test_code")))
                        .map(entry -> entry.get("test_name"))
                        .findFirst()
                        .orElse(code);
                item.setTestName(resolvedName);
            }
            if (isBlank(item.getTestName())) {
                throw new ApiException(HttpStatus.BAD_REQUEST,
                        ApiResponseEnum.NOT_ENOUGH_PARAMETER, "Test name required");
            }
        }
        return items;
    }

    private String resolveDoctorName(NhanVien doctor) {
        if (doctor == null || doctor.getNguoi() == null || isBlank(doctor.getNguoi().getHoTen())) {
            return null;
        }
        return doctor.getNguoi().getHoTen().trim();
    }

    private boolean isBlank(String value) {
        return value == null || value.trim().isEmpty();
    }
}
