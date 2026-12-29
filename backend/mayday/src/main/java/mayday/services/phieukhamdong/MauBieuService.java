package mayday.services.phieukhamdong;

import mayday.annotations.SetDoctor;
import mayday.dto.requests.CreateTemplateRequest;
import mayday.dto.requests.EditTemplateRequest;
import mayday.dto.responses.CreateTemplateResponse;
import mayday.dto.responses.EditTemplateResponse;
import mayday.dto.responses.TemplateDTO;
import mayday.dto.responses.TemplateDetailResponse;
import mayday.dto.responses.TemplateListResponse;
import mayday.entities.bieumaukham.MauBieu;
import mayday.entities.bieumaukham.TrangThaiMauType;
import mayday.entities.hosobenhan.TrangThaiBenhAnType;
import mayday.exceptions.api.InvalidParameterValueException;
import mayday.exceptions.api.NotAccessException;
import mayday.exceptions.api.NotFoundException;
import mayday.exceptions.api.UserExistsException;
import mayday.repositories.DanhMucLoaiMauRepository;
import mayday.repositories.HoSoBenhAnRepository;
import mayday.repositories.MauBieuRepository;
import mayday.services.hosobenhan.PreVisitFormService;
import org.springframework.data.domain.Pageable;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;

@Service
public class MauBieuService {

    private final MauBieuRepository mauBieuRepository;
    private final HoSoBenhAnRepository hoSoBenhAnRepository;
    private final DanhMucLoaiMauRepository danhMucLoaiMauRepository;
    private final PreVisitFormService preVisitFormService;

    private final String DEFAULT_TEMPLATE_NAME = "BENH_AN";

    public MauBieuService(MauBieuRepository mauBieuRepository, HoSoBenhAnRepository hoSoBenhAnRepository,
                          DanhMucLoaiMauRepository danhMucLoaiMauRepository, PreVisitFormService preVisitFormService) {
        this.mauBieuRepository = mauBieuRepository;
        this.hoSoBenhAnRepository = hoSoBenhAnRepository;
        this.danhMucLoaiMauRepository = danhMucLoaiMauRepository;
        this.preVisitFormService = preVisitFormService;
    }

    public TemplateListResponse getAllTemplates(Pageable page, String isActive) {
        org.springframework.data.domain.Page<MauBieu> result;
        if (isActive != null && !isActive.isBlank()) {
            TrangThaiMauType status;
            try {
                status = TrangThaiMauType.valueOf(isActive.trim());
            } catch (IllegalArgumentException e) {
                throw new InvalidParameterValueException();
            }
            result = mauBieuRepository.findMauBieuByTrangThai(status, page);
        } else {
            result = mauBieuRepository.findAll(page);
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
        if (mauBieuRepository.existsMauBieuByMaCodeAndPhienBan(request.codeTemplate(),
                                                               Integer.parseInt(Optional.ofNullable(request.version()).orElse("1"))
        )
        )
            throw new UserExistsException();
        var catalog = danhMucLoaiMauRepository.findById(DEFAULT_TEMPLATE_NAME)
                .orElseThrow(() -> new NotFoundException("Template catalog", DEFAULT_TEMPLATE_NAME));
        var template = MauBieu.fromRequest(request, doctorId);
        template.setLoaiMauTheoDanhMuc(catalog);
        var newTemplate = mauBieuRepository.save(template);
        return new CreateTemplateResponse(newTemplate);
    }

    @PreAuthorize("hasAnyRole('admin', 'doctor')")
    @Transactional
    @SetDoctor
    public EditTemplateResponse editTemplate(Long id, EditTemplateRequest request, Long doctorId) {
        MauBieu template = mauBieuRepository.findById(id)
                .orElseThrow(() -> new NotFoundException("template", id));
        if (request.name() != null &&
                !request.name().isBlank() &&
                !request.name().trim().equals(template.getTenMau())
        ) {
            template.setTenMau(request.name().trim());
        }
        if (request.description() != null &&
                !request.description().isBlank() &&
                !request.description().trim().equals(template.getMoTa())
        ) {
            template.setMoTa(request.description().trim());
        }
        if (request.version() != null &&
                !request.version().equals(template.getPhienBan())
        ) {
            template.setPhienBan(request.version());
        }
        if (request.isActive() != null) {
            if (request.isActive().equals("0")) {
                template.setTrangThai(TrangThaiMauType.NGUNG_DUNG);
            } else if (request.isActive().equals("1")) {
                template.setTrangThai(TrangThaiMauType.NHAP);
            } else {
                throw new InvalidParameterValueException();
            }
        }
        mauBieuRepository.save(template);
        return new EditTemplateResponse(template);
    }

    @PreAuthorize("hasAnyRole('admin', 'doctor')")
    @Transactional
    @SetDoctor
    public void deleteTemplate(Long templateId, Long doctorId) {
        if (hoSoBenhAnRepository.existsHoSoBenhAnByMaMauBanDau(templateId))
            throw new NotAccessException("Template being used by medical records can't be deleted");
        mauBieuRepository.deleteById(templateId);
    }

    @SetDoctor
    @Transactional
    public void publishTemplate(Long templateId, Long doctorId) {
        mauBieuRepository.publishTemplate(templateId);
    }

}
