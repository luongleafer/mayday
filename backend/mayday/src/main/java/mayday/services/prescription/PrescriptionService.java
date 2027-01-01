package mayday.services.prescription;

import lombok.RequiredArgsConstructor;
import mayday.dto.requests.CreatePrescriptionRequestDto;
import mayday.dto.requests.PrescriptionItemRequestDto;
import mayday.dto.responses.ApiResponseEnum;
import mayday.dto.responses.CreatePrescriptionResponseDto;
import mayday.entities.donthuoc.ChiTietDonThuoc;
import mayday.entities.donthuoc.DonThuoc;
import mayday.entities.hosobenhan.HoSoBenhAn;
import mayday.entities.nguoi.NhanVien;
import mayday.entities.phienkham.PhienKham;
import mayday.entities.thuoc.Thuoc;
import mayday.exceptions.api.ApiException;
import mayday.repositories.DonThuocRepository;
import mayday.repositories.HoSoBenhAnRepository;
import mayday.repositories.NhanVienRepository;
import mayday.repositories.PhienKhamRepository;
import mayday.repositories.ThuocRepository;
import mayday.services.notifications.BusinessNotificationService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.OffsetDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class PrescriptionService {

    private final DonThuocRepository donThuocRepository;
    private final HoSoBenhAnRepository hoSoBenhAnRepository;
    private final PhienKhamRepository phienKhamRepository;
    private final NhanVienRepository nhanVienRepository;
    private final ThuocRepository thuocRepository;

    @Autowired(required = false)
    private JdbcTemplate jdbcTemplate;

    @Autowired(required = false)
    private BusinessNotificationService businessNotificationService;

    @PreAuthorize("hasRole('doctor')")
    public List<Map<String, String>> getMedicineCatalog() {
        return thuocRepository.findAllByOrderByTenThuocAsc().stream()
                .map(thuoc -> {
                    Map<String, String> item = new LinkedHashMap<>();
                    item.put("medicine_code", thuoc.getMaThuoc());
                    item.put("medicine_name", thuoc.getTenThuoc());
                    item.put("active_ingredient", thuoc.getHoatChat() != null ? thuoc.getHoatChat() : "");
                    return item;
                })
                .toList();
    }

    @Transactional
    @PreAuthorize("hasRole('doctor')")
    public CreatePrescriptionResponseDto createPrescription(
            CreatePrescriptionRequestDto request,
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

        List<PrescriptionItemRequestDto> requestItems = validateItems(request.getItems());

        DonThuoc donThuoc = DonThuoc.builder()
                .maHoSo(recordId)
                .bacSi(doctor)
                .ghiChuDieuTri(buildNote(request, requestItems))
                .thoiDiemTao(OffsetDateTime.now())
                .thoiDiemCapNhat(OffsetDateTime.now())
                .build();

        for (PrescriptionItemRequestDto itemDto : requestItems) {
            // Review của Chú Quang Lương: map tên thuốc về bảng thuoc qua ma_thuoc.
            Thuoc thuoc = thuocRepository.findFirstByTenThuocIgnoreCase(itemDto.getMedicineName().trim())
                    .orElseThrow(() -> new ApiException(
                            HttpStatus.BAD_REQUEST,
                            ApiResponseEnum.INVALID_PARAMETER_VALUE,
                            "Medicine not found: " + itemDto.getMedicineName().trim()));

            ChiTietDonThuoc chiTiet = ChiTietDonThuoc.builder()
                    .thuoc(thuoc)
                    .lieuDung(buildDosage(itemDto))
                    .thoiGianDung(isBlank(itemDto.getDuration()) ? "Theo chỉ định" : itemDto.getDuration().trim())
                    .thoiDiemTao(OffsetDateTime.now())
                    .build();
            donThuoc.themChiTiet(chiTiet);
        }

        DonThuoc saved = donThuocRepository.save(donThuoc);
        if (businessNotificationService != null) {
            businessNotificationService.onPrescriptionCreated(recordId, saved.getMaDonThuoc(), record.getMaBenhNhan());
        }

        List<CreatePrescriptionResponseDto.PrescriptionItemData> itemDataList = new ArrayList<>();
        List<ChiTietDonThuoc> savedItems = saved.getDanhSachChiTiet();
        for (int i = 0; i < requestItems.size(); i++) {
            PrescriptionItemRequestDto itemDto = requestItems.get(i);
            ChiTietDonThuoc savedItem = savedItems.get(i);
            itemDataList.add(CreatePrescriptionResponseDto.PrescriptionItemData.builder()
                    .prescriptionItemId(String.valueOf(savedItem.getMaChiTietDonThuoc()))
                    .medicineName(savedItem.getThuoc().getTenThuoc())
                    .dosage(itemDto.getDosage())
                    .frequency(itemDto.getFrequency())
                    .duration(itemDto.getDuration())
                    .instruction(itemDto.getInstruction())
                    .build());
        }

        CreatePrescriptionResponseDto.PrescriptionData data = CreatePrescriptionResponseDto.PrescriptionData.builder()
                .prescriptionId(String.valueOf(saved.getMaDonThuoc()))
                .medicalRecordId(String.valueOf(saved.getMaHoSo()))
                .createdBy(String.valueOf(saved.getBacSi().getMaNhanVien()))
                .note(request.getNote())
                .totalMedicines(String.valueOf(itemDataList.size()))
                .items(itemDataList)
                .createdAt(saved.getThoiDiemTao().format(DateTimeFormatter.ISO_OFFSET_DATE_TIME))
                .build();

        return CreatePrescriptionResponseDto.builder()
                .data(data)
                .build();
    }

    @Transactional
    @PreAuthorize("hasRole('doctor')")
    public CreatePrescriptionResponseDto updatePrescription(
            Long prescriptionId,
            CreatePrescriptionRequestDto request,
            Authentication user
    ) {
        DonThuoc donThuoc = donThuocRepository.findById(prescriptionId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, ApiResponseEnum.NOT_FOUND, "Prescription not found"));
        Long doctorId = resolveAuthenticatedId(user);
        if (donThuoc.getBacSi() == null || !doctorId.equals(donThuoc.getBacSi().getMaNhanVien())) {
            throw new ApiException(HttpStatus.FORBIDDEN, ApiResponseEnum.UNAUTHORIZED, "Doctor not assigned");
        }
        HoSoBenhAn record = hoSoBenhAnRepository.findById(donThuoc.getMaHoSo())
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, ApiResponseEnum.NOT_FOUND, "Medical record not found"));

        List<PrescriptionItemRequestDto> requestItems = validateItems(request.getItems());
        donThuoc.setGhiChuDieuTri(buildNote(request, requestItems));
        donThuoc.setThoiDiemCapNhat(OffsetDateTime.now());
        donThuoc.getDanhSachChiTiet().clear();
        for (PrescriptionItemRequestDto itemDto : requestItems) {
            Thuoc thuoc = thuocRepository.findFirstByTenThuocIgnoreCase(itemDto.getMedicineName().trim())
                    .orElseThrow(() -> new ApiException(
                            HttpStatus.BAD_REQUEST, ApiResponseEnum.INVALID_PARAMETER_VALUE,
                            "Medicine not found: " + itemDto.getMedicineName().trim()));
            donThuoc.themChiTiet(ChiTietDonThuoc.builder()
                    .thuoc(thuoc)
                    .lieuDung(buildDosage(itemDto))
                    .thoiGianDung(isBlank(itemDto.getDuration()) ? "Theo chỉ định" : itemDto.getDuration().trim())
                    .thoiDiemTao(OffsetDateTime.now())
                    .build());
        }
        DonThuoc saved = donThuocRepository.save(donThuoc);
        if (businessNotificationService != null) {
            businessNotificationService.onPrescriptionUpdatedOrCancelled(
                    record.getMaHoSo(), saved.getMaDonThuoc(), record.getMaBenhNhan(), false);
        }

        List<CreatePrescriptionResponseDto.PrescriptionItemData> itemDataList = new ArrayList<>();
        for (int i = 0; i < requestItems.size(); i++) {
            PrescriptionItemRequestDto itemDto = requestItems.get(i);
            ChiTietDonThuoc savedItem = saved.getDanhSachChiTiet().get(i);
            itemDataList.add(CreatePrescriptionResponseDto.PrescriptionItemData.builder()
                    .prescriptionItemId(String.valueOf(savedItem.getMaChiTietDonThuoc()))
                    .medicineName(savedItem.getThuoc().getTenThuoc())
                    .dosage(itemDto.getDosage())
                    .frequency(itemDto.getFrequency())
                    .duration(itemDto.getDuration())
                    .instruction(itemDto.getInstruction())
                    .build());
        }
        return CreatePrescriptionResponseDto.builder()
                .data(CreatePrescriptionResponseDto.PrescriptionData.builder()
                        .prescriptionId(String.valueOf(saved.getMaDonThuoc()))
                        .medicalRecordId(String.valueOf(saved.getMaHoSo()))
                        .createdBy(String.valueOf(saved.getBacSi().getMaNhanVien()))
                        .note(request.getNote())
                        .totalMedicines(String.valueOf(itemDataList.size()))
                        .items(itemDataList)
                        .createdAt(saved.getThoiDiemTao().format(DateTimeFormatter.ISO_OFFSET_DATE_TIME))
                        .build())
                .build();
    }

    @Transactional
    @PreAuthorize("hasRole('doctor')")
    public void deletePrescription(Long prescriptionId, Authentication user) {
        DonThuoc donThuoc = donThuocRepository.findById(prescriptionId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, ApiResponseEnum.NOT_FOUND, "Prescription not found"));
        Long doctorId = resolveAuthenticatedId(user);
        if (donThuoc.getBacSi() == null || !doctorId.equals(donThuoc.getBacSi().getMaNhanVien())) {
            throw new ApiException(HttpStatus.FORBIDDEN, ApiResponseEnum.UNAUTHORIZED, "Doctor not assigned");
        }
        Long recordId = donThuoc.getMaHoSo();
        Long patientId = hoSoBenhAnRepository.findById(recordId).map(HoSoBenhAn::getMaBenhNhan).orElse(null);
        donThuocRepository.delete(donThuoc);
        if (businessNotificationService != null) {
            businessNotificationService.onPrescriptionUpdatedOrCancelled(recordId, prescriptionId, patientId, true);
        }
    }

    @Transactional
    @PreAuthorize("hasRole('doctor')")
    public Map<String, Object> createStopMedicationInstruction(
            Long prescriptionId,
            String medicineToStop,
            java.time.LocalDate stopFromDate,
            Integer stopDurationDays,
            String purpose,
            String otherPurposeDetail,
            Authentication user
    ) {
        DonThuoc donThuoc = donThuocRepository.findById(prescriptionId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, ApiResponseEnum.NOT_FOUND, "Prescription not found"));
        Long doctorId = resolveAuthenticatedId(user);
        if (donThuoc.getBacSi() == null || !doctorId.equals(donThuoc.getBacSi().getMaNhanVien())) {
            throw new ApiException(HttpStatus.FORBIDDEN, ApiResponseEnum.UNAUTHORIZED, "Doctor not assigned");
        }
        if (isBlank(medicineToStop)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, ApiResponseEnum.NOT_ENOUGH_PARAMETER, "medicine_to_stop is required");
        }
        Long instructionId = jdbcTemplate.queryForObject("""
                INSERT INTO public.chidanngungthuoc
                    (ma_don_thuoc, thuoc_can_ngung, ngung_tu_ngay, thoi_gian_ngung_ngay, muc_dich, muc_dich_khac_ghi_ro)
                VALUES (?, ?, ?, ?, ?, ?)
                RETURNING ma_chi_dan_ngung
                """, Long.class,
                prescriptionId, medicineToStop.trim(), stopFromDate, stopDurationDays, purpose, otherPurposeDetail);

        Long recordId = donThuoc.getMaHoSo();
        Long patientId = hoSoBenhAnRepository.findById(recordId).map(HoSoBenhAn::getMaBenhNhan).orElse(null);
        if (businessNotificationService != null) {
            businessNotificationService.onStopMedicationInstructed(
                    recordId, prescriptionId, patientId, medicineToStop.trim(), stopFromDate);
        }
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("stop_instruction_id", instructionId);
        result.put("prescription_id", prescriptionId);
        result.put("medicine_to_stop", medicineToStop.trim());
        result.put("stop_from_date", stopFromDate == null ? null : stopFromDate.toString());
        return result;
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
                    ApiResponseEnum.UNAUTHORIZED, "Cannot identify doctor");
        }
        try {
            return Long.parseLong(user.getName());
        } catch (NumberFormatException exception) {
            throw new ApiException(HttpStatus.FORBIDDEN,
                    ApiResponseEnum.UNAUTHORIZED, "Cannot identify doctor");
        }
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

    private List<PrescriptionItemRequestDto> validateItems(List<PrescriptionItemRequestDto> items) {
        if (items == null || items.isEmpty()) {
            throw new ApiException(HttpStatus.BAD_REQUEST,
                    ApiResponseEnum.NOT_ENOUGH_PARAMETER, "Medicines list cannot be empty");
        }
        for (PrescriptionItemRequestDto item : items) {
            if (item == null || isBlank(item.getMedicineName())) {
                throw new ApiException(HttpStatus.BAD_REQUEST,
                        ApiResponseEnum.NOT_ENOUGH_PARAMETER, "Medicine name is required");
            }
        }
        return items;
    }

    private String buildDosage(PrescriptionItemRequestDto item) {
        List<String> parts = new ArrayList<>();
        if (!isBlank(item.getDosage())) {
            parts.add(item.getDosage().trim());
        }
        if (!isBlank(item.getFrequency())) {
            parts.add(item.getFrequency().trim());
        }
        return parts.isEmpty() ? "Theo chỉ định" : String.join(", ", parts);
    }

    private String buildNote(CreatePrescriptionRequestDto request, List<PrescriptionItemRequestDto> items) {
        StringBuilder note = new StringBuilder();
        if (!isBlank(request.getNote())) {
            note.append(request.getNote().trim());
        }
        for (PrescriptionItemRequestDto item : items) {
            if (!isBlank(item.getInstruction())) {
                if (!note.isEmpty()) {
                    note.append('\n');
                }
                note.append(item.getMedicineName().trim()).append(": ").append(item.getInstruction().trim());
            }
        }
        return note.isEmpty() ? null : note.toString();
    }

    private boolean isBlank(String value) {
        return value == null || value.trim().isEmpty();
    }
}
