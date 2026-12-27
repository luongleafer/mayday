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
import mayday.entities.hosobenhan.GenericRecordInformation;
import mayday.entities.nguoi.BenhNhan;
import mayday.repositories.BenhNhanRepository;
import mayday.repositories.HoSoBenhAnRepository;
import mayday.repositories.MauBieuRepository;
import mayday.repositories.NhanVienRepository;
import org.springframework.security.core.Authentication;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.ObjectMapper;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.time.LocalDate;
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
    private final NhanVienRepository nhanVienRepository;
    private final JdbcTemplate jdbcTemplate;
    private final ObjectMapper objectMapper;

    public static final String TMPL_URT_ACUTE = "TMPL_URT_ACUTE";
    public static final String TMPL_URT_CHRONIC = "TMPL_URT_CHRONIC";
    private static final String CLASSIFICATION_RULE_VERSION = "MEDREC02_V1";

    // ma_code ổn định trong mẫu PHAN_LOAI đang được phát hành.
    public static final String Q_DURATION_WEEKS = "THOI_GIAN_KEO_DAI";
    private static final String LEGACY_Q_DURATION_WEEKS = "duration_weeks";
    private static final String LEGACY_Q_TREATED_BEFORE = "treated_before";
    private static final String LEGACY_Q_FAMILY_HISTORY = "family_history";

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
    @Transactional
    public ClassifyRecordResponseDto classifyRecord(ClassifyRecordRequestDto request) {
        return classifyRecord(request, null);
    }

    @Transactional
    public ClassifyRecordResponseDto classifyRecord(ClassifyRecordRequestDto request, Long responderId) {
        return classifyRecord(request, responderId, false);
    }

    @Transactional
    public ClassifyRecordResponseDto classifyRecord(
            ClassifyRecordRequestDto request,
            Long responderId,
            boolean patientSelfCreate
    ) {
        MauBieu form = findActiveClassificationForm();
        if (form == null) {
            return buildNotFoundResponse();
        }

        if (request == null || request.getAnswers() == null || request.getAnswers().isEmpty()) {
            return buildIncompleteResponse();
        }
        Long classificationPatientId = request.getPatientId();
        if (patientSelfCreate) {
            if (classificationPatientId != null && !classificationPatientId.equals(responderId)) {
                return buildInvalidValueResponse();
            }
            classificationPatientId = responderId;
        }
        if (classificationPatientId != null && !benhNhanRepository.existsById(classificationPatientId)) {
            return buildInvalidValueResponse();
        }

        Map<String, CauHoi> questionsByCode = classificationQuestionsByCode(form);
        Map<String, Object> answersByCode = new LinkedHashMap<>();
        Map<String, String> selectedOptionByCode = new LinkedHashMap<>();
        for (ClassifyRecordRequestDto.AnswerItem answer : request.getAnswers()) {
            if (answer == null || answer.getQuestionId() == null || answer.getQuestionId().isBlank()) {
                return buildIncompleteResponse();
            }

            String questionId = normalizeQuestionCode(answer.getQuestionId());
            CauHoi question = questionsByCode.get(questionId);
            if (question == null) {
                return buildNotFoundResponse();
            }
            Object rawValue = answer.getAnswerValue() != null ? answer.getAnswerValue() : answer.getOptionValue();
            if (rawValue == null || (rawValue instanceof String string && string.isBlank())) {
                if (Boolean.TRUE.equals(question.getBatBuoc())) return buildIncompleteResponse();
                continue;
            }
            if (answersByCode.containsKey(question.getMaCode())) {
                return buildInvalidValueResponse();
            }

            Object normalizedValue = normalizeAnswerValue(question, answer);
            if (normalizedValue == null) {
                return buildInvalidValueResponse();
            }
            answersByCode.put(question.getMaCode(), normalizedValue);
            if (question.getLoaiCauHoi() == mayday.entities.bieumaukham.LoaiCauHoiType.CHON_MOT) {
                selectedOptionByCode.put(question.getMaCode(), (String) normalizedValue);
            }
        }

        // Honor required root questions from the active schema form.
        for (CauHoi question : questionsByCode.values()) {
            if (Boolean.TRUE.equals(question.getBatBuoc())
                    && question.getMaCauHoiCha() == null
                    && !answersByCode.containsKey(question.getMaCode())) {
                return buildIncompleteResponse();
            }
        }

        // Stable schema codes drive the currently versioned clinical rule.
        String durationValue = selectedOptionByCode.get(Q_DURATION_WEEKS);
        if (durationValue == null) {
            return buildIncompleteResponse();
        }
        boolean isChronic;
        if ("TREN_6_TUAN".equalsIgnoreCase(durationValue)) {
            isChronic = true;
        } else if ("DUOI_6_TUAN".equalsIgnoreCase(durationValue)) {
            isChronic = false;
        } else {
            return buildInvalidValueResponse();
        }

        String templateId = isChronic ? TMPL_URT_CHRONIC : TMPL_URT_ACUTE;
        String templateName = isChronic ? "Mẫu bệnh án Mề đay Mạn tính" : "Mẫu bệnh án Mề đay Cấp tính";

        long classificationId = saveClassificationSubmission(
                answersByCode, isChronic ? "MAN" : "CAP", classificationPatientId, responderId);

        ClassifyRecordResponseDto.TemplateData data = ClassifyRecordResponseDto.TemplateData.builder()
                .classificationId(classificationId)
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

    private Object normalizeAnswerValue(CauHoi question, ClassifyRecordRequestDto.AnswerItem answer) {
        Object raw = answer.getAnswerValue() != null ? answer.getAnswerValue() : answer.getOptionValue();
        if (raw instanceof String string && string.isBlank()) {
            return null;
        }

        try {
            return switch (question.getLoaiCauHoi()) {
                case CHU -> raw.toString();
                case SO -> normalizeNumber(question, raw);
                case NGAY -> LocalDate.parse(raw.toString()).toString();
                case CO_KHONG -> normalizeBoolean(raw);
                case CHON_MOT -> normalizeSingleChoice(question, raw.toString());
                case CHON_NHIEU -> normalizeMultipleChoice(question, raw);
            };
        } catch (RuntimeException exception) {
            return null;
        }
    }

    private BigDecimal normalizeNumber(CauHoi question, Object raw) {
        BigDecimal value = new BigDecimal(raw.toString());
        if (question.getGiaTriNhoNhat() != null && value.compareTo(question.getGiaTriNhoNhat()) < 0) {
            throw new IllegalArgumentException("Number is below the question minimum");
        }
        if (question.getGiaTriLonNhat() != null && value.compareTo(question.getGiaTriLonNhat()) > 0) {
            throw new IllegalArgumentException("Number is above the question maximum");
        }
        return value;
    }

    private Boolean normalizeBoolean(Object raw) {
        if (raw instanceof Boolean value) return value;
        if ("true".equalsIgnoreCase(raw.toString())) return true;
        if ("false".equalsIgnoreCase(raw.toString())) return false;
        throw new IllegalArgumentException("Expected boolean answer");
    }

    private String normalizeSingleChoice(CauHoi question, String value) {
        return question.getDanhSachLuaChon().stream()
                .filter(option -> option.getMaCode().equalsIgnoreCase(value.strip()))
                .map(LuaChon::getMaCode)
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException("Unknown option code"));
    }

    private List<String> normalizeMultipleChoice(CauHoi question, Object raw) {
        if (!(raw instanceof List<?> values) || values.isEmpty()) {
            throw new IllegalArgumentException("Expected non-empty list of option codes");
        }
        return values.stream()
                .map(Object::toString)
                .map(value -> normalizeSingleChoice(question, value))
                .distinct()
                .toList();
    }

    private long saveClassificationSubmission(
            Map<String, Object> answers,
            String result,
            Long patientId,
            Long responderId
    ) {
        String json;
        try {
            json = objectMapper.writeValueAsString(answers);
        } catch (tools.jackson.core.JacksonException exception) {
            throw new IllegalStateException("Cannot encode classification answers", exception);
        }

        Long classificationId = jdbcTemplate.queryForObject(
                "select public.fn_tao_phieu_phanloai(?, ?)", Long.class, patientId, responderId);
        if (classificationId == null) {
            throw new IllegalStateException("Classification form was not created");
        }
        jdbcTemplate.queryForObject(
                "select public.fn_luu_cau_tra_loi(?, cast(? as jsonb))",
                Integer.class, classificationId, json);
        jdbcTemplate.query("select public.fn_nop_phieu_phan_loai(?, ?, ?)",
                resultSet -> null, classificationId, result, CLASSIFICATION_RULE_VERSION);
        return classificationId;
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
    public CreateMedicalRecordResponseDto createMedicalRecord(
            CreateMedicalRecordRequestDto req,
            Authentication authentication
    ) {
        if (req == null) return createError(ApiResponseEnum.NOT_ENOUGH_PARAMETER);

        Long actorId = authenticatedUserId(authentication);
        if (actorId == null) return createError(ApiResponseEnum.UNAUTHORIZED);
        boolean patientSelfCreate = hasRole(authentication, "PATIENT");
        boolean doctorCreate = hasRole(authentication, "DOCTOR");
        Long patientId = req.getPatientId();
        if (patientId == null && patientSelfCreate) patientId = actorId;
        if (patientId == null) return createError(ApiResponseEnum.NOT_ENOUGH_PARAMETER);

        String templateId = req.getTemplateId();
        String loaiBenhAn;
        if (TMPL_URT_ACUTE.equalsIgnoreCase(templateId)) {
            loaiBenhAn = "CAP";
        } else if (TMPL_URT_CHRONIC.equalsIgnoreCase(templateId)) {
            loaiBenhAn = "MAN";
        } else {
            return createError(ApiResponseEnum.NOT_FOUND);
        }

        BenhNhan benhNhan = benhNhanRepository.findById(patientId).orElse(null);
        if (benhNhan == null) return createError(ApiResponseEnum.INVALID_PARAMETER_VALUE);

        ClassificationSubmission classification = null;
        Set<String> classificationQuestionCodes = Set.of();
        if (req.getClassificationId() != null) {
            classification = findClassificationSubmission(req.getClassificationId());
            if (classification == null) return createError(ApiResponseEnum.NOT_FOUND);
            if (!"DA_NOP".equals(classification.status())) {
                return createError(ApiResponseEnum.INVALID_PARAMETER_VALUE);
            }
            if (classification.medicalRecordId() != null) {
                return createError(ApiResponseEnum.ACTION_DONE);
            }
            if (classification.patientId() != null && !classification.patientId().equals(patientId)) {
                return createError(ApiResponseEnum.INVALID_PARAMETER_VALUE);
            }
            if (patientSelfCreate && classification.responderId() != null
                    && !classification.responderId().equals(actorId)) {
                return createError(ApiResponseEnum.UNAUTHORIZED);
            }
            String expectedType = "MAN".equals(classification.suggestedType()) ? "MAN" : "CAP";
            if (!expectedType.equals(loaiBenhAn)) {
                return createError(ApiResponseEnum.INVALID_PARAMETER_VALUE);
            }
            if (doctorCreate && !nhanVienRepository.existsById(actorId)) {
                return createError(ApiResponseEnum.UNAUTHORIZED);
            }
            classificationQuestionCodes = findSubmittedClassificationQuestionCodes(req.getClassificationId());
        }

        GenericRecordInformation genericInfo = new GenericRecordInformation();
        genericInfo.setThoiDiemKhamLanDau(OffsetDateTime.now());
        if (!applyInitialAnswers(req.getAnswers(), genericInfo, classificationQuestionCodes)) {
            return createError(ApiResponseEnum.INVALID_PARAMETER_VALUE);
        }
        if ("Co".equals(genericInfo.getTienSuGiaDinh())
                && (genericInfo.getTienSuGiaDinhGhiRo() == null || genericInfo.getTienSuGiaDinhGhiRo().isBlank())) {
            return createError(ApiResponseEnum.NOT_ENOUGH_PARAMETER);
        }

        HoSoBenhAn hoSo = HoSoBenhAn.builder()
                .benhNhan(benhNhan)
                .loaiBenhAn(loaiBenhAn)
                .trangThai("pending")
                .genericRecordInformation(genericInfo)
                .build();
        if ("CAP".equals(loaiBenhAn)) {
            hoSo.setBenhAnMayDayCap(BenhAnMayDayCap.builder().hoSoBenhAn(hoSo).build());
        } else {
            hoSo.setBenhAnMayDayMan(BenhAnMayDayMan.builder().hoSoBenhAn(hoSo).build());
        }

        HoSoBenhAn savedHoSo = hoSoBenhAnRepository.save(hoSo);
        if (req.getClassificationId() != null) {
            if (doctorCreate) {
                jdbcTemplate.query("select public.fn_xac_nhan_phan_loai(?, ?, ?)",
                        resultSet -> null, req.getClassificationId(), savedHoSo.getMaHoSo(), actorId);
            } else {
                int linked = jdbcTemplate.update("""
                        update public.phieutraloi
                        set ma_ho_so = ?, ma_benh_nhan = ?
                        where ma_phieu = ? and ma_ho_so is null
                        """, savedHoSo.getMaHoSo(), benhNhan.getMaBenhNhan(), req.getClassificationId());
                if (linked != 1) throw new IllegalStateException("Classification was linked concurrently");
            }
        }

        return CreateMedicalRecordResponseDto.builder()
                .code(ApiResponseEnum.OK.getCodeAsString())
                .message(ApiResponseEnum.OK.getMessage())
                .data(CreateMedicalRecordResponseDto.MedicalRecordData.builder()
                        .medicalRecordId(savedHoSo.getMaHoSo())
                        .patientId(benhNhan.getMaBenhNhan())
                        .createdBy(actorId)
                        .templateId(templateId)
                        .status(savedHoSo.getTrangThai())
                        .createdAt(genericInfo.getThoiDiemKhamLanDau().toString())
                        .build())
                .build();
    }

    private record ClassificationSubmission(
            Long patientId,
            Long responderId,
            Long medicalRecordId,
            String status,
            String suggestedType
    ) {}

    private ClassificationSubmission findClassificationSubmission(Long classificationId) {
        return jdbcTemplate.query("""
                select p.ma_benh_nhan, p.ma_nguoi_tra_loi, p.ma_ho_so, p.trang_thai, f.ket_qua_goi_y
                from public.phieutraloi p
                join public.phieuphanloai f on f.ma_phieu = p.ma_phieu
                where p.ma_phieu = ? and p.loai_mau = 'PHAN_LOAI'
                for update of p
                """, resultSet -> resultSet.next()
                ? new ClassificationSubmission(
                        resultSet.getObject(1, Long.class),
                        resultSet.getObject(2, Long.class),
                        resultSet.getObject(3, Long.class),
                        resultSet.getString(4),
                        resultSet.getString(5))
                : null, classificationId);
    }

    private Set<String> findSubmittedClassificationQuestionCodes(Long classificationId) {
        return Set.copyOf(jdbcTemplate.queryForList("""
                select q.ma_code
                from public.cautraloi c
                join public.cauhoi q on q.ma_cau_hoi = c.ma_cau_hoi
                where c.ma_phieu = ?
                """, String.class, classificationId));
    }

    private boolean applyInitialAnswers(
            List<CreateMedicalRecordRequestDto.AnswerItem> answers,
            GenericRecordInformation info,
            Set<String> persistedClassificationQuestionCodes
    ) {
        if (answers == null) return true;
        Map<String, Object> values = new LinkedHashMap<>();
        for (CreateMedicalRecordRequestDto.AnswerItem answer : answers) {
            if (answer == null || answer.getQuestionId() == null || answer.getQuestionId().isBlank()) return false;
            String questionId = normalizeQuestionCode(answer.getQuestionId());
            Object value = answer.getAnswerText() != null ? answer.getAnswerText() : answer.getAnswerValue();
            if (value == null) return false;
            if (persistedClassificationQuestionCodes.contains(questionId)) continue;
            if (values.putIfAbsent(questionId, value) != null) return false;
        }

        try {
            for (Map.Entry<String, Object> entry : values.entrySet()) {
                String questionId = entry.getKey();
                String value = entry.getValue().toString().strip();
                switch (questionId) {
                    case "THOI_GIAN_KHOI_PHAT_TUAN", "THOIGIANKHOIPHATTUAN", LEGACY_Q_DURATION_WEEKS ->
                            info.setThoiGianKhoiPhatTuan(new BigDecimal(value));
                    case "DA_DIEU_TRI_TRUOC_KHAM", LEGACY_Q_TREATED_BEFORE ->
                            info.setDaDieuTriTruocKham(parseBoolean(value));
                    case "TIEN_SU_GIA_DINH", LEGACY_Q_FAMILY_HISTORY ->
                            info.setTienSuGiaDinh(normalizeFamilyHistory(value));
                    case "TIEN_SU_GIA_DINH_GHI_RO" -> info.setTienSuGiaDinhGhiRo(value);
                    default -> { return false; }
                }
            }
        } catch (RuntimeException exception) {
            return false;
        }
        return true;
    }

    private Boolean parseBoolean(String value) {
        if ("true".equalsIgnoreCase(value) || "co".equalsIgnoreCase(value) || "có".equalsIgnoreCase(value)) return true;
        if ("false".equalsIgnoreCase(value) || "khong".equalsIgnoreCase(value) || "không".equalsIgnoreCase(value)) return false;
        throw new IllegalArgumentException("Invalid boolean answer");
    }

    private String normalizeFamilyHistory(String value) {
        if ("CO".equalsIgnoreCase(value) || "CÓ".equalsIgnoreCase(value)) return "Co";
        if ("KHONG".equalsIgnoreCase(value) || "KHÔNG".equalsIgnoreCase(value)) return "Khong";
        if ("KHONG RO".equalsIgnoreCase(value) || "KHÔNG RÕ".equalsIgnoreCase(value)) return "Khong ro";
        throw new IllegalArgumentException("Invalid family history answer");
    }

    private CreateMedicalRecordResponseDto createError(ApiResponseEnum error) {
        return CreateMedicalRecordResponseDto.builder()
                .code(error.getCodeAsString())
                .message(error.getMessage())
                .data(null)
                .build();
    }

    private Long authenticatedUserId(Authentication authentication) {
        if (authentication == null || authentication.getName() == null) return null;
        try {
            return Long.parseLong(authentication.getName());
        } catch (NumberFormatException exception) {
            return null;
        }
    }

    private boolean hasRole(Authentication authentication, String role) {
        return authentication != null && authentication.getAuthorities().stream()
                .anyMatch(authority -> authority.getAuthority().equals("ROLE_" + role)
                        || authority.getAuthority().equals(role));
    }


}
