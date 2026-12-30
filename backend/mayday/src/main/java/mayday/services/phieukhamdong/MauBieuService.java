package mayday.services.phieukhamdong;

import jakarta.persistence.criteria.Predicate;
import mayday.annotations.SetDoctor;
import mayday.dto.requests.CreateNewVersionRequest;
import mayday.dto.requests.CreateTemplateRequest;
import mayday.dto.requests.EditTemplateRequest;
import mayday.dto.responses.CreateTemplateResponse;
import mayday.dto.responses.EditTemplateResponse;
import mayday.dto.responses.TemplateDTO;
import mayday.dto.responses.TemplateDetailResponse;
import mayday.dto.responses.TemplateListResponse;
import mayday.dto.responses.TemplateVersionInfoResponse;
import mayday.entities.bieumaukham.CauHoi;
import mayday.entities.bieumaukham.LuaChon;
import mayday.entities.bieumaukham.MauBieu;
import mayday.entities.bieumaukham.PhamViChiaSeType;
import mayday.entities.bieumaukham.PhanMau;
import mayday.entities.bieumaukham.TrangThaiMauType;
import mayday.dto.responses.ApiResponseEnum;
import mayday.exceptions.api.ApiException;
import mayday.exceptions.api.InvalidParameterValueException;
import mayday.exceptions.api.NotAccessException;
import mayday.exceptions.api.NotFoundException;
import mayday.exceptions.api.UserExistsException;
import mayday.repositories.CauHoiRepository;
import mayday.repositories.DanhMucLoaiMauRepository;
import mayday.repositories.HoSoBenhAnRepository;
import mayday.repositories.LuaChonRepository;
import mayday.repositories.MauBieuRepository;
import mayday.repositories.NhanVienRepository;
import mayday.repositories.PhanMauRepository;
import mayday.services.hosobenhan.PreVisitFormService;
import mayday.services.notifications.BusinessNotificationService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

@Service
public class MauBieuService {

    private final MauBieuRepository mauBieuRepository;
    private final HoSoBenhAnRepository hoSoBenhAnRepository;
    private final DanhMucLoaiMauRepository danhMucLoaiMauRepository;
    private final PreVisitFormService preVisitFormService;
    private final NhanVienRepository nhanVienRepository;
    private final PhanMauRepository phanMauRepository;
    private final CauHoiRepository cauHoiRepository;
    private final LuaChonRepository luaChonRepository;
    private final JdbcTemplate jdbcTemplate;

    @Autowired(required = false)
    private BusinessNotificationService businessNotificationService;

    private final String DEFAULT_TEMPLATE_NAME = "BENH_AN";

    public MauBieuService(MauBieuRepository mauBieuRepository, HoSoBenhAnRepository hoSoBenhAnRepository,
                          DanhMucLoaiMauRepository danhMucLoaiMauRepository, PreVisitFormService preVisitFormService,
                          NhanVienRepository nhanVienRepository, PhanMauRepository phanMauRepository,
                          CauHoiRepository cauHoiRepository, LuaChonRepository luaChonRepository,
                          JdbcTemplate jdbcTemplate) {
        this.mauBieuRepository = mauBieuRepository;
        this.hoSoBenhAnRepository = hoSoBenhAnRepository;
        this.danhMucLoaiMauRepository = danhMucLoaiMauRepository;
        this.preVisitFormService = preVisitFormService;
        this.nhanVienRepository = nhanVienRepository;
        this.phanMauRepository = phanMauRepository;
        this.cauHoiRepository = cauHoiRepository;
        this.luaChonRepository = luaChonRepository;
        this.jdbcTemplate = jdbcTemplate;
    }

    public TemplateListResponse getAllTemplates(Pageable page, String isActive) {
        return getAllTemplates(page, isActive, null, false, null, true);
    }

    public TemplateListResponse getAllTemplates(Pageable page, String isActive, String phamViChiaSe) {
        return getAllTemplates(page, isActive, phamViChiaSe, false, null, true);
    }

