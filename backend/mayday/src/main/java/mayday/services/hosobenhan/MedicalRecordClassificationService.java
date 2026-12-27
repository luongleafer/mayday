package mayday.services.hosobenhan;

import lombok.RequiredArgsConstructor;
import mayday.dto.*;
import mayday.dto.requests.ClassifyRecordRequestDto;
import mayday.dto.requests.CreateMedicalRecordRequestDto;
import mayday.dto.responses.ApiResponseEnum;
import mayday.dto.responses.ClassifyQuestionsResponseDto;
import mayday.dto.responses.ClassifyRecordResponseDto;
import mayday.dto.responses.CreateMedicalRecordResponseDto;
import mayday.entities.bieumaukham.CauHoi;
import mayday.entities.bieumaukham.LuaChon;
import mayday.entities.bieumaukham.MauBieu;
import mayday.entities.bieumaukham.PhanMau;
import mayday.entities.bieumaukham.TrangThaiMauType;
import mayday.entities.hosobenhan.BenhAnMayDayCap;
import mayday.entities.hosobenhan.BenhAnMayDayMan;
import mayday.entities.hosobenhan.HoSoBenhAn;
import mayday.entities.nguoi.BenhNhan;
import mayday.repositories.BenhNhanRepository;
import mayday.repositories.HoSoBenhAnRepository;
import mayday.repositories.MauBieuRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.OffsetDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

@Service
@RequiredArgsConstructor
public class MedicalRecordClassificationService {

    private final BenhNhanRepository benhNhanRepository;
    private final HoSoBenhAnRepository hoSoBenhAnRepository;
    private final MauBieuRepository mauBieuRepository;

    public static final String TMPL_URT_ACUTE = "TMPL_URT_ACUTE";
    public static final String TMPL_URT_CHRONIC = "TMPL_URT_CHRONIC";

    // ma_code ổn định trong mẫu PHAN_LOAI đang được phát hành.
    public static final String Q_DURATION_WEEKS = "THOI_GIAN_KEO_DAI";
    private static final String LEGACY_Q_DURATION_WEEKS = "duration_weeks";
    private static final String LEGACY_Q_PRIOR_EPISODES = "has_prior_episodes";
    private static final String LEGACY_Q_TREATED_BEFORE = "treated_before";
    private static final String LEGACY_Q_FAMILY_HISTORY = "family_history";
    private static final Set<String> LEGACY_QUESTION_IDS = Set.of(
            LEGACY_Q_DURATION_WEEKS,
            LEGACY_Q_PRIOR_EPISODES,
            LEGACY_Q_TREATED_BEFORE,
            LEGACY_Q_FAMILY_HISTORY
    );

    // =========================================================================
    // 1. medrec01: Lấy danh sách câu hỏi sàng lọc phân loại
    // Endpoint: GET /api/v1/medical_records/classify-questions
    // =========================================================================
    @Transactional(readOnly = true)
    public ClassifyQuestionsResponseDto getClassifyQuestions() {
        MauBieu form = findActiveClassificationForm();
        if (form == null) {
            return ClassifyQuestionsResponseDto.builder()
                    .code(ApiResponseEnum.NOT_FOUND.getCodeAsString())
                    .message(ApiResponseEnum.NOT_FOUND.getMessage())
                    .data(null)
                    .build();
        }

        List<ClassifyQuestionDto> questions = form.getSections().stream()
                .flatMap(section -> section.getQuestions().stream()
                        .map(question -> toClassifyQuestion(section, question)))
                .toList();

        return ClassifyQuestionsResponseDto.builder()
                .code(ApiResponseEnum.OK.getCodeAsString())
                .message(ApiResponseEnum.OK.getMessage())
                .data(questions)
                .build();
    }

