package mayday.services.hosobenhan;

import lombok.RequiredArgsConstructor;
import mayday.dto.ClassifyQuestionDto;
import mayday.dto.requests.ClassifyRecordRequestDto;
import mayday.dto.requests.CreateMedicalRecordRequestDto;
import mayday.dto.responses.ApiResponseEnum;
import mayday.dto.responses.ClassifyQuestionsResponseDto;
import mayday.dto.responses.ClassifyRecordResponseDto;
import mayday.dto.responses.CreateMedicalRecordResponseDto;
import mayday.entities.bieumaukham.TrangThaiMauType;
import mayday.entities.hosobenhan.BenhAnMayDayCap;
import mayday.entities.hosobenhan.BenhAnMayDayMan;
import mayday.entities.hosobenhan.HoSoBenhAn;
import mayday.entities.nguoi.BenhNhan;
import mayday.exceptions.api.ApiException;
import mayday.exceptions.api.InvalidRequestException;
import mayday.exceptions.api.MissingParameterException;
import mayday.exceptions.api.NotFoundException;
import mayday.repositories.BenhNhanRepository;
import mayday.repositories.CauHoiRepository;
import mayday.repositories.HoSoBenhAnRepository;
import mayday.repositories.MauBieuRepository;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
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
    private final CauHoiRepository cauHoiRepository;
    private final JdbcTemplate jdbcTemplate;
    private final ObjectMapper objectMapper;

    private static final String CLASSIFICATION_RULE_VERSION = "legacy-v1";
    private static final Set<String> STAFF_ROLES = Set.of("ROLE_ADMIN", "ROLE_DOCTOR", "ROLE_RECEPTIONIST");
    private static final BigDecimal CHRONIC_DURATION_WEEKS = BigDecimal.valueOf(6);

    public static final String TMPL_URT_ACUTE = "TMPL_URT_ACUTE";
    public static final String TMPL_URT_CHRONIC = "TMPL_URT_CHRONIC";

    // Khóa định danh câu hỏi đồng bộ giữa medrec01 và medrec02
    public static final String Q_DURATION_WEEKS = "duration_weeks";
    public static final String Q_PRIOR_EPISODES = "has_prior_episodes";
    public static final String Q_TREATED_BEFORE = "treated_before";
    public static final String Q_FAMILY_HISTORY = "family_history";

    // =========================================================================
    // 1. medrec01: Lấy danh sách câu hỏi sàng lọc phân loại
    // Endpoint: GET /api/v1/medical_records/classify-questions
    // =========================================================================
    @Transactional(readOnly = true)
    public ClassifyQuestionsResponseDto getClassifyQuestions() {
        var template = mauBieuRepository.findByLoaiMauAndTrangThai("PHAN_LOAI", TrangThaiMauType.DANG_DUNG)
                .orElseThrow(() -> new NotFoundException("Published classification template", "PHAN_LOAI"));
        List<ClassifyQuestionDto> questions = cauHoiRepository.findQuestionsWithOptionsByTemplateId(template.getMaMau())
                .stream()
                .map(ClassifyQuestionDto::from)
                .toList();

        return ClassifyQuestionsResponseDto.builder()
                .code(ApiResponseEnum.OK.getCodeAsString())
                .message(ApiResponseEnum.OK.getMessage())
                .classificationTemplateId(template.getMaMau())
                .classificationTemplateVersion(template.getPhienBan())
                .data(questions)
                .build();
    }

    // =========================================================================
    // 2. medrec02: Lưu và nộp phiếu phân loại.
    // =========================================================================
    @Transactional
    public ClassifyRecordResponseDto classifyRecord(ClassifyRecordRequestDto request, Authentication user) {
        if (request == null || request.getClassificationTemplateId() == null
                || request.getAnswers() == null || request.getAnswers().isEmpty()) {
            throw new MissingParameterException("classification_template_id and answers are required");
        }
        long actorId = resolveActorId(user);
        Long patientId = resolvePatientId(request.getPatientId(), user, actorId);
        if (!benhNhanRepository.existsById(patientId)) {
            throw new NotFoundException("Patient", patientId);
        }

        Long templateId = lockPublishedClassificationTemplate(request.getClassificationTemplateId());
        var questions = cauHoiRepository.findQuestionsWithOptionsByTemplateId(templateId);
        var answers = ClassificationAnswers.validate(questions, request.getAnswers());
        String suggestedType = suggestRecordType(answers);
        Long formId = jdbcTemplate.queryForObject(
                "select public.fn_tao_phieu_phan_loai(?, ?)", Long.class, patientId, actorId);
        jdbcTemplate.queryForObject("select public.fn_luu_cau_tra_loi(?, cast(? as jsonb))",
                Integer.class, formId, objectMapper.writeValueAsString(answers));
        jdbcTemplate.queryForList("select public.fn_nop_phieu_phan_loai(?, ?, ?)",
                formId, suggestedType, CLASSIFICATION_RULE_VERSION);

        boolean chronic = "MAN".equals(suggestedType);
        String recordTemplate = chronic ? TMPL_URT_CHRONIC : TMPL_URT_ACUTE;
        return ClassifyRecordResponseDto.builder()
                .code(ApiResponseEnum.OK.getCodeAsString())
                .message(ApiResponseEnum.OK.getMessage())
                .data(ClassifyRecordResponseDto.TemplateData.builder()
                        .classificationFormId(formId)
                        .suggestedType(suggestedType)
                        .ruleVersion(CLASSIFICATION_RULE_VERSION)
                        .templateId(recordTemplate)
                        .templateName(chronic ? "Mẫu bệnh án Mề đay Mạn tính" : "Mẫu bệnh án Mề đay Cấp tính")
                        .structure(buildTemplateStructure(recordTemplate))
                        .build())
                .build();
    }

    private Long lockPublishedClassificationTemplate(Long requestedTemplateId) {
        var activeTemplates = jdbcTemplate.queryForList("""
                select ma_mau from public.maubieu
                where loai_mau = 'PHAN_LOAI' and trang_thai = 'DANG_DUNG'
                for share
                """, Long.class);
        if (activeTemplates.isEmpty()) {
            throw new NotFoundException("Published classification template", "PHAN_LOAI");
        }
        Long activeTemplateId = activeTemplates.getFirst();
        if (!activeTemplateId.equals(requestedTemplateId)) {
            throw new ApiException(HttpStatus.CONFLICT, ApiResponseEnum.INVALID_PARAMETER_VALUE,
                    "Bộ câu hỏi phân loại đã thay đổi. Vui lòng tải lại.");
        }
        return activeTemplateId;
    }

    private long resolveActorId(Authentication user) {
        try {
            long actorId = Long.parseLong(user.getName());
            if (actorId > 0) {
                return actorId;
            }
        } catch (NumberFormatException exception) {
            // Only application account IDs can own or submit forms.
        }
        throw new ApiException(HttpStatus.UNAUTHORIZED, ApiResponseEnum.INVALID_TOKEN, null);
    }

    private Long resolvePatientId(Long requestedPatientId, Authentication user, long actorId) {
        var roles = user.getAuthorities().stream()
                .map(authority -> authority.getAuthority().toUpperCase(Locale.ROOT))
                .toList();
        if (roles.stream().anyMatch(STAFF_ROLES::contains)) {
            if (requestedPatientId == null) {
                throw new MissingParameterException("patient_id is required for staff submissions");
            }
            if (requestedPatientId <= 0) {
                throw new InvalidRequestException("Invalid patient_id");
            }
            return requestedPatientId;
        }
        if (roles.contains("ROLE_PATIENT") && (requestedPatientId == null || requestedPatientId == actorId)) {
            return actorId;
        }
        throw new ApiException(HttpStatus.FORBIDDEN, ApiResponseEnum.UNAUTHORIZED, "Cannot classify for this patient");
    }

    private String suggestRecordType(Map<String, JsonNode> answers) {
        JsonNode duration = answers.getOrDefault("THOI_GIAN_BENH_TUAN", answers.get("DURATION_WEEKS"));
        if (duration == null) {
            throw new MissingParameterException("Answer required for THOI_GIAN_BENH_TUAN or DURATION_WEEKS");
        }
        BigDecimal weeks;
        try {
            weeks = duration.isNumber() ? duration.decimalValue() : new BigDecimal(duration.asString());
        } catch (NumberFormatException exception) {
            throw new InvalidRequestException("Duration must be a number of weeks");
        }
        if (weeks.signum() < 0) {
            throw new InvalidRequestException("Duration cannot be negative");
        }
        JsonNode priorEpisodes = answers.get("HAS_PRIOR_EPISODES");
        boolean hadPriorEpisodes = priorEpisodes != null
                && (priorEpisodes.isBoolean() ? priorEpisodes.asBoolean()
                                              : "TRUE".equalsIgnoreCase(priorEpisodes.asString()));
        return (weeks.compareTo(CHRONIC_DURATION_WEEKS) >= 0 || hadPriorEpisodes) ? "MAN" : "CAP";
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
                    if (qId.contains(Q_DURATION_WEEKS)) {
                        try {
                            hoSo.getGenericRecordInformation().setThoiGianKhoiPhatTuan(new java.math.BigDecimal(val.trim()));
                        } catch (Exception ignored) {
                        }
                    } else if (qId.contains(Q_TREATED_BEFORE)) {
                        hoSo.getGenericRecordInformation().setDaDieuTriTruocKham(Boolean.parseBoolean(val.trim()) || "Có".equalsIgnoreCase(val.trim()));
                    } else if (qId.contains(Q_FAMILY_HISTORY)) {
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