    public TemplateListResponse getAllTemplates(
            Pageable page,
            String isActive,
            String phamViChiaSe,
            boolean usableOnly,
            Long viewerId
    ) {
        return getAllTemplates(page, isActive, phamViChiaSe, usableOnly, viewerId, true);
    }

    public TemplateListResponse getAllTemplates(
            Pageable page,
            String isActive,
            String phamViChiaSe,
            boolean usableOnly,
            Long viewerId,
            boolean isAdmin
    ) {
        Pageable sortedPage = page.getSort().isUnsorted()
                ? PageRequest.of(
                        page.getPageNumber(),
                        page.getPageSize(),
                        Sort.by(Sort.Order.desc("thoiDiemTao"), Sort.Order.desc("maMau"))
                )
                : page;
        TrangThaiMauType status = null;
        if (isActive != null && !isActive.isBlank()) {
            try {
                status = TrangThaiMauType.valueOf(isActive.trim());
            } catch (IllegalArgumentException e) {
                throw new InvalidParameterValueException(
                        "Trạng thái lọc mẫu phiếu không hợp lệ (chỉ nhận NHAP, DANG_DUNG hoặc NGUNG_DUNG)."
                );
            }
        }
        PhamViChiaSeType shareScope = null;
        if (phamViChiaSe != null && !phamViChiaSe.isBlank()) {
            try {
                shareScope = PhamViChiaSeType.valueOf(phamViChiaSe.trim().toUpperCase(Locale.ROOT));
            } catch (IllegalArgumentException e) {
                throw new InvalidParameterValueException(
                        "Chế độ lọc mẫu phiếu không hợp lệ (chỉ nhận RIENG_TU hoặc CONG_KHAI)."
                );
            }
        }

        org.springframework.data.domain.Page<MauBieu> result;
        if (shareScope == null && !usableOnly && isAdmin) {
            result = status != null
                    ? mauBieuRepository.findMauBieuByTrangThai(status, sortedPage)
                    : mauBieuRepository.findAll(sortedPage);
        } else {
            final TrangThaiMauType finalStatus = status;
            final PhamViChiaSeType finalShareScope = shareScope;
            final boolean filterUsable = usableOnly;
            final Long currentViewerId = viewerId;
            final boolean restrictToPublicOrOwned = !isAdmin;
            Specification<MauBieu> spec = (root, query, cb) -> {
                List<Predicate> predicates = new ArrayList<>();
                Predicate publicPredicate = cb.or(
                        cb.equal(root.get("phamViChiaSe"), PhamViChiaSeType.CONG_KHAI),
                        cb.and(
                                cb.isNull(root.get("phamViChiaSe")),
                                cb.or(cb.isNull(root.get("loaiMau")), cb.notEqual(root.get("loaiMau"), DEFAULT_TEMPLATE_NAME))
                        )
                );
                if (finalStatus != null) {
                    predicates.add(cb.equal(root.get("trangThai"), finalStatus));
                }
                if (filterUsable) {
                    predicates.add(cb.equal(root.get("loaiMau"), DEFAULT_TEMPLATE_NAME));
                    if (currentViewerId != null) {
                        predicates.add(cb.or(
                                cb.equal(root.get("phamViChiaSe"), PhamViChiaSeType.CONG_KHAI),
                                cb.equal(root.get("maNguoiTao"), currentViewerId)
                        ));
                    } else {
                        predicates.add(cb.equal(root.get("phamViChiaSe"), PhamViChiaSeType.CONG_KHAI));
                    }
                } else if (restrictToPublicOrOwned) {
                    if (currentViewerId != null) {
                        predicates.add(cb.or(
                                publicPredicate,
                                cb.equal(root.get("maNguoiTao"), currentViewerId)
                        ));
                    } else {
                        predicates.add(publicPredicate);
                    }
                }
                if (finalShareScope != null) {
                    if (finalShareScope == PhamViChiaSeType.CONG_KHAI) {
                        predicates.add(publicPredicate);
                    } else {
                        predicates.add(cb.or(
                                cb.equal(root.get("phamViChiaSe"), PhamViChiaSeType.RIENG_TU),
                                cb.and(
                                        cb.isNull(root.get("phamViChiaSe")),
                                        cb.equal(root.get("loaiMau"), DEFAULT_TEMPLATE_NAME)
                                )
                        ));
                    }
                }
                return cb.and(predicates.toArray(Predicate[]::new));
            };
            result = mauBieuRepository.findAll(spec, sortedPage);
        }
        List<TemplateDTO> items = result.getContent().stream().map(TemplateDTO::new).toList();
        return new TemplateListResponse(items, result.getTotalElements());
    }

