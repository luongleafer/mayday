package mayday.services.hosobenhan;

import lombok.RequiredArgsConstructor;
import mayday.dto.requests.MedicalRecordAnswersRequest;
import mayday.dto.responses.ApiResponseEnum;
import mayday.dto.responses.PreVisitAnswersResponse;
import mayday.dto.responses.QuestionOptionDTO;
import mayday.entities.bieumaukham.LoaiCauHoiType;
import mayday.exceptions.api.ApiException;
import mayday.exceptions.api.InvalidRequestException;
import mayday.exceptions.api.NotFoundException;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

@Service
@RequiredArgsConstructor
public class PreVisitFormService {
    public static final String FORM_TYPE = "TU_KHAI_TRUOC_KHAM";

    private final JdbcTemplate jdbcTemplate;
    private final ObjectMapper objectMapper;

    Optional<PreVisitAnswersResponse> read(long recordId, boolean editable, boolean allowUnstarted) {
        Optional<Form> existing = findForm(recordId);
        if (existing.isEmpty() && !allowUnstarted) {
            return Optional.empty();
        }
        Form form = existing.orElseGet(() -> new Form(null, activeTemplate(false), null));
        return Optional.of(readAnswers(form.templateId(), form.id(),
                editable && !"DA_NOP".equals(form.status()), "BENH_NHAN"));
    }

    PreVisitAnswersResponse readAnswers(Long templateId, Long formId, boolean editable, String respondent) {
        JsonNode values = formId == null ? objectMapper.createObjectNode() :
                objectMapper.readTree(jdbcTemplate.queryForObject(
                        "select cast(public.fn_doc_cau_tra_loi(?) as text)", String.class, formId));
        var answers = questions(templateId, respondent).values().stream()
                .map(question -> new PreVisitAnswersResponse.Item(
                        question.id(), question.code(), question.text(), question.type().getStringValue(),
                        question.required(), question.options(), values.get(question.code())))
                .toList();
        return new PreVisitAnswersResponse(templateId, formId, editable, answers);
    }

    // The caller holds a write lock on hosobenhan before entering this method.
    int save(long recordId, long patientId, MedicalRecordAnswersRequest request) {
        Form form = findForm(recordId).orElseGet(() -> new Form(null, activeTemplate(true), null));
        if ("DA_NOP".equals(form.status())) {
            throw closedForm();
        }
        Map<String, Object> values = answerValues(form.templateId(), request, "BENH_NHAN");
        Long formId = form.id();
        if (formId == null) {
            formId = jdbcTemplate.queryForObject("""
                    insert into public.phieutraloi (ma_mau, ma_benh_nhan, ma_ho_so, ma_nguoi_tra_loi)
                    values (?, ?, ?, ?)
                    returning ma_phieu
                    """, Long.class, form.templateId(), patientId, recordId, patientId);
        }
        return persistAnswers(formId, values);
    }

    Long submit(long recordId, long patientId) {
        Form form = findForm(recordId)
                .orElseThrow(() -> new NotFoundException("Pre-visit form for medical record", recordId));
        if ("DA_NOP".equals(form.status())) {
            throw closedForm();
        }
        jdbcTemplate.queryForList("select public.fn_nop_phieu(?)", form.id());
        return form.id();
    }

    Map<String, Object> answerValues(Long templateId, MedicalRecordAnswersRequest request, String respondent) {
        if (request.templateId() != null && !request.templateId().equals(templateId)) {
            throw new ApiException(HttpStatus.CONFLICT, ApiResponseEnum.INVALID_PARAMETER_VALUE,
                    "Mẫu phiếu đã thay đổi. Vui lòng tải lại.");
        }
        Map<Long, Question> questions = questions(templateId, respondent);
        Map<String, Question> byIdOrCode = new LinkedHashMap<>();
        for (Question question : questions.values()) {
            byIdOrCode.put(question.code(), question);
            byIdOrCode.put(question.id().toString(), question);
        }
        Map<String, Object> values = new LinkedHashMap<>();
        for (var answer : request.answers()) {
            Question question = byIdOrCode.get(answer.questionId());
            if (question == null || values.containsKey(question.code())) {
                throw new InvalidRequestException("Invalid or repeated question: " + answer.questionId());
            }
            values.put(question.code(), normalize(question, answer.value()));
        }
        return values;
    }

    int persistAnswers(Long formId, Map<String, Object> values) {
        return Objects.requireNonNull(jdbcTemplate.queryForObject(
                "select public.fn_luu_cau_tra_loi(?, cast(? as jsonb))", Integer.class,
                formId, objectMapper.writeValueAsString(values)));
    }

    public boolean patientHasTemplate(long patientId, long templateId) {
        return Boolean.TRUE.equals(jdbcTemplate.queryForObject("""
                select exists (select 1 from public.phieutraloi
                    where ma_mau = ? and loai_mau = ? and ma_benh_nhan = ?)
                """, Boolean.class, templateId, FORM_TYPE, patientId));
    }

    static ApiException closedForm() {
        return new ApiException(HttpStatus.CONFLICT, ApiResponseEnum.ACTION_DONE, "Phiếu đã khóa chỉnh sửa.");
    }

