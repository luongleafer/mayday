package mayday.services;

import lombok.RequiredArgsConstructor;
import mayday.dto.requests.CreatePatientRequestDto;
import mayday.dto.requests.EditProfileRequest;
import mayday.dto.responses.CreatePatientResponseDto;
import mayday.dto.PatientItemDto;
import mayday.dto.responses.ApiResponseEnum;
import mayday.dto.responses.PatientProfileResponse;
import mayday.dto.responses.PatientSearchResponseDto;
import mayday.entities.nguoi.*;
import mayday.exceptions.api.InvalidRequestException;
import mayday.exceptions.api.NotFoundException;
import mayday.repositories.*;
import mayday.services.notifications.BusinessNotificationService;
import mayday.utils.TextUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Sort;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.repository.query.Param;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;

@Service
@RequiredArgsConstructor
@PreAuthorize("hasAnyRole('admin', 'doctor')")
public class BenhNhanService {
    private final NguoiRepository nguoiRepository;
    private final BenhNhanRepository benhNhanRepository;
    private final TaiKhoanRepository taiKhoanRepository;
    private final VaiTroRepository vaiTroRepository;
    private final HoSoBenhAnRepository hoSoBenhAnRepository;

    @Autowired(required = false)
    private BusinessNotificationService businessNotificationService;

    @Transactional(readOnly = true)
    public PatientSearchResponseDto searchPatients(
            String keyword,
            Gender gender,
            Integer minYear,
            Integer maxYear,
            int page,
            int limit,
            String sortBy,
            String sortDir
    ) {
        if (minYear != null && maxYear == null) {
            maxYear = minYear;
        } else if (maxYear != null && minYear == null) {
            minYear = maxYear;
        }
        String searchKeyword = (keyword != null && !keyword.trim().isEmpty()) ? keyword.trim() : null;
        int pageIndex = Math.max(0, page - 1);
        int pageSize = limit > 0 ? limit : 20;
        if (sortBy != null && !List.of("full_name", "phone", "user_id").contains(sortBy)
                || !List.of("asc", "desc").contains(sortDir)) {
            throw new InvalidRequestException("Invalid patient sort");
        }
        // Use the same Vietnamese ordering for explicit sorts with or without a query.
        // Database collation can otherwise disagree with PatientSearch's ordering.
        if (searchKeyword != null || sortBy != null) {
            var matches = PatientSearch.ranked(benhNhanRepository.searchCandidates(gender, minYear, maxYear),
                    searchKeyword, sortBy, "desc".equals(sortDir));
            int start = (int) Math.min((long) pageIndex * pageSize, matches.size());
            int end = (int) Math.min((long) start + pageSize, matches.size());
            return searchResponse(matches.subList(start, end), matches.size());
        }
        Sort sort = Sort.by("maBenhNhan");
        Pageable pageable = PageRequest.of(pageIndex, pageSize, sort);

        Page<BenhNhan> benhNhanPage = benhNhanRepository.timKiemBenhNhan(
                searchKeyword,
                gender,
                minYear,
                maxYear,
                pageable
        );

        List<PatientItemDto> danhSachDto = new ArrayList<>();
        List<BenhNhan> danhSachEntity = benhNhanPage.getContent();

        for (BenhNhan bn : danhSachEntity) {
            Nguoi ng = bn.getNguoi();

            Integer namSinh = null;
            if (ng.getNgaySinh() != null) {
                namSinh = ng.getNgaySinh().getYear();
            }

            PatientItemDto dto = new PatientItemDto();
            dto.setUserId(bn.getMaBenhNhan());
            dto.setFullName(ng.getHoTen());
            dto.setPhone(ng.getSoDienThoai());
            dto.setGender(ng.getGioiTinh());
            dto.setYearOfBirth(namSinh);
            dto.setProvince(ng.getDiaChiTinhTp());
            dto.setWard(ng.getDiaChiXaPhuong());
            dto.setAddressDetail(ng.getDiaChiSoNhaThonPho());
            dto.setHisCode(bn.getMaHis());
            dto.setOccupation(bn.getNgheNghiep());
            dto.setEthnic(bn.getDanToc());
            dto.setInsuranceCardNumber(bn.getBhytSoThe());
            dto.setInsuranceExpireDate(bn.getBhytGiaTriDen());
            dto.setGuardianInfo(bn.getNguoiNhaHoTenDiaChi());
            dto.setGuardianPhone(bn.getNguoiNhaSoDienThoai());

            danhSachDto.add(dto);
        }

        return searchResponse(danhSachDto, benhNhanPage.getTotalElements());
    }

    private PatientSearchResponseDto searchResponse(List<PatientItemDto> items, long total) {
        PatientSearchResponseDto response = new PatientSearchResponseDto();
        response.setCode(ApiResponseEnum.OK.getCodeAsString());
        response.setMessage(ApiResponseEnum.OK.getMessage());
        response.setData(items);
        response.setTotalRecords(String.valueOf(total));

        return response;
    }