    @Transactional(readOnly = true)
    public TemplateDetailResponse getTemplateDetail(Long id, Authentication viewer) {
        MauBieu template = mauBieuRepository.findById(id)
                .orElseThrow(() -> new NotFoundException("template", id));
        boolean patient = viewer.getAuthorities().stream()
                .anyMatch(role -> "ROLE_PATIENT".equalsIgnoreCase(role.getAuthority()));
        if (patient) {
            if (!PreVisitFormService.FORM_TYPE.equals(template.getLoaiMau())
                    || template.getTrangThai() != TrangThaiMauType.DANG_DUNG
                    && !preVisitFormService.patientHasTemplate(Long.parseLong(viewer.getName()), id)) {
                throw new AccessDeniedException("Cannot access this template");
            }
        }
        return new TemplateDetailResponse(template, patient);
    }

    @PreAuthorize("hasAnyRole('admin', 'doctor')")
    @Transactional
    @SetDoctor
    public CreateTemplateResponse createTemplate(CreateTemplateRequest request, Long doctorId) {
        return createTemplate(request, doctorId, false);
    }

    @PreAuthorize("hasAnyRole('admin', 'doctor')")
    @Transactional
    @SetDoctor
    public CreateTemplateResponse createTemplate(CreateTemplateRequest request, Long doctorId, boolean isAdmin) {
        nhanVienRepository.setSessionDoctor(doctorId);
        String code = request.codeTemplate().trim().toUpperCase(Locale.ROOT);
        if (!code.matches("^[A-Z0-9_]+$")) {
            throw new ApiException(
                    HttpStatus.BAD_REQUEST,
                    ApiResponseEnum.INVALID_PARAMETER_VALUE,
                    "Mã mẫu chỉ được chứa chữ in hoa (A-Z), số (0-9) và dấu gạch dưới (_)."
            );
        }
        int version;
        try {
            String rawVersion = request.version();
            version = (rawVersion == null || rawVersion.isBlank()) ? 1 : Integer.parseInt(rawVersion.trim());
        } catch (NumberFormatException ex) {
            throw new InvalidParameterValueException("Phiên bản mẫu phải là số nguyên dương (từ 1 trở lên).");
        }
        if (version < 1) {
            throw new InvalidParameterValueException("Phiên bản mẫu phải là số nguyên dương (từ 1 trở lên).");
        }
        if (mauBieuRepository.existsMauBieuByMaCodeAndPhienBan(code, version)) {
            throw new UserExistsException();
        }
        var catalog = danhMucLoaiMauRepository.findById(DEFAULT_TEMPLATE_NAME)
                .orElseThrow(() -> new NotFoundException("Template catalog", DEFAULT_TEMPLATE_NAME));
        var defaultShareScope = isAdmin ? PhamViChiaSeType.CONG_KHAI : PhamViChiaSeType.RIENG_TU;
        var template = MauBieu.fromRequest(request, doctorId, defaultShareScope);
        if ("BENH_AN".equals(DEFAULT_TEMPLATE_NAME) && template.getTrangThai() != TrangThaiMauType.NHAP) {
            throw new ApiException(
                    HttpStatus.BAD_REQUEST,
                    ApiResponseEnum.INVALID_PARAMETER_VALUE,
                    "Mẫu bệnh án mới tạo phải ở trạng thái Bản nháp."
            );
        }
        template.setLoaiMauTheoDanhMuc(catalog);
        var newTemplate = mauBieuRepository.save(template);
        return new CreateTemplateResponse(newTemplate);
    }

