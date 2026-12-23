package mayday.services.phieukhamdong;

import mayday.annotations.SetDoctor;
import mayday.dto.requests.CreateQuestionOptionsRequest;
import mayday.dto.requests.CreateQuestionRequest;
import mayday.dto.responses.CreateQuestionOptionResponse;
import mayday.dto.responses.CreateQuestionResponse;
import mayday.entities.bieumaukham.CauHoi;
import mayday.entities.bieumaukham.LoaiCauHoiType;
import mayday.entities.bieumaukham.LuaChon;
import mayday.entities.bieumaukham.PhanMau;
import mayday.exceptions.api.NotFoundException;
import mayday.repositories.CauHoiRepository;
import mayday.repositories.LuaChonRepository;
import mayday.repositories.PhanMauRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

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
        newQuestion.setLoaiCauHoi(LoaiCauHoiType.fromString(request.typeQuestion()));
        newQuestion.setThuTu(request.order());
        newQuestion.setBatBuoc(request.isRequired());
        newQuestion.setDieuKienHienThi(request.showIfAnswer());
        if (request.parentQuestionId() != null) {
            newQuestion.setCauHoiCha(
                    cauHoiRepository.findById(request.parentQuestionId())
                            .orElseThrow(() -> new NotFoundException("question", request.parentQuestionId()))
            );
        }
        newQuestion.setPhanMau(section);
        newQuestion.setBatBuoc(section.getBatBuoc());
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
                savedOption.getMaCauHoi(),
                data.optionText(),
                data.optionValue()
        );
    }
}
