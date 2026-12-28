package mayday.services.phieukhamdong;

import mayday.annotations.SetDoctor;
import mayday.dto.requests.CreateSectionRequest;
import mayday.dto.responses.CreateSectionResponse;
import mayday.entities.bieumaukham.NguoiTraLoiType;
import mayday.entities.bieumaukham.PhanMau;
import mayday.entities.bieumaukham.TrangThaiMauType;
import mayday.exceptions.api.InvalidParameterValueException;
import mayday.exceptions.api.NotFoundException;
import mayday.repositories.MauBieuRepository;
import mayday.repositories.NhanVienRepository;
import mayday.repositories.PhanMauRepository;
import mayday.utils.TextUtils;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@PreAuthorize("hasAnyRole({'admin', 'doctor', 'bac_si'})")
public class PhanMauService {
    private final PhanMauRepository phanMauRepository;
    private final NhanVienRepository nhanVienRepository;
    private final MauBieuRepository mauBieuRepository;

    public PhanMauService(PhanMauRepository phanMaurepository, NhanVienRepository nhanVienRepository, MauBieuRepository mauBieuRepository) {
        this.phanMauRepository = phanMaurepository;
        this.nhanVienRepository = nhanVienRepository;
        this.mauBieuRepository = mauBieuRepository;
    }

    @Transactional
    @SetDoctor
    public CreateSectionResponse createSection(Long templateId, CreateSectionRequest data, Long doctorId) {
        var template = mauBieuRepository.findById(templateId)
                .orElseThrow(() -> new NotFoundException("template", templateId));
        var section = new PhanMau(template, data);
        var savedSection = phanMauRepository.save(section);
        return new CreateSectionResponse(savedSection);
    }

    @Transactional
    @SetDoctor
    public CreateSectionResponse editSection(Long sectionId, CreateSectionRequest data, Long doctorId) {
        var oldSection = phanMauRepository.findById(sectionId)
                .orElseThrow(() -> new NotFoundException("section", sectionId));
        if (oldSection.getTemplate().getTrangThai() != TrangThaiMauType.NHAP) {
            throw new InvalidParameterValueException("Can't edit a non-draft template");
        }
        if (TextUtils.validString(data.title()) && !data.title().trim().equals(oldSection.getTieuDe())) {
            oldSection.setTieuDe(data.title().trim());
        }
        if (data.order() != null) {
            oldSection.setThuTu(Integer.parseInt(data.order()));
        }
        if (data.isRequired() == null || data.isRequired().equals("0")) {
            oldSection.setBatBuoc(false);
        } else if (data.isRequired().equals("1")) {
            oldSection.setBatBuoc(true);
        } else throw new InvalidParameterValueException();
        if (data.filledBy() != null && !data.filledBy().isBlank()) {
            try {
                oldSection.setNguoiTraLoi(NguoiTraLoiType.fromString(data.filledBy().trim()));
            } catch (IllegalArgumentException e) {
                throw new InvalidParameterValueException();
            }
        }
        var updatedSection = phanMauRepository.save(oldSection);
        return new CreateSectionResponse(updatedSection);
    }

    @Transactional
    @SetDoctor
    public void deleteSection(Long sectionid, Long doctorId) {
        var sectionToDelete = phanMauRepository.findById(sectionid)
                .orElseThrow(() -> new NotFoundException("section", sectionid));
        if (sectionToDelete.getTemplate().getTrangThai() != TrangThaiMauType.NHAP) {
            throw new InvalidParameterValueException("Can't edit a non-draft template");
        }
        phanMauRepository.deleteById(sectionid);
    }
}
