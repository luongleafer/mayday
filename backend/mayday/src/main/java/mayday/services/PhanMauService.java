package mayday.services;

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
    public CreateSectionResponse createSection(Long doctorId, Long templateId, CreateSectionRequest data) {
        var template = mauBieuRepository.findById(templateId)
                .orElseThrow(() -> new NotFoundException("template", templateId));
        nhanVienRepository.setSessionDoctor(doctorId);
        var section = new PhanMau(template, data);
        var savedSection = phanMauRepository.save(section);
        return new CreateSectionResponse(savedSection);
    }

    @Transactional
    public CreateSectionResponse editSection(Long doctorId, Long sectionId, CreateSectionRequest data) {
        var oldSection = phanMauRepository.findById(sectionId)
                .orElseThrow(() -> new NotFoundException("section", sectionId));
        if (oldSection.getTemplate().getTrangThai() != TrangThaiMauType.NHAP) {
            throw new InvalidParameterValueException("Can't edit a non-draft template");
        }
        nhanVienRepository.setSessionDoctor(doctorId);
        if (TextUtils.validString(data.title()) && !data.title().trim().equals(oldSection.getTieuDe())) {
            oldSection.setTieuDe(data.title().trim());
        }
        if (data.order() != null && !data.order().equals(oldSection.getThuTu())) {
            oldSection.setThuTu(data.order());
        }
        if (data.isRequired() != null && !data.isRequired().equals(oldSection.getBatBuoc())) {
            oldSection.setBatBuoc(data.isRequired());
        }
        if (data.filledBy() != null) {
            oldSection.setNguoiTraLoi(NguoiTraLoiType.valueOf(data.filledBy()));
        }
        var updatedSection = phanMauRepository.save(oldSection);
        return new CreateSectionResponse(updatedSection);
    }

    @Transactional
    public void deleteSection(Long doctorId, Long sectionid) {
        var sectionToDelete = phanMauRepository.findById(sectionid)
                .orElseThrow(() -> new NotFoundException("section", sectionid));
        if (sectionToDelete.getTemplate().getTrangThai() != TrangThaiMauType.NHAP) {
            throw new InvalidParameterValueException("Can't edit a non-draft template");
        }
        nhanVienRepository.setSessionDoctor(doctorId);
        phanMauRepository.deleteById(sectionid);
    }
}
