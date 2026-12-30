package mayday.services.phieukhamdong;

import mayday.annotations.SetDoctor;
import mayday.dto.requests.CreateQuestionOptionsRequest;
import mayday.dto.requests.CreateQuestionRequest;
import mayday.dto.requests.EditQuestionRequest;
import mayday.dto.responses.CreateQuestionOptionResponse;
import mayday.dto.responses.CreateQuestionResponse;
import mayday.dto.responses.ApiResponseEnum;
import mayday.entities.bieumaukham.CauHoi;
import mayday.entities.bieumaukham.LoaiCauHoiType;
import mayday.entities.bieumaukham.LuaChon;
import mayday.entities.bieumaukham.PhanMau;
import mayday.entities.bieumaukham.TrangThaiMauType;
import mayday.exceptions.api.ApiException;
import mayday.exceptions.api.InvalidParameterValueException;
import mayday.exceptions.api.NotFoundException;
import mayday.repositories.CauHoiRepository;
import mayday.repositories.LuaChonRepository;
import mayday.repositories.NhanVienRepository;
import mayday.repositories.PhanMauRepository;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

@Service
public class CauHoiService {

    private final CauHoiRepository cauHoiRepository;
    private final LuaChonRepository luaChonRepository;
    private final PhanMauRepository phanMauRepository;
    private final NhanVienRepository nhanVienRepository;

    public CauHoiService(CauHoiRepository cauHoiRepository, LuaChonRepository luaChonRepository,
                         PhanMauRepository phanMauRepository, NhanVienRepository nhanVienRepository) {
        this.cauHoiRepository = cauHoiRepository;
        this.luaChonRepository = luaChonRepository;
        this.phanMauRepository = phanMauRepository;
        this.nhanVienRepository = nhanVienRepository;
    }

    private void ensureEditableDraft(PhanMau section, Long doctorId, String actionLabel) {
        var template = section.getTemplate();
        if (template.getTrangThai() != TrangThaiMauType.NHAP) {
            throw new InvalidParameterValueException(
                    "Mẫu đã phát hành, không thể " + actionLabel + " câu hỏi; hãy tạo phiên bản mới."
            );
        }
        if ("BENH_AN".equals(template.getLoaiMau())
                && template.getMaNguoiTao() != null
                && !template.getMaNguoiTao().equals(doctorId)) {
            throw new ApiException(
                    HttpStatus.FORBIDDEN,
                    ApiResponseEnum.UNAUTHORIZED,
                    "Chỉ bác sĩ tác giả của mẫu phiếu mới có quyền " + actionLabel + " câu hỏi."
            );
        }
    }

    private void applyNumericConstraints(CauHoi question, LoaiCauHoiType type, String unit, BigDecimal minValue, BigDecimal maxValue) {
        if (type != LoaiCauHoiType.SO) {
            question.setDonVi(null);
            question.setGiaTriNhoNhat(null);
            question.setGiaTriLonNhat(null);
            return;
        }
        String normalizedUnit = (unit == null || unit.isBlank()) ? null : unit.trim();
        if (minValue != null && maxValue != null && minValue.compareTo(maxValue) > 0) {
            throw new InvalidParameterValueException("Giá trị nhỏ nhất không được lớn hơn giá trị lớn nhất.");
        }
        question.setDonVi(normalizedUnit);
        question.setGiaTriNhoNhat(minValue);
        question.setGiaTriLonNhat(maxValue);
    }

    private CauHoi resolveParentQuestion(Long parentQuestionId, PhanMau section, Long selfQuestionId) {
        if (parentQuestionId == null) {
            return null;
        }
        if (selfQuestionId != null && selfQuestionId.equals(parentQuestionId)) {
            throw new InvalidParameterValueException("Câu hỏi không thể tự tham chiếu làm câu hỏi cha của chính mình.");
        }
        CauHoi parent = cauHoiRepository.findById(parentQuestionId)
                .orElseThrow(() -> new NotFoundException("question", parentQuestionId));
        Long templateId = section.getTemplate().getMaMau();
        if (parent.getPhanMau() == null || !parent.getPhanMau().getTemplate().getMaMau().equals(templateId)) {
            throw new InvalidParameterValueException("Câu hỏi cha phải thuộc cùng một mẫu phiếu.");
        }
        return parent;
    }