    @Transactional
    public CreatePatientResponseDto createPatient(CreatePatientRequestDto req) {
        // 1. Kiểm tra số điện thoại đã tồn tại
        if (taiKhoanRepository.existsByTenDangNhap(req.getPhone())) {
            return CreatePatientResponseDto.builder()
                    .code(ApiResponseEnum.USER_EXISTED.getCodeAsString())
                    .message(ApiResponseEnum.USER_EXISTED.getMessage())
                    .data(null)
                    .build();
        }

        // 2. Lưu thông tin bảng 'nguoi'
        Nguoi nguoi = new Nguoi();
        nguoi.setHoTen(req.getFullName());
        nguoi.setNgaySinh(req.getDateOfBirth());
        nguoi.setGioiTinh(req.getGender());
        nguoi.setSoDienThoai(req.getPhone());
        nguoi.setDiaChiTinhTp(req.getProvince());
        nguoi.setDiaChiXaPhuong(req.getWard());
        nguoi.setDiaChiSoNhaThonPho(req.getAddressDetail());

        Nguoi nguoiDaLuu = nguoiRepository.save(nguoi);

        // 3. Lưu thông tin bảng 'benhnhan'
        BenhNhan benhnhan = new BenhNhan();
        benhnhan.setNguoi(nguoiDaLuu); // @MapsId tự gán ma_benh_nhan = ma_nguoi
        benhnhan.setMaHis(req.getHisCode());
        benhnhan.setNgheNghiep(req.getOccupation());
        benhnhan.setDanToc(req.getEthnic());
        benhnhan.setBhytSoThe(req.getInsuranceCardNumber());
        benhnhan.setBhytGiaTriDen(req.getInsuranceExpireDate());
        benhnhan.setNguoiNhaHoTenDiaChi(req.getGuardianInfo());
        benhnhan.setNguoiNhaSoDienThoai(req.getGuardianPhone());

        BenhNhan benhnhanDaLuu = benhNhanRepository.save(benhnhan);

        // 4. Lấy vai trò Bệnh nhân (đưa ra ngoài để lấy roleId cho response)
        VaiTro vaiTroBenhNhan = vaiTroRepository.findByTenVaiTro("BENH_NHAN")
                .orElseGet(() -> {
                    VaiTro role = new VaiTro();
                    role.setTenVaiTro("BENH_NHAN");
                    role.setTenHienThi("Bệnh nhân");
                    return vaiTroRepository.save(role);
                });

        // 5. Lưu tài khoản nếu có mật khẩu khởi tạo[cite: 2]
        TaiKhoan taikhoanDaLuu = null;
        if (req.getPassword() != null && !req.getPassword().isBlank()) {
            TaiKhoan taikhoan = new TaiKhoan();
            taikhoan.setNguoi(nguoiDaLuu);
            taikhoan.setVaiTro(vaiTroBenhNhan);
            taikhoan.setTenDangNhap(req.getPhone());
            taikhoan.setMatKhauMaHoa(req.getPassword());
            taikhoan.setTrangThaiHoatDong(true);

            taikhoanDaLuu = taiKhoanRepository.save(taikhoan);
            if (businessNotificationService != null && taikhoanDaLuu != null) {
                businessNotificationService.onDoctorCreatedPatientAccount(
                        taikhoanDaLuu.getMaTaiKhoan(), req.getPhone());
            }
        }

        // 6. Đóng gói dữ liệu trả về
        CreatePatientResponseDto.PatientData data = CreatePatientResponseDto.PatientData.builder()
                .userId(benhnhanDaLuu.getMaBenhNhan())
                .roleId(vaiTroBenhNhan != null ? vaiTroBenhNhan.getMaVaiTro() : null)
                .fullName(nguoiDaLuu.getHoTen())
                .dateOfBirth(nguoiDaLuu.getNgaySinh())
                .gender(nguoiDaLuu.getGioiTinh())
                .phone(nguoiDaLuu.getSoDienThoai())
                .province(nguoiDaLuu.getDiaChiTinhTp())
                .ward(nguoiDaLuu.getDiaChiXaPhuong())
                .addressDetail(nguoiDaLuu.getDiaChiSoNhaThonPho())
                .hisCode(benhnhanDaLuu.getMaHis())
                .occupation(benhnhanDaLuu.getNgheNghiep())
                .ethnic(benhnhanDaLuu.getDanToc())
                .insuranceCardNumber(benhnhanDaLuu.getBhytSoThe())
                .insuranceExpireDate(benhnhanDaLuu.getBhytGiaTriDen())
                .guardianInfo(benhnhanDaLuu.getNguoiNhaHoTenDiaChi())
                .guardianPhone(benhnhanDaLuu.getNguoiNhaSoDienThoai())
                .createdAt(taikhoanDaLuu != null ? taikhoanDaLuu.getThoiDiemTao() : null)
                .build();

        return CreatePatientResponseDto.builder()
                .code(ApiResponseEnum.OK.getCodeAsString())
                .message(ApiResponseEnum.OK.getMessage())
                .data(data)
                .build();
    }