    private Optional<Form> findForm(long recordId) {
        return jdbcTemplate.query("""
                select ma_phieu, ma_mau, trang_thai from public.phieutraloi
                where ma_ho_so = ? and loai_mau = ? order by ma_phieu desc limit 1
                """, (row, index) -> new Form(row.getLong(1), row.getLong(2), row.getString(3)),
                recordId, FORM_TYPE).stream().findFirst();
    }

    private Long activeTemplate(boolean lock) {
        String query = """
                select ma_mau from public.maubieu
                where loai_mau = ? and ma_code = ? and trang_thai = 'DANG_DUNG'
                  and (pham_vi_chia_se is null or pham_vi_chia_se = 'CONG_KHAI')
                """;
        return jdbcTemplate.queryForList(lock ? query + " for share" : query, Long.class, FORM_TYPE, FORM_TYPE)
                .stream().findFirst().orElseThrow(() -> new NotFoundException("Published pre-visit template", FORM_TYPE));
    }

    private Map<Long, Question> questions(long templateId, String respondent) {
        Map<Long, Question> questions = new LinkedHashMap<>();
        jdbcTemplate.query("""
                select q.ma_cau_hoi, q.ma_code, q.noi_dung, q.loai_cau_hoi, q.bat_buoc,
                       q.gia_tri_nho_nhat, q.gia_tri_lon_nhat,
                       l.ma_lua_chon, l.noi_dung as option_text, l.ma_code as option_code, l.thu_tu as option_order
                from public.cauhoi q
                join public.phanmau p on p.ma_phan = q.ma_phan and p.ma_mau = q.ma_mau
                left join public.luachon l on l.ma_cau_hoi = q.ma_cau_hoi
                where q.ma_mau = ? and p.nguoi_tra_loi in (?, 'BAC_SI_HOAC_BENH_NHAN')
                order by p.thu_tu, q.thu_tu, l.thu_tu
                """, row -> {
            long id = row.getLong("ma_cau_hoi");
            Question question = questions.get(id);
            if (question == null) {
                question = new Question(id, row.getString("ma_code"), row.getString("noi_dung"),
                        LoaiCauHoiType.valueOf(row.getString("loai_cau_hoi")), row.getBoolean("bat_buoc"),
                        row.getBigDecimal("gia_tri_nho_nhat"), row.getBigDecimal("gia_tri_lon_nhat"), new ArrayList<>());
                questions.put(id, question);
            }
            Long optionId = row.getObject("ma_lua_chon", Long.class);
            if (optionId != null) {
                question.options().add(new QuestionOptionDTO(optionId, row.getString("option_text"),
                        row.getString("option_code"), row.getInt("option_order")));
            }
        }, templateId, respondent);
        return questions;
    }

    private Object normalize(Question question, JsonNode value) {
        if (value == null || value.isNull() || value.isString() && value.asString().isBlank()) {
            return null;
        }
        try {
            return switch (question.type()) {
                case CHU -> text(value).strip();
                case SO -> number(question, value);
                case NGAY -> LocalDate.parse(text(value).strip()).toString();
                case CO_KHONG -> value.isBoolean() ? value.asBoolean() : yesOrNo(text(value));
                case CHON_MOT -> option(question, text(value));
                case CHON_NHIEU -> {
                    var selections = value.isArray() ? value.values().stream().map(this::text)
                            : Arrays.stream(text(value).split(",", -1));
                    var options = selections.map(selection -> option(question, selection)).distinct().toList();
                    yield options.isEmpty() ? null : options;
                }
            };
        } catch (IllegalArgumentException | DateTimeParseException exception) {
            throw new InvalidRequestException("Invalid answer for " + question.code());
        }
    }

    private String text(JsonNode value) {
        if (!value.isString()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, ApiResponseEnum.INVALID_PARAMETER_TYPE, "Invalid answer type");
        }
        return value.asString();
    }

    private BigDecimal number(Question question, JsonNode value) {
        BigDecimal number = value.isNumber() ? value.decimalValue() : new BigDecimal(text(value).strip());
        if ((question.min() != null && number.compareTo(question.min()) < 0)
                || (question.max() != null && number.compareTo(question.max()) > 0)) {
            throw new IllegalArgumentException("Out of range");
        }
        return number;
    }

    private boolean yesOrNo(String value) {
        return switch (value.strip().toLowerCase(Locale.ROOT)) {
            case "true", "có", "co" -> true;
            case "false", "không", "khong" -> false;
            default -> throw new IllegalArgumentException("Expected a yes or no answer");
        };
    }

    private String option(Question question, String value) {
        String input = value.strip();
        return question.options().stream()
                .filter(option -> option.optionValue().equals(input) || option.optionText().equals(input))
                .findFirst().map(QuestionOptionDTO::optionValue)
                .orElseThrow(() -> new IllegalArgumentException("Unknown option"));
    }

    private record Form(Long id, Long templateId, String status) {
    }

    private record Question(Long id, String code, String text, LoaiCauHoiType type, boolean required,
                            BigDecimal min, BigDecimal max, List<QuestionOptionDTO> options) {
    }
}