    @PreAuthorize("hasAnyRole('admin', 'doctor')")
    @Transactional
    @SetDoctor
    public EditTemplateResponse editTemplate(Long id, EditTemplateRequest request, Long doctorId) {
        return editTemplate(id, request, doctorId, false);
    }

    @PreAuthorize("hasAnyRole('admin', 'doctor')")
    @Transactional
    @SetDoctor
    public EditTemplateResponse editTemplate(Long id, EditTemplateRequest request, Long doctorId, boolean isAdmin) {
        nhanVienRepository.setSessionDoctor(doctorId);
        MauBieu template = mauBieuRepository.findById(id)
                .orElseThrow(() -> new NotFoundException("template", id));

        boolean isCustomRecordTemplate = "BENH_AN".equals(template.getLoaiMau());
        if (!isCustomRecordTemplate && !isAdmin) {
            throw new ApiException(
                    HttpStatus.FORBIDDEN,
                    ApiResponseEnum.UNAUTHORIZED,
                    "Chỉ quản trị viên mới có quyền quản lý mẫu dùng chung hệ thống."
            );
        }
        if (isCustomRecordTemplate
                && template.getMaNguoiTao() != null
                && !template.getMaNguoiTao().equals(doctorId)) {
            throw new ApiException(
                    HttpStatus.FORBIDDEN,
                    ApiResponseEnum.UNAUTHORIZED,
                    "Chỉ tác giả của mẫu phiếu mới có quyền chỉnh sửa hoặc ngừng dùng."
            );
        }

        boolean editingContent = false;
        String requestedCode = request.codeTemplate() == null ? null : request.codeTemplate().trim().toUpperCase(Locale.ROOT);
        boolean codeChanged = requestedCode != null && !requestedCode.isBlank() && !requestedCode.equals(template.getMaCode());
        boolean nameChanged = request.name() != null && !request.name().isBlank() && !request.name().trim().equals(template.getTenMau());
        boolean descriptionChanged = request.description() != null
                && !request.description().trim().equals(template.getMoTa() == null ? "" : template.getMoTa().trim());
        boolean versionChanged = request.version() != null && !request.version().equals(template.getPhienBan());

        PhamViChiaSeType requestedShareScope = null;
        if (request.phamViChiaSe() != null && !request.phamViChiaSe().isBlank()) {
            try {
                requestedShareScope = PhamViChiaSeType.valueOf(
                        request.phamViChiaSe().trim().toUpperCase(Locale.ROOT)
                );
            } catch (IllegalArgumentException _) {
                throw new InvalidParameterValueException(
                        "Chế độ chia sẻ mẫu chỉ nhận RIENG_TU hoặc CONG_KHAI."
                );
            }
        }
        PhamViChiaSeType currentShareScope = template.getPhamViChiaSe() != null
                ? template.getPhamViChiaSe()
                : (isCustomRecordTemplate ? PhamViChiaSeType.RIENG_TU : PhamViChiaSeType.CONG_KHAI);
        boolean shareScopeChanged = requestedShareScope != null && requestedShareScope != currentShareScope;

        if (shareScopeChanged && !isCustomRecordTemplate && !isAdmin) {
            throw new ApiException(
                    HttpStatus.FORBIDDEN,
                    ApiResponseEnum.UNAUTHORIZED,
                    "Chỉ quản trị viên mới có quyền thay đổi chế độ của mẫu dùng chung hệ thống."
            );
        }

        editingContent = codeChanged || nameChanged || descriptionChanged || versionChanged;
        if (editingContent && template.getTrangThai() != TrangThaiMauType.NHAP) {
            throw new InvalidParameterValueException(
                    "Mẫu đã phát hành hoặc ngừng dùng, không thể sửa thông tin; hãy tạo phiên bản mới."
            );
        }
        if (shareScopeChanged
                && template.getTrangThai() != TrangThaiMauType.NHAP
                && template.getTrangThai() != TrangThaiMauType.DANG_DUNG) {
            throw new InvalidParameterValueException(
                    "Không thể đổi chế độ khi mẫu đã ngừng dùng; hãy tạo phiên bản mới."
            );
        }

        boolean isDraftVersionOne = template.getTrangThai() == TrangThaiMauType.NHAP
                && template.getPhienBan() != null
                && template.getPhienBan() == 1;
        if ((codeChanged || nameChanged) && !isDraftVersionOne) {
            throw new InvalidParameterValueException(
                    "Chỉ được sửa mã định danh và tên ở bản nháp phiên bản 1."
            );
        }

        if (codeChanged) {
            if (!requestedCode.matches("^[A-Z0-9_]+$")) {
                throw new InvalidParameterValueException(
                        "Mã mẫu chỉ được chứa chữ in hoa (A-Z), số (0-9) và dấu gạch dưới (_)."
                );
            }
            if (mauBieuRepository.findMauBieuByMaCode(template.getMaCode()).size() > 1) {
                throw new InvalidParameterValueException(
                        "Mẫu này đã có phiên bản khác, không thể đổi mã định danh."
                );
            }
            if (mauBieuRepository.existsMauBieuByMaCodeAndPhienBan(requestedCode, template.getPhienBan())) {
                throw new UserExistsException();
            }
            template.setMaCode(requestedCode);
        }
        if (nameChanged) {
            template.setTenMau(request.name().trim());
        }
        if (descriptionChanged) {
            template.setMoTa(request.description().trim());
        }
        if (versionChanged) {
            template.setPhienBan(request.version());
        }
        if (shareScopeChanged) {
            template.setPhamViChiaSe(requestedShareScope);
        }
        TrangThaiMauType previousStatus = template.getTrangThai();
        if (request.isActive() != null) {
            if (request.isActive().equals("0")) {
                if (template.getTrangThai() == TrangThaiMauType.NHAP) {
                    throw new InvalidParameterValueException(
                            "Bản nháp chưa phát hành không thể chuyển sang Ngừng dùng; bạn có thể xóa bản nháp này."
                    );
                }
                template.setTrangThai(TrangThaiMauType.NGUNG_DUNG);
            } else if (request.isActive().equals("1")) {
                if (template.getTrangThai() != TrangThaiMauType.NHAP) {
                    throw new InvalidParameterValueException(
                            "Không thể đưa mẫu đã phát hành về Bản nháp; hãy tạo phiên bản mới."
                    );
                }
                template.setTrangThai(TrangThaiMauType.NHAP);
            } else {
                throw new InvalidParameterValueException(
                        "Giá trị trạng thái cập nhật không hợp lệ (chỉ nhận '0' hoặc '1')."
                );
            }
        }
        mauBieuRepository.save(template);
        if (businessNotificationService != null
                && previousStatus == TrangThaiMauType.DANG_DUNG
                && template.getTrangThai() == TrangThaiMauType.NGUNG_DUNG) {
            boolean isPublic = template.getPhamViChiaSe() != PhamViChiaSeType.RIENG_TU;
            businessNotificationService.onTemplateDeactivated(
                    template.getMaMau(), template.getTenMau(), isPublic, template.getMaNguoiTao());
        }
        return new EditTemplateResponse(template);
    }

