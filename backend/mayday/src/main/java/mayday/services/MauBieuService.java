package mayday.services;

import mayday.dto.requests.CreateTemplateRequest;
import mayday.dto.requests.EditTemplateRequest;
import mayday.dto.responses.CreateTemplateResponse;
import mayday.dto.responses.EditTemplateResponse;
import mayday.dto.responses.TemplateDTO;
import mayday.entities.bieumaukham.MauBieu;
import mayday.entities.bieumaukham.TrangThaiMauType;
import mayday.exceptions.api.InvalidParameterValueException;
import mayday.exceptions.api.NotAccessException;
import mayday.exceptions.api.NotFoundException;
import mayday.exceptions.api.UserExistsException;
import mayday.repositories.DanhMucLoaiMauRepository;
import mayday.repositories.HoSoBenhAnRepository;
import mayday.repositories.MauBieuRepository;
import mayday.repositories.NhanVienRepository;
import org.springframework.data.domain.Pageable;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;

@Service
public class MauBieuService {

    private final MauBieuRepository mauBieuRepository;
    private final NhanVienRepository nhanVienRepository;
    private final HoSoBenhAnRepository hoSoBenhAnRepository;
    private final DanhMucLoaiMauRepository danhMucLoaiMauRepository;

    private final String DEFAULT_TEMPLATE_NAME = "BENH_AN";

    public MauBieuService(MauBieuRepository mauBieuRepository, NhanVienRepository nhanVienRepository, HoSoBenhAnRepository hoSoBenhAnRepository, DanhMucLoaiMauRepository danhMucLoaiMauRepository) {
        this.mauBieuRepository = mauBieuRepository;
        this.nhanVienRepository = nhanVienRepository;
        this.hoSoBenhAnRepository = hoSoBenhAnRepository;
        this.danhMucLoaiMauRepository = danhMucLoaiMauRepository;
    }

    public List<TemplateDTO> getAllTemplates(Pageable page) {
        return mauBieuRepository.findAll(page)
                .get()
                .map(TemplateDTO::new).toList();
    }

    @PreAuthorize("hasAnyRole({'admin', 'doctor', 'bac_si'})")
    @Transactional
    public CreateTemplateResponse createTemplate(CreateTemplateRequest request, Long doctorId) {
        if (mauBieuRepository.existsMauBieuByMaCodeAndPhienBan(request.codeTemplate(),
                                                               Integer.parseInt(Optional.ofNullable(request.version()).orElse("1"))
        )
        )
            throw new UserExistsException();
        nhanVienRepository.setSessionDoctor(doctorId);
        var catalog = danhMucLoaiMauRepository.findById(DEFAULT_TEMPLATE_NAME)
                .orElseThrow(() -> new NotFoundException("Template catalog", DEFAULT_TEMPLATE_NAME));
        var template = MauBieu.fromRequest(request, doctorId);
        template.setLoaiMauTheoDanhMuc(catalog);
        var newTemplate = mauBieuRepository.save(template);
        return new CreateTemplateResponse(newTemplate);
    }

    @PreAuthorize("hasAnyRole({'admin', 'doctor', 'bac_si'})")
    @Transactional
    public EditTemplateResponse editTemplate(Long id, EditTemplateRequest request, Long doctorId) {
        nhanVienRepository.setSessionDoctor(doctorId);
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
//        if (request.version() != null &&
//                !request.version().equals(template.getPhienBan())
//        ) {
//            template.setPhienBan(request.version());
//        }
        if (request.isActive() != null) {
            try {
                template.setTrangThai(TrangThaiMauType.valueOf(request.isActive().trim()));
            } catch (IllegalArgumentException e) {
                throw new InvalidParameterValueException();
            }
        }
        mauBieuRepository.save(template);
        return new EditTemplateResponse(template);
    }

    @PreAuthorize("hasAnyRole({'admin', 'doctor', 'bac_si'})")
    @Transactional
    public void deleteTemplate(Long templateId, Long doctorId) {
        if (hoSoBenhAnRepository.existsHoSoBenhAnByMaMauBanDau(templateId))
            throw new NotAccessException("Template being used by medical records can't be deleted");
        nhanVienRepository.setSessionDoctor(doctorId);
        mauBieuRepository.deleteById(templateId);
    }

}