    // =========================================================================
    // 2. medrec02: Xử lý câu trả lời & trả về template_id tương ứng
    // Endpoint: POST /api/v1/medical_records/classify
    // =========================================================================
    @Transactional(readOnly = true)
    public ClassifyRecordResponseDto classifyRecord(ClassifyRecordRequestDto request) {
        MauBieu form = findActiveClassificationForm();
        if (form == null) {
            return buildNotFoundResponse();
        }

        if (request == null || request.getAnswers() == null || request.getAnswers().isEmpty()) {
            return buildIncompleteResponse();
        }

        Map<String, CauHoi> questionsByCode = classificationQuestionsByCode(form);
        for (ClassifyRecordRequestDto.AnswerItem answer : request.getAnswers()) {
            if (answer == null || answer.getQuestionId() == null || answer.getQuestionId().isBlank()
                    || answer.getOptionValue() == null || answer.getOptionValue().isBlank()) {
                return buildIncompleteResponse();
            }

            String questionId = answer.getQuestionId().strip();
            if (isLegacyQuestionId(questionId)) {
                continue;
            }

            CauHoi question = questionsByCode.get(normalizeQuestionCode(questionId));
            if (question == null) {
                return buildNotFoundResponse();
            }
            List<LuaChon> options = question.getDanhSachLuaChon();
            if (options != null && !options.isEmpty()
                    && options.stream().noneMatch(option ->
                            option.getMaCode().equalsIgnoreCase(answer.getOptionValue().strip()))) {
                return buildInvalidValueResponse();
            }
        }

        // THOI_GIAN_KEO_DAI là câu bắt buộc để chọn mẫu cấp/mạn.
        ClassifyRecordRequestDto.AnswerItem durationAns = request.getAnswers().stream()
                .filter(a -> a != null && a.getQuestionId() != null
                        && (Q_DURATION_WEEKS.equalsIgnoreCase(a.getQuestionId().strip())
                        || LEGACY_Q_DURATION_WEEKS.equalsIgnoreCase(a.getQuestionId().strip())))
                .findFirst()
                .orElse(null);

        if (durationAns == null) {
            return buildIncompleteResponse();
        }

        boolean isChronic = false;
        String durationValue = durationAns.getOptionValue().strip();
        if (Q_DURATION_WEEKS.equalsIgnoreCase(durationAns.getQuestionId().strip())) {
            if ("TREN_6_TUAN".equalsIgnoreCase(durationValue)) {
                isChronic = true;
            } else if (!"DUOI_6_TUAN".equalsIgnoreCase(durationValue)) {
                return buildInvalidValueResponse();
            }
        } else {
            try {
                isChronic = Double.parseDouble(durationValue) >= 6.0;
            } catch (NumberFormatException exception) {
                return buildInvalidValueResponse();
            }
        }

        // Hỗ trợ qid cũ trong request đã phát hành trước khi medrec01 lấy từ schema.
        for (ClassifyRecordRequestDto.AnswerItem ans : request.getAnswers()) {
            if (ans != null && LEGACY_Q_PRIOR_EPISODES.equalsIgnoreCase(ans.getQuestionId())
                    && "true".equalsIgnoreCase(ans.getOptionValue())) {
                isChronic = true;
                break;
            }
        }

        String templateId = isChronic ? TMPL_URT_CHRONIC : TMPL_URT_ACUTE;
        String templateName = isChronic ? "Mẫu bệnh án Mề đay Mạn tính" : "Mẫu bệnh án Mề đay Cấp tính";

        ClassifyRecordResponseDto.TemplateData data = ClassifyRecordResponseDto.TemplateData.builder()
                .templateId(templateId)
                .templateName(templateName)
                .structure(buildTemplateStructure(templateId))
                .build();

        return ClassifyRecordResponseDto.builder()
                .code(ApiResponseEnum.OK.getCodeAsString())
                .message(ApiResponseEnum.OK.getMessage())
                .data(data)
                .build();
    }

    private ClassifyRecordResponseDto buildIncompleteResponse() {
        return ClassifyRecordResponseDto.builder()
                .code(ApiResponseEnum.NOT_ENOUGH_PARAMETER.getCodeAsString())
                .message(ApiResponseEnum.NOT_ENOUGH_PARAMETER.getMessage())
                .data(null)
                .build();
    }

    private ClassifyRecordResponseDto buildNotFoundResponse() {
        return ClassifyRecordResponseDto.builder()
                .code(ApiResponseEnum.NOT_FOUND.getCodeAsString())
                .message(ApiResponseEnum.NOT_FOUND.getMessage())
                .data(null)
                .build();
    }

    private ClassifyRecordResponseDto buildInvalidValueResponse() {
        return ClassifyRecordResponseDto.builder()
                .code(ApiResponseEnum.INVALID_PARAMETER_VALUE.getCodeAsString())
                .message(ApiResponseEnum.INVALID_PARAMETER_VALUE.getMessage())
                .data(null)
                .build();
    }