    @PreAuthorize("hasAnyRole('admin', 'doctor')")
    @Transactional
    @SetDoctor
    public void deleteTemplate(Long templateId, Long doctorId) {
        deleteTemplate(templateId, doctorId, false);
    }

    @PreAuthorize("hasAnyRole('admin', 'doctor')")
    @Transactional
    @SetDoctor
    public void deleteTemplate(Long templateId, Long doctorId, boolean isAdmin) {
        nhanVienRepository.setSessionDoctor(doctorId);
        MauBieu template = mauBieuRepository.findById(templateId)
                .orElseThrow(() -> new NotFoundException("template", templateId));
        if (!"BENH_AN".equals(template.getLoaiMau()) && !isAdmin) {
            throw new ApiException(
                    HttpStatus.FORBIDDEN,
                    ApiResponseEnum.UNAUTHORIZED,
                    "Chỉ quản trị viên mới có quyền xóa mẫu dùng chung hệ thống."
            );
        }
        if ("BENH_AN".equals(template.getLoaiMau())
                && template.getMaNguoiTao() != null
                && !template.getMaNguoiTao().equals(doctorId)) {
            throw new ApiException(
                    HttpStatus.FORBIDDEN,
                    ApiResponseEnum.UNAUTHORIZED,
                    "Chỉ tác giả của mẫu phiếu mới có quyền xóa."
            );
        }
        if (template.getTrangThai() != TrangThaiMauType.NHAP) {
            throw new InvalidParameterValueException(
                    "Mẫu đã phát hành hoặc ngừng dùng không thể xóa; chỉ có thể ngừng dùng."
            );
        }
        if (hoSoBenhAnRepository.existsHoSoBenhAnByMaMauBanDau(templateId))
            throw new NotAccessException("Mẫu phiếu đang được liên kết với bệnh án nên không thể xóa.");
        mauBieuRepository.deleteById(templateId);
    }