    //    @Transactional
    @PreAuthorize("hasAnyRole('admin', 'doctor', 'patient') ")
    public PatientProfileResponse getPatientProfile(Long patientId) {
//        TaiKhoan account = taiKhoanRepository.findById(patientId)
//                .orElseThrow(() ->
//                                     new NotFoundException("account", patientId)
//                );
        BenhNhan patient = benhNhanRepository.loadPatient(patientId).orElseThrow(
                () -> new NotFoundException("patient", patientId)
        );
        PatientProfileResponse profile = new PatientProfileResponse(patient);
        profile.setFirstVisit(hoSoBenhAnRepository.firstRecordById(patientId).map(OffsetDateTime::toString).orElse(null));
        return profile;
    }

    @Transactional
    @PreAuthorize("hasAnyRole('admin', 'doctor') or (hasRole('patient') and authentication.name == #pId.toString())")
    public PatientProfileResponse editPatientProfile(@Param("pId") Long patientId, EditProfileRequest editProfileRequest) {
        if (TextUtils.validString(editProfileRequest.workPlace())) {
            throw new InvalidRequestException("Updating work_place is not supported");
        }
        BenhNhan patient = benhNhanRepository.findById(patientId).orElseThrow(
                () -> new NotFoundException("patient", patientId)
        );
        Nguoi person = patient.getNguoi();
        if (TextUtils.validString(editProfileRequest.fullName())) {
            person.setHoTen(editProfileRequest.fullName().strip());
        }
        if (editProfileRequest.gender() != null) {
            try {
                person.setGioiTinh(Gender.valueOf(editProfileRequest.gender()));
            } catch (IllegalArgumentException _) {
                throw new InvalidRequestException("Invalid gender");
            }
        }
        Integer birthYear = editProfileRequest.yearOfBirth();
        LocalDate dateOfBirth = editProfileRequest.dateOfBirth();
        LocalDate today = LocalDate.now();
        if (birthYear != null) {
            if (birthYear < 1 || birthYear > today.getYear()) {
                throw new InvalidRequestException("Invalid year of birth");
            }
            if (dateOfBirth == null) {
                if (person.getNgaySinh() == null) {
                    throw new InvalidRequestException("date_of_birth is required when the profile has no birth date");
                }
                dateOfBirth = person.getNgaySinh().withYear(birthYear);
            } else if (dateOfBirth.getYear() != birthYear) {
                throw new InvalidRequestException("year_of_birth must match date_of_birth");
            }
        }
        if (dateOfBirth != null) {
            if (dateOfBirth.getYear() < 1 || dateOfBirth.isAfter(today)) {
                throw new InvalidRequestException("Invalid date of birth");
            }
            person.setNgaySinh(dateOfBirth);
        }
        if (TextUtils.validString(editProfileRequest.career())) {
            patient.setNgheNghiep(editProfileRequest.career().strip());
        }
        if (TextUtils.validString(editProfileRequest.ethnic())) {
            patient.setDanToc(editProfileRequest.ethnic().strip());
        }
        if (TextUtils.validString(editProfileRequest.hamletAddress())) {
            person.setDiaChiSoNhaThonPho(editProfileRequest.hamletAddress().strip());
        }
        if (TextUtils.validString(editProfileRequest.communeAddress())) {
            person.setDiaChiXaPhuong(editProfileRequest.communeAddress().strip());
        }
        if (TextUtils.validString(editProfileRequest.cityAddress())) {
            person.setDiaChiTinhTp(editProfileRequest.cityAddress().strip());
        }
        if (TextUtils.validString(editProfileRequest.healthInsuranceNumber()) && TextUtils.validInsuranceNumber(editProfileRequest.healthInsuranceNumber().strip())) {
            patient.setBhytSoThe(editProfileRequest.healthInsuranceNumber());
        }
        if (TextUtils.validString(editProfileRequest.healthInsuranceValidate())) {
            try {
                patient.setBhytGiaTriDen(LocalDate.parse(editProfileRequest.healthInsuranceValidate().strip()));
            } catch (DateTimeParseException _) {
                throw new InvalidRequestException("Invalid health insurance validate date");
            }
        }
        if (TextUtils.validString(editProfileRequest.nextOfKinName())) {
            patient.setNguoiNhaHoTenDiaChi(editProfileRequest.nextOfKinName().strip());
        }
        if (
                TextUtils.validString(editProfileRequest.nextOfKinPhone())
        ) {

            if (!TextUtils.validPhoneNumber(editProfileRequest.nextOfKinPhone().strip()))
                throw new InvalidRequestException("Invalid next kin phone number");
            patient.setNguoiNhaSoDienThoai(editProfileRequest.nextOfKinPhone().strip());
        }
        boolean insuranceUpdated = TextUtils.validString(editProfileRequest.healthInsuranceNumber())
                || TextUtils.validString(editProfileRequest.healthInsuranceValidate());
        nguoiRepository.save(person);
        benhNhanRepository.save(patient);
        if (businessNotificationService != null) {
            businessNotificationService.onPatientProfileUpdated(patientId, insuranceUpdated);
        }
        return getPatientProfile(patientId);
    }
}