    private MauBieu findActiveClassificationForm() {
        return mauBieuRepository.findByLoaiMauAndTrangThai("PHAN_LOAI", TrangThaiMauType.DANG_DUNG)
                .orElse(null);
    }

    private Map<String, CauHoi> classificationQuestionsByCode(MauBieu form) {
        Map<String, CauHoi> questionsByCode = new LinkedHashMap<>();
        for (PhanMau section : form.getSections()) {
            for (CauHoi question : section.getQuestions()) {
                questionsByCode.put(normalizeQuestionCode(question.getMaCode()), question);
            }
        }
        return questionsByCode;
    }

    private ClassifyQuestionDto toClassifyQuestion(PhanMau section, CauHoi question) {
        List<LuaChon> choices = question.getDanhSachLuaChon();
        List<ClassifyQuestionDto.OptionItem> options = choices == null
                ? List.of()
                : choices.stream()
                        .map(choice -> ClassifyQuestionDto.OptionItem.builder()
                                .id(choice.getMaLuaChon())
                                .optionText(choice.getNoiDung())
                                .optionValue(choice.getMaCode())
                                .order(choice.getThuTu())
                                .build())
                        .toList();

        return ClassifyQuestionDto.builder()
                .questionId(question.getMaCode())
                .questionText(question.getNoiDung())
                .typeQuestion(question.getLoaiCauHoi() == null
                        ? null : question.getLoaiCauHoi().getStringValue())
                .sectionId(section.getMaPhan())
                .sectionTitle(section.getTieuDe())
                .sectionDescription(section.getMoTa())
                .questionOrder(question.getThuTu())
                .required(question.getBatBuoc())
                .unit(question.getDonVi())
                .minimumValue(question.getGiaTriNhoNhat())
                .maximumValue(question.getGiaTriLonNhat())
                .parentQuestionId(question.getCauHoiCha() == null
                        ? null : question.getCauHoiCha().getMaCode())
                .displayCondition(question.getDieuKienHienThi())
                .options(options)
                .build();
    }

    private boolean isLegacyQuestionId(String questionId) {
        return LEGACY_QUESTION_IDS.contains(questionId.toLowerCase(Locale.ROOT));
    }

    private String normalizeQuestionCode(String questionId) {
        return questionId.strip().toUpperCase(Locale.ROOT);
    }

    // =========================================================================
    // Cấu trúc Template mapping với các bảng vật lý tương ứng trong DB
    // =========================================================================
    public Map<String, Object> buildTemplateStructure(String templateId) {
        Map<String, Object> structure = new LinkedHashMap<>();
        structure.put("template_id", templateId);

        if (TMPL_URT_CHRONIC.equals(templateId)) {
            structure.put("sections", List.of(
                    Map.of(
                            "section_id", "benh_su_truoc",
                            "title", "Bệnh sử các đợt bệnh trước",
                            "fields", List.of("tung_co_dot_tuong_tu", "tuoi_khoi_phat", "so_dot_truoc", "da_tung_nhap_vien")
                    ),
                    Map.of(
                            "section_id", "dac_diem_san_phu",
                            "title", "Đặc điểm sẩn phù & Phù mạch mạn",
                            "fields", List.of("hien_tai_co_san_phu", "trong_dot_co_phu_mach", "diem_aas7")
                    ),
                    Map.of(
                            "section_id", "nghiem_phap",
                            "title", "Nghiệm pháp kích thích",
                            "fields", List.of("ngung_khang_histamine", "thoi_gian_ngung_histamine")
                    )
            ));
        } else {
            structure.put("sections", List.of(
                    Map.of(
                            "section_id", "sinh_ton_trieu_chung",
                            "title", "Dấu hiệu sinh tồn & Triệu chứng toàn thân",
                            "fields", List.of("tri_giac", "nhiet_do", "huyet_ap_tam_thu", "huyet_ap_tam_truong", "nhap_vien")
                    ),
                    Map.of(
                            "section_id", "ton_thuong_cap",
                            "title", "Chi tiết tổn thương cấp tính",
                            "fields", List.of("dang_ton_thuong", "so_luong_san_phu", "kich_thuoc_max_mm", "vi_tri")
                    ),
                    Map.of(
                            "section_id", "tinh_trang_nhiem_trung",
                            "title", "Tình trạng nhiễm trùng đi kèm",
                            "fields", List.of("ho_hap_ho", "ho_hap_dau_hong", "tiet_nieu_tieu_buot")
                    )
            ));
        }
        return structure;
    }