    @PreAuthorize("hasAnyRole('admin', 'doctor')")
    @SetDoctor
    @Transactional
    public void publishTemplate(Long templateId, Long doctorId) {
        publishTemplate(templateId, doctorId, false);
    }

    @PreAuthorize("hasAnyRole('admin', 'doctor')")
    @SetDoctor
    @Transactional
    public void publishTemplate(Long templateId, Long doctorId, boolean isAdmin) {
        nhanVienRepository.setSessionDoctor(doctorId);
        MauBieu template = mauBieuRepository.findById(templateId)
                .orElseThrow(() -> new NotFoundException("template", templateId));

        if (!"BENH_AN".equals(template.getLoaiMau()) && !isAdmin) {
            throw new ApiException(
                    HttpStatus.FORBIDDEN,
                    ApiResponseEnum.UNAUTHORIZED,
                    "Chỉ quản trị viên mới có quyền phát hành mẫu dùng chung hệ thống."
            );
        }

        if (template.getTrangThai() != TrangThaiMauType.NHAP) {
            throw new ApiException(
                    HttpStatus.BAD_REQUEST,
                    ApiResponseEnum.INVALID_PARAMETER_VALUE,
                    "Chỉ có thể phát hành mẫu phiếu đang ở trạng thái Bản nháp."
            );
        }

        Long questionCount = jdbcTemplate.queryForObject(
                "SELECT count(*) FROM public.cauhoi WHERE ma_mau = ?",
                Long.class,
                templateId
        );
        if (questionCount == null || questionCount == 0L) {
            throw new ApiException(
                    HttpStatus.BAD_REQUEST,
                    ApiResponseEnum.INVALID_PARAMETER_VALUE,
                    "Mẫu phiếu cần có ít nhất một câu hỏi trước khi phát hành."
            );
        }

        if ("BENH_AN".equals(template.getLoaiMau())) {
            Long activeAuthorId = jdbcTemplate.queryForObject("SELECT public.fn_tac_gia_mau_hien_tai()", Long.class);
            if (activeAuthorId == null || !activeAuthorId.equals(template.getMaNguoiTao())) {
                throw new ApiException(
                        HttpStatus.FORBIDDEN,
                        ApiResponseEnum.UNAUTHORIZED,
                        "Chỉ tác giả của mẫu phiếu mới có quyền phát hành."
                );
            }
        }

        jdbcTemplate.query("SELECT public.fn_phat_hanh_mau(?)", rs -> null, templateId);
        if (businessNotificationService != null) {
            boolean isPublic = template.getPhamViChiaSe() != PhamViChiaSeType.RIENG_TU;
            businessNotificationService.onTemplatePublished(
                    templateId, template.getTenMau(), template.getLoaiMau(),
                    template.getPhienBan(), isPublic, template.getMaNguoiTao());
        }
    }