    @PreAuthorize("hasAnyRole('admin', 'doctor')")
    @SetDoctor
    @Transactional
    public CreateQuestionResponse createQuestion(Long sectionId, CreateQuestionRequest request, Long doctorId) {
        nhanVienRepository.setSessionDoctor(doctorId);
        PhanMau section = phanMauRepository.findById(sectionId)
                .orElseThrow(() -> new NotFoundException("section", sectionId));
        ensureEditableDraft(section, doctorId, "thêm");

        String questionCode = request.questionId().trim().toUpperCase(Locale.ROOT);
        if (!questionCode.matches("^[A-Z0-9_]+$")) {
            throw new InvalidParameterValueException(
                    "Mã câu hỏi chỉ được chứa chữ in hoa (A-Z), số (0-9) và dấu gạch dưới (_)."
            );
        }

        CauHoi newQuestion = new CauHoi();
        newQuestion.setMaCode(questionCode);
        newQuestion.setNoiDung(request.questionText());
        LoaiCauHoiType type;
        try {
            type = LoaiCauHoiType.fromString(request.typeQuestion());
            newQuestion.setLoaiCauHoi(type);
        } catch (IllegalArgumentException e) {
            throw new InvalidParameterValueException("Kiểu câu hỏi không hợp lệ.");
        }
        applyNumericConstraints(newQuestion, type, request.unit(), request.minValue(), request.maxValue());
        try {
            int order = Integer.parseInt(request.order().trim());
            if (order < 1) {
                throw new InvalidParameterValueException("Thứ tự câu hỏi phải từ 1 trở lên.");
            }
            newQuestion.setThuTu(order);
        } catch (NumberFormatException _) {
            throw new InvalidParameterValueException("Thứ tự câu hỏi phải là số nguyên hợp lệ.");
        }
        if (request.isRequired() != null) {
            if (request.isRequired().equals("0")) newQuestion.setBatBuoc(false);
            else if (request.isRequired().equals("1")) newQuestion.setBatBuoc(true);
            else throw new InvalidParameterValueException("Giá trị bắt buộc phải là '0' hoặc '1'.");
        } else {
            newQuestion.setBatBuoc(section.getBatBuoc());
        }
        CauHoi parent = resolveParentQuestion(request.parentQuestionId(), section, null);
        newQuestion.setCauHoiCha(parent);
        newQuestion.setDieuKienHienThi(parent != null ? request.showIfAnswer() : null);
        newQuestion.setPhanMau(section);
        CauHoi savedQuestion = cauHoiRepository.save(newQuestion);
        List<CreateQuestionOptionResponse> savedOptions = null;
        if (request.options() != null) {
            savedOptions = request.options()
                    .stream()
                    .map(createQuestionRequest ->
                                 createOption(savedQuestion, createQuestionRequest))
                    .toList();
        }
        return new CreateQuestionResponse(
                savedQuestion.getMaCauHoi(),
                sectionId,
                savedQuestion.getMaCode(),
                request.questionText(),
                savedQuestion.getLoaiCauHoi().getStringValue(),
                savedOptions
        );
    }

    @Transactional
    protected CreateQuestionOptionResponse createOption(CauHoi question, CreateQuestionOptionsRequest data) {
        LuaChon newOption = new LuaChon();
        newOption.setCauHoi(question);
        newOption.setMaCode(data.optionValue());
        newOption.setNoiDung(data.optionText());
        newOption.setThuTu(data.order());
        LuaChon savedOption = luaChonRepository.save(newOption);
        return new CreateQuestionOptionResponse(
                savedOption.getMaLuaChon(),
                data.optionText(),
                data.optionValue()
        );
    }