    @Transactional
    public CreateMedicalRecordResponseDto createMedicalRecord(CreateMedicalRecordRequestDto req) {
        if (req == null || req.getPatientId() == null) {
            throw new IllegalArgumentException("patient_id is required");
        }

        String templateId = req.getTemplateId();
        String loaiBenhAn;
        if ("TMPL_URT_ACUTE".equalsIgnoreCase(templateId)) {
            loaiBenhAn = "CAP";
        } else if ("TMPL_URT_CHRONIC".equalsIgnoreCase(templateId)) {
            loaiBenhAn = "MAN";
        } else {
            return CreateMedicalRecordResponseDto.builder()
                    .code(ApiResponseEnum.NOT_FOUND.getCodeAsString())
                    .message(ApiResponseEnum.NOT_FOUND.getMessage())
                    .data(null)
                    .build();
        }

        BenhNhan benhNhan = benhNhanRepository.findById(req.getPatientId())
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy bệnh nhân có ID: " + req.getPatientId()));

        HoSoBenhAn hoSo = HoSoBenhAn.builder()
                .benhNhan(benhNhan)
                .loaiBenhAn(loaiBenhAn)
                .trangThai("pending")
                .build();
        hoSo.getGenericRecordInformation().setThoiDiemKhamLanDau(OffsetDateTime.now());

        // Bóc tách mảng answers để lưu vào các cột tương ứng trong CSDL
        if (req.getAnswers() != null) {
            for (CreateMedicalRecordRequestDto.AnswerItem ans : req.getAnswers()) {
                String qId = ans.getQuestionId();
                String val = ans.getAnswerText() != null ? ans.getAnswerText()
                        : (ans.getAnswerValue() != null ? ans.getAnswerValue().toString() : null);

                if (qId != null && val != null) {
                    if (qId != null && (Q_DURATION_WEEKS.equalsIgnoreCase(qId)
                            || LEGACY_Q_DURATION_WEEKS.equalsIgnoreCase(qId))) {
                        try {
                            hoSo.getGenericRecordInformation().setThoiGianKhoiPhatTuan(new java.math.BigDecimal(val.trim()));
                        } catch (Exception ignored) {
                        }
                    } else if (qId != null && ("DA_DIEU_TRI_TRUOC_KHAM".equalsIgnoreCase(qId)
                            || LEGACY_Q_TREATED_BEFORE.equalsIgnoreCase(qId))) {
                        hoSo.getGenericRecordInformation().setDaDieuTriTruocKham(Boolean.parseBoolean(val.trim()) || "Có".equalsIgnoreCase(val.trim()));
                    } else if (qId != null && ("TIEN_SU_GIA_DINH".equalsIgnoreCase(qId)
                            || LEGACY_Q_FAMILY_HISTORY.equalsIgnoreCase(qId))) {
                        if (val.contains("Co") || val.contains("Có")) {
                            hoSo.getGenericRecordInformation().setTienSuGiaDinh("Co");
                        } else if (val.contains("Khong") || val.contains("Không")) {
                            hoSo.getGenericRecordInformation().setTienSuGiaDinh("Khong");
                        } else {
                            hoSo.getGenericRecordInformation().setTienSuGiaDinh("Khong ro");
                        }
                    }
                }
            }
        }

        // Gắn subtype để Hibernate Cascade tự động lưu cùng bảng cha
        if ("CAP".equals(loaiBenhAn)) {
            hoSo.setBenhAnMayDayCap(BenhAnMayDayCap.builder().hoSoBenhAn(hoSo).build());
        } else {
            hoSo.setBenhAnMayDayMan(BenhAnMayDayMan.builder().hoSoBenhAn(hoSo).build());
        }

        HoSoBenhAn savedHoSo = hoSoBenhAnRepository.save(hoSo);

        return CreateMedicalRecordResponseDto.builder()
                .code(ApiResponseEnum.OK.getCodeAsString())
                .message(ApiResponseEnum.OK.getMessage())
                .data(CreateMedicalRecordResponseDto.MedicalRecordData.builder()
                              .medicalRecordId(savedHoSo.getMaHoSo())
                              .patientId(benhNhan.getMaBenhNhan())
                              .templateId(templateId)
                              .status(savedHoSo.getTrangThai())
                              .createdAt(savedHoSo.getGenericRecordInformation().getThoiDiemKhamLanDau().toString())
                              .build())
                .build();
    }


}
