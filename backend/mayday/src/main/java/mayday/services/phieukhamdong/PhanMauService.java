package mayday.services.phieukhamdong;

import mayday.annotations.SetDoctor;
import mayday.dto.requests.CreateSectionRequest;
import mayday.dto.responses.CreateSectionResponse;
import mayday.dto.responses.ApiResponseEnum;
import mayday.entities.bieumaukham.NguoiTraLoiType;
import mayday.entities.bieumaukham.PhanMau;
import mayday.entities.bieumaukham.TrangThaiMauType;
import mayday.exceptions.api.ApiException;
import mayday.exceptions.api.InvalidParameterValueException;
import mayday.exceptions.api.NotFoundException;
import mayday.repositories.MauBieuRepository;
import mayday.repositories.NhanVienRepository;
import mayday.repositories.PhanMauRepository;
import mayday.utils.TextUtils;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@PreAuthorize("hasAnyRole('admin', 'doctor')")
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
        nhanVienRepository.setSessionDoctor(doctorId);
        var template = mauBieuRepository.findById(templateId)
                .orElseThrow(() -> new NotFoundException("template", templateId));
        if (template.getTrangThai() != TrangThaiMauType.NHAP) {
            throw new InvalidParameterValueException("Mẫu đã phát hành, không thể thêm nội dung; hãy tạo phiên bản mới.");
        }
        if ("BENH_AN".equals(template.getLoaiMau())
                && template.getMaNguoiTao() != null
                && !template.getMaNguoiTao().equals(doctorId)) {
            throw new ApiException(
                    HttpStatus.FORBIDDEN,
                    ApiResponseEnum.UNAUTHORIZED,
                    "Chỉ bác sĩ tác giả của mẫu phiếu mới có quyền thêm nội dung."
            );
        }
        var section = new PhanMau(template, data);
        var savedSection = phanMauRepository.save(section);
        return new CreateSectionResponse(savedSection);
    }

    @Transactional
    @SetDoctor
    public CreateSectionResponse editSection(Long sectionId, CreateSectionRequest data, Long doctorId) {
        nhanVienRepository.setSessionDoctor(doctorId);
        var oldSection = phanMauRepository.findById(sectionId)
                .orElseThrow(() -> new NotFoundException("section", sectionId));
        var template = oldSection.getTemplate();
        if (template.getTrangThai() != TrangThaiMauType.NHAP) {
            throw new InvalidParameterValueException("Mẫu đã phát hành, không thể sửa nội dung; hãy tạo phiên bản mới.");
        }
        if ("BENH_AN".equals(template.getLoaiMau())
                && template.getMaNguoiTao() != null
                && !template.getMaNguoiTao().equals(doctorId)) {
            throw new ApiException(
                    HttpStatus.FORBIDDEN,
                    ApiResponseEnum.UNAUTHORIZED,
                    "Chỉ bác sĩ tác giả của mẫu phiếu mới có quyền sửa nội dung."
            );
        }
        if (TextUtils.validString(data.title()) && !data.title().trim().equals(oldSection.getTieuDe())) {
            oldSection.setTieuDe(data.title().trim());
        }
        if (data.order() != null) {
            try {
                int order = Integer.parseInt(data.order().trim());
                if (order < 1 || order >= 10000) {
                    throw new InvalidParameterValueException("Thứ tự nội dung phải là số nguyên từ 1 đến 9999.");
                }
                oldSection.setThuTu(order);
            } catch (NumberFormatException ex) {
                throw new InvalidParameterValueException("Thứ tự nội dung phải là số nguyên hợp lệ.");
            }
        }
        if (data.isRequired() == null || data.isRequired().equals("0")) {
            oldSection.setBatBuoc(false);
        } else if (data.isRequired().equals("1")) {
            oldSection.setBatBuoc(true);
        } else {
            throw new InvalidParameterValueException("Giá trị bắt buộc phải là '0' hoặc '1'.");
        }
        if (data.filledBy() != null && !data.filledBy().isBlank()) {
            try {
                oldSection.setNguoiTraLoi(NguoiTraLoiType.fromString(data.filledBy().trim()));
            } catch (IllegalArgumentException e) {
                throw new InvalidParameterValueException("Đối tượng điền nội dung không hợp lệ (chỉ nhận patient, doctor hoặc docpat).");
            }
        }
        var updatedSection = phanMauRepository.save(oldSection);
        return new CreateSectionResponse(updatedSection);
    }

    @Transactional
    @SetDoctor
    public void deleteSection(Long sectionid, Long doctorId) {
        nhanVienRepository.setSessionDoctor(doctorId);
        var sectionToDelete = phanMauRepository.findById(sectionid)
                .orElseThrow(() -> new NotFoundException("section", sectionid));
        var template = sectionToDelete.getTemplate();
        if (template.getTrangThai() != TrangThaiMauType.NHAP) {
            throw new InvalidParameterValueException("Mẫu đã phát hành, không thể xóa nội dung; hãy tạo phiên bản mới.");
        }
        if ("BENH_AN".equals(template.getLoaiMau())
                && template.getMaNguoiTao() != null
                && !template.getMaNguoiTao().equals(doctorId)) {
            throw new ApiException(
                    HttpStatus.FORBIDDEN,
                    ApiResponseEnum.UNAUTHORIZED,
                    "Chỉ bác sĩ tác giả của mẫu phiếu mới có quyền xóa nội dung."
            );
        }
        phanMauRepository.deleteById(sectionid);
    }
}