    @PreAuthorize("hasAnyRole('admin', 'doctor')")
    @SetDoctor
    @Transactional
    public CreateTemplateResponse createNewVersion(
            Long sourceId,
            CreateNewVersionRequest request,
            Long doctorId,
            boolean isAdmin
    ) {
        nhanVienRepository.setSessionDoctor(doctorId);
        MauBieu source = mauBieuRepository.findById(sourceId)
                .orElseThrow(() -> new NotFoundException("template", sourceId));
        if (!DEFAULT_TEMPLATE_NAME.equals(source.getLoaiMau())) {
            throw new InvalidParameterValueException(
                    "Chỉ hỗ trợ tạo phiên bản mới từ mẫu bệnh án tùy chỉnh."
            );
        }
        if (source.getMaNguoiTao() != null && !source.getMaNguoiTao().equals(doctorId)) {
            throw new ApiException(
                    HttpStatus.FORBIDDEN,
                    ApiResponseEnum.UNAUTHORIZED,
                    "Chỉ tác giả của mẫu phiếu mới có quyền tạo phiên bản mới."
            );
        }
        if (source.getTrangThai() == TrangThaiMauType.NHAP) {
            throw new InvalidParameterValueException(
                    "Mẫu này đang ở trạng thái Bản nháp, bạn có thể chỉnh sửa trực tiếp."
            );
        }

        List<MauBieu> existingVersions = mauBieuRepository.findMauBieuByMaCode(source.getMaCode());
        int latestVersion = existingVersions.stream()
                .map(MauBieu::getPhienBan)
                .filter(Objects::nonNull)
                .max(Integer::compareTo)
                .orElse(source.getPhienBan() != null ? source.getPhienBan() : 1);

        int targetVersion;
        if (request != null && request.version() != null && !request.version().isBlank()) {
            try {
                targetVersion = Integer.parseInt(request.version().trim());
            } catch (NumberFormatException ex) {
                throw new InvalidParameterValueException("Phiên bản mẫu phải là số nguyên dương (từ 1 trở lên).");
            }
            if (targetVersion < 1) {
                throw new InvalidParameterValueException("Phiên bản mẫu phải là số nguyên dương (từ 1 trở lên).");
            }
        } else {
            targetVersion = latestVersion + 1;
        }

        if (mauBieuRepository.existsMauBieuByMaCodeAndPhienBan(source.getMaCode(), targetVersion)) {
            throw new UserExistsException();
        }

        PhamViChiaSeType shareScope = source.getPhamViChiaSe() != null
                ? source.getPhamViChiaSe()
                : (isAdmin ? PhamViChiaSeType.CONG_KHAI : PhamViChiaSeType.RIENG_TU);
        if (request != null && request.phamViChiaSe() != null && !request.phamViChiaSe().isBlank()) {
            try {
                shareScope = PhamViChiaSeType.valueOf(request.phamViChiaSe().trim().toUpperCase(Locale.ROOT));
            } catch (IllegalArgumentException _) {
                throw new InvalidParameterValueException("Chế độ chia sẻ mẫu chỉ nhận RIENG_TU hoặc CONG_KHAI.");
            }
        }

        String description = (request != null && request.description() != null)
                ? request.description().trim()
                : source.getMoTa();

        MauBieu clonedTemplate = mauBieuRepository.saveAndFlush(
                MauBieu.newVersionFrom(source, targetVersion, description, shareScope, doctorId)
        );

        Map<Long, CauHoi> clonedQuestionByOldId = new HashMap<>();
        List<CauHoi> sourceQuestionsWithParent = new ArrayList<>();

        List<PhanMau> sourceSections = source.getSections() != null ? source.getSections() : List.of();
        for (PhanMau oldSection : sourceSections) {
            PhanMau newSection = new PhanMau();
            newSection.setTemplate(clonedTemplate);
            newSection.setTieuDe(oldSection.getTieuDe());
            newSection.setMoTa(oldSection.getMoTa());
            newSection.setThuTu(oldSection.getThuTu());
            newSection.setBatBuoc(oldSection.getBatBuoc());
            newSection.setNguoiTraLoi(oldSection.getNguoiTraLoi());
            PhanMau savedSection = phanMauRepository.saveAndFlush(newSection);

            List<CauHoi> oldQuestions = oldSection.getQuestions() != null ? oldSection.getQuestions() : List.of();
            for (CauHoi oldQuestion : oldQuestions) {
                CauHoi newQuestion = new CauHoi();
                newQuestion.setPhanMau(savedSection);
                newQuestion.setMaCode(oldQuestion.getMaCode());
                newQuestion.setNoiDung(oldQuestion.getNoiDung());
                newQuestion.setLoaiCauHoi(oldQuestion.getLoaiCauHoi());
                newQuestion.setBatBuoc(oldQuestion.getBatBuoc());
                newQuestion.setThuTu(oldQuestion.getThuTu());
                newQuestion.setDonVi(oldQuestion.getDonVi());
                newQuestion.setGiaTriNhoNhat(oldQuestion.getGiaTriNhoNhat());
                newQuestion.setGiaTriLonNhat(oldQuestion.getGiaTriLonNhat());
                CauHoi savedQuestion = cauHoiRepository.saveAndFlush(newQuestion);

                clonedQuestionByOldId.put(oldQuestion.getMaCauHoi(), savedQuestion);
                if (oldQuestion.getCauHoiCha() != null) {
                    sourceQuestionsWithParent.add(oldQuestion);
                }

                List<LuaChon> oldOptions = oldQuestion.getDanhSachLuaChon() != null
                        ? oldQuestion.getDanhSachLuaChon()
                        : List.of();
                for (LuaChon oldOption : oldOptions) {
                    LuaChon newOption = new LuaChon();
                    newOption.setCauHoi(savedQuestion);
                    newOption.setMaCode(oldOption.getMaCode());
                    newOption.setNoiDung(oldOption.getNoiDung());
                    newOption.setThuTu(oldOption.getThuTu());
                    luaChonRepository.save(newOption);
                }
            }
        }

        for (CauHoi oldQuestion : sourceQuestionsWithParent) {
            CauHoi targetQuestion = clonedQuestionByOldId.get(oldQuestion.getMaCauHoi());
            CauHoi targetParent = clonedQuestionByOldId.get(oldQuestion.getCauHoiCha().getMaCauHoi());
            if (targetQuestion != null && targetParent != null) {
                targetQuestion.setCauHoiCha(targetParent);
                targetQuestion.setDieuKienHienThi(oldQuestion.getDieuKienHienThi());
                cauHoiRepository.save(targetQuestion);
            }
        }

        return new CreateTemplateResponse(clonedTemplate);
    }