    @PreAuthorize("hasAnyRole('admin', 'doctor')")
    @SetDoctor
    @Transactional
    public CreateQuestionResponse editQuestion(Long questionId, EditQuestionRequest request, Long doctorId) {
        nhanVienRepository.setSessionDoctor(doctorId);
        CauHoi question = cauHoiRepository.findById(questionId)
                .orElseThrow(() -> new NotFoundException("question", questionId));
        ensureEditableDraft(question.getPhanMau(), doctorId, "sửa");

        if (request.questionText() != null && !request.questionText().isBlank()) {
            question.setNoiDung(request.questionText().trim());
        }
        LoaiCauHoiType effectiveType = question.getLoaiCauHoi();
        if (request.typeQuestion() != null && !request.typeQuestion().isBlank()) {
            try {
                effectiveType = LoaiCauHoiType.fromString(request.typeQuestion().trim());
                question.setLoaiCauHoi(effectiveType);
            } catch (IllegalArgumentException e) {
                throw new InvalidParameterValueException("Kiểu câu hỏi không hợp lệ.");
            }
        }
        if (effectiveType != LoaiCauHoiType.SO) {
            applyNumericConstraints(question, effectiveType, null, null, null);
        } else if (request.unit() != null || request.minValue() != null || request.maxValue() != null) {
            applyNumericConstraints(
                    question,
                    effectiveType,
                    request.unit() != null ? request.unit() : question.getDonVi(),
                    request.minValue(),
                    request.maxValue()
            );
        }
        if (request.order() != null) {
            question.setThuTu(request.order());
        }
        if (request.isRequired() != null) {
            question.setBatBuoc(request.isRequired());
        }
        if (Boolean.TRUE.equals(request.clearParent())) {
            question.setCauHoiCha(null);
            question.setDieuKienHienThi(null);
        } else if (request.parentQuestionId() != null) {
            question.setCauHoiCha(
                    resolveParentQuestion(request.parentQuestionId(), question.getPhanMau(), questionId)
            );
        }
        if (!Boolean.TRUE.equals(request.clearParent())) {
            if (Boolean.TRUE.equals(request.clearShowIfAnswer())) {
                question.setDieuKienHienThi(null);
            } else if (request.showIfAnswer() != null) {
                if (question.getCauHoiCha() == null) {
                    throw new InvalidParameterValueException("Cần chọn câu hỏi cha trước khi đặt điều kiện hiển thị.");
                }
                question.setDieuKienHienThi(request.showIfAnswer());
            }
        }

        CauHoi savedQuestion = cauHoiRepository.save(question);
        List<CreateQuestionOptionResponse> savedOptions = null;
        if (request.options() != null) {
            if (question.getDanhSachLuaChon() != null) {
                luaChonRepository.deleteAll(question.getDanhSachLuaChon());
                question.getDanhSachLuaChon().clear();
            } else {
                question.setDanhSachLuaChon(new ArrayList<>());
            }
            savedOptions = request.options().stream()
                    .map(opt -> createOption(savedQuestion, opt))
                    .toList();
        } else if (savedQuestion.getDanhSachLuaChon() != null) {
            savedOptions = savedQuestion.getDanhSachLuaChon().stream()
                    .map(opt -> new CreateQuestionOptionResponse(opt.getMaLuaChon(), opt.getNoiDung(), opt.getMaCode()))
                    .toList();
        }

        return new CreateQuestionResponse(
                savedQuestion.getMaCauHoi(),
                savedQuestion.getMaPhan(),
                savedQuestion.getMaCode(),
                savedQuestion.getNoiDung(),
                savedQuestion.getLoaiCauHoi() != null ? savedQuestion.getLoaiCauHoi().getStringValue() : null,
                savedOptions
        );
    }

    @PreAuthorize("hasAnyRole('admin', 'doctor')")
    @SetDoctor
    @Transactional
    public void deleteQuestion(Long questionId, Long doctorId) {
        nhanVienRepository.setSessionDoctor(doctorId);
        CauHoi question = cauHoiRepository.findById(questionId)
                .orElseThrow(() -> new NotFoundException("question", questionId));
        ensureEditableDraft(question.getPhanMau(), doctorId, "xóa");
        cauHoiRepository.delete(question);
    }
}
