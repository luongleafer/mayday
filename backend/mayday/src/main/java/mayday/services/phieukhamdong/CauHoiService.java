package mayday.services.phieukhamdong;

import mayday.annotations.SetDoctor;
import mayday.dto.requests.CreateQuestionOptionsRequest;
import mayday.dto.requests.CreateQuestionRequest;
import mayday.dto.requests.EditQuestionRequest;
import mayday.dto.responses.CreateQuestionOptionResponse;
import mayday.dto.responses.CreateQuestionResponse;
import mayday.entities.bieumaukham.CauHoi;
import mayday.entities.bieumaukham.LoaiCauHoiType;
import mayday.entities.bieumaukham.LuaChon;
import mayday.entities.bieumaukham.PhanMau;
import mayday.exceptions.api.InvalidParameterValueException;
import mayday.exceptions.api.NotFoundException;
import mayday.repositories.CauHoiRepository;
import mayday.repositories.LuaChonRepository;
import mayday.repositories.PhanMauRepository;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;

@Service
public class CauHoiService {

    private final CauHoiRepository cauHoiRepository;
    private final LuaChonRepository luaChonRepository;
    private final PhanMauRepository phanMauRepository;

    public CauHoiService(CauHoiRepository cauHoiRepository, LuaChonRepository luaChonRepository, PhanMauRepository phanMauRepository) {
        this.cauHoiRepository = cauHoiRepository;
        this.luaChonRepository = luaChonRepository;
        this.phanMauRepository = phanMauRepository;
    }

    @SetDoctor
    @Transactional
    public CreateQuestionResponse createQuestion(Long sectionId, CreateQuestionRequest request, Long doctorId) {
        PhanMau section = phanMauRepository.findById(sectionId)
                .orElseThrow(() -> new NotFoundException("section", sectionId));
        CauHoi newQuestion = new CauHoi();
        newQuestion.setMaCode(request.questionId());
        newQuestion.setNoiDung(request.questionText());
        try {
            newQuestion.setLoaiCauHoi(LoaiCauHoiType.fromString(request.typeQuestion()));
        } catch (IllegalArgumentException e) {
            throw new InvalidParameterValueException();
        }
        try {
            int order = Integer.parseInt(request.order());
            newQuestion.setThuTu(order);
        } catch (NumberFormatException _) {
            throw new InvalidParameterValueException();
        }
        if (request.isRequired() != null) {
            if (request.isRequired().equals("0")) newQuestion.setBatBuoc(false);
            else if (request.isRequired().equals("1")) newQuestion.setBatBuoc(true);
            else throw new InvalidParameterValueException();
        } else {
            newQuestion.setBatBuoc(section.getBatBuoc());
        }
        newQuestion.setDieuKienHienThi(request.showIfAnswer());
        if (request.parentQuestionId() != null) {
            newQuestion.setCauHoiCha(
                    cauHoiRepository.findById(request.parentQuestionId())
                            .orElseThrow(() -> new NotFoundException("question", request.parentQuestionId()))
            );
        }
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

    @PreAuthorize("hasAnyRole({'admin', 'doctor', 'bac_si'})")
    @SetDoctor
    @Transactional
    public CreateQuestionResponse editQuestion(Long questionId, EditQuestionRequest request, Long doctorId) {
        CauHoi question = cauHoiRepository.findById(questionId)
                .orElseThrow(() -> new NotFoundException("question", questionId));

        if (request.questionText() != null && !request.questionText().isBlank()) {
            question.setNoiDung(request.questionText().trim());
        }
        if (request.typeQuestion() != null && !request.typeQuestion().isBlank()) {
            try {
                question.setLoaiCauHoi(LoaiCauHoiType.fromString(request.typeQuestion().trim()));
            } catch (IllegalArgumentException e) {
                throw new InvalidParameterValueException();
            }
        }
        if (request.order() != null) {
            question.setThuTu(request.order());
        }
        if (request.isRequired() != null) {
            question.setBatBuoc(request.isRequired());
        }
        if (request.parentQuestionId() != null) {
            question.setCauHoiCha(
                    cauHoiRepository.findById(request.parentQuestionId())
                            .orElseThrow(() -> new NotFoundException("question", request.parentQuestionId()))
            );
        }
        if (request.showIfAnswer() != null) {
            question.setDieuKienHienThi(request.showIfAnswer());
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

    @PreAuthorize("hasAnyRole({'admin', 'doctor', 'bac_si'})")
    @SetDoctor
    @Transactional
    public void deleteQuestion(Long questionId, Long doctorId) {
        CauHoi question = cauHoiRepository.findById(questionId)
                .orElseThrow(() -> new NotFoundException("question", questionId));
        cauHoiRepository.delete(question);
    }
}