    @PreAuthorize("hasAnyRole('admin', 'doctor')")
    @Transactional(readOnly = true)
    public TemplateVersionInfoResponse getNextVersionInfo(Long templateId, Long doctorId) {
        MauBieu source = mauBieuRepository.findById(templateId)
                .orElseThrow(() -> new NotFoundException("template", templateId));
        if (!"BENH_AN".equals(source.getLoaiMau())) {
            throw new InvalidParameterValueException(
                    "Chỉ hỗ trợ tạo phiên bản mới từ mẫu bệnh án tùy chỉnh."
            );
        }
        if (source.getMaNguoiTao() != null
                && !source.getMaNguoiTao().equals(doctorId)) {
            throw new ApiException(
                    HttpStatus.FORBIDDEN,
                    ApiResponseEnum.UNAUTHORIZED,
                    "Chỉ tác giả của mẫu phiếu mới có quyền tạo phiên bản mới."
            );
        }
        int sourceVersion = source.getPhienBan() != null ? source.getPhienBan() : 1;
        int targetVersion = sourceVersion + 1;
        List<MauBieu> versions = mauBieuRepository.findMauBieuByMaCode(source.getMaCode());
        boolean targetVersionExists = versions.stream()
                .anyMatch(v -> v.getPhienBan() != null && v.getPhienBan() == targetVersion);
        int latestVersion = versions.stream()
                .map(MauBieu::getPhienBan)
                .filter(Objects::nonNull)
                .max(Integer::compareTo)
                .orElse(sourceVersion);
        return new TemplateVersionInfoResponse(
                sourceVersion,
                targetVersion,
                targetVersionExists,
                latestVersion,
                latestVersion + 1
        );
    }

}
