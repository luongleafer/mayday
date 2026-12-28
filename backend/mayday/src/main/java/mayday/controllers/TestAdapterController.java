package mayday.controllers;

import mayday.dto.ClassifyQuestionDto;
import mayday.services.hosobenhan.MedicalRecordClassificationService;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Profile;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Instant;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentLinkedDeque;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.Consumer;
import java.util.function.Function;

@Profile("test")
@RestController
@RequestMapping("/internal/test-adapter")
public class TestAdapterController {

    private static final String SECRET_HEADER = "X-Test-Adapter-Secret";
    private static final String DEFAULT_TEMPLATE_CATALOG = "BENH_AN";

    private final JdbcTemplate jdbcTemplate;
    private final JwtEncoder jwtEncoder;
    private final MedicalRecordClassificationService classificationService;
    private final TransactionTemplate transactionTemplate;
    private final String expectedSecret;

    private final AtomicLong sequence = new AtomicLong(1);
    private final Deque<Runnable> testFixtureCleanups = new ConcurrentLinkedDeque<>();
    private final Map<String, List<Long>> userLinkedRecordIds = new ConcurrentHashMap<>();
    private final Map<String, Runnable> fixtureCleanups = new ConcurrentHashMap<>();
    private final Set<Long> ephemeralDoctorIds = ConcurrentHashMap.newKeySet();

    public TestAdapterController(
            JdbcTemplate jdbcTemplate,
            JwtEncoder jwtEncoder,
            MedicalRecordClassificationService classificationService,
            PlatformTransactionManager transactionManager,
            @Value("${mayday.test-adapter.secret:}") String expectedSecret
    ) {
        this.jdbcTemplate = jdbcTemplate;
        this.jwtEncoder = jwtEncoder;
        this.classificationService = classificationService;
        this.transactionTemplate = new TransactionTemplate(transactionManager);
        this.expectedSecret = expectedSecret == null ? "" : expectedSecret;
    }

    // =========================================================================
    // 4.1 Base Database, Roles & User State
    // =========================================================================

    @PostMapping("/assertTestDatabase")
    public Map<String, Object> assertTestDatabase(
            @RequestHeader(value = SECRET_HEADER, required = false) String secret,
            @RequestBody Map<String, Object> body
    ) {
//        verifySecret(secret);
        String expected = optionalString(body, "expectedDatabaseName");
        String actual = currentDatabase();
        boolean isTestDb = expected != null && !expected.isBlank() && actual.equals(expected);
        return Map.of("isTestDatabase", isTestDb, "databaseName", actual);
    }

    @PostMapping("/getRoleIds")
    public Map<String, Object> getRoleIds(
            @RequestHeader(value = SECRET_HEADER, required = false) String secret,
            @RequestBody Map<String, Object> body
    ) {
        guard(secret, body);
        var result = jdbcTemplate.queryForList("SELECT ma_vai_tro, ten_vai_tro FROM vaitro");
        var returnedRoles = new LinkedHashMap<String, Object>();
        for (Map<String, Object> row : result) {
            String roleName = String.valueOf(row.get("ten_vai_tro"));
            int roleId = ((Number) row.get("ma_vai_tro")).intValue();
            returnedRoles.put(roleName, roleId);
            returnedRoles.putIfAbsent(roleName.toLowerCase(Locale.ROOT), roleId);
        }
        return returnedRoles;
    }

    @PostMapping("/promoteUser")
    public Map<String, Object> promoteUser(
            @RequestHeader(value = SECRET_HEADER, required = false) String secret,
            @RequestBody Map<String, Object> body
    ) {
        guard(secret, body);
        String phone = requireString(body, "phone");
        Long roleId = requireLong(body, "roleId");

        jdbcTemplate.update(
                "UPDATE taikhoan SET ma_vai_tro = ?, thoi_diem_cap_nhat = CURRENT_TIMESTAMP WHERE ten_dang_nhap = ?",
                roleId, phone
        );

        List<String> roleNames = jdbcTemplate.queryForList(
                "SELECT ten_vai_tro FROM vaitro WHERE ma_vai_tro = ?",
                String.class,
                roleId
        );
        boolean isPatientRole = !roleNames.isEmpty()
                && ("patient".equalsIgnoreCase(roleNames.getFirst())
                || "benh_nhan".equalsIgnoreCase(roleNames.getFirst()));
        if (!isPatientRole) {
            findPersonIdByPhone(phone).ifPresent(this::ensureNhanVienExists);
        }

        return Map.of("roleId", roleId);
    }

    @PostMapping("/deleteUser")
    public Map<String, Object> deleteUser(
            @RequestHeader(value = SECRET_HEADER, required = false) String secret,
            @RequestBody Map<String, Object> body
    ) {
        guard(secret, body);
        String phone = requireString(body, "phone");

        List<Long> linkedRecords = userLinkedRecordIds.remove(phone);
        if (linkedRecords != null) {
            for (Long recordId : linkedRecords) {
                deleteMedicalRecordCascade(recordId);
            }
        }

        Set<Long> personIds = new LinkedHashSet<>();
        personIds.addAll(jdbcTemplate.queryForList(
                "SELECT ma_nguoi FROM taikhoan WHERE ten_dang_nhap = ?",
                Long.class,
                phone
        ));
        personIds.addAll(jdbcTemplate.queryForList(
                "SELECT ma_nguoi FROM nguoi WHERE so_dien_thoai = ?",
                Long.class,
                phone
        ));

        for (Long personId : personIds) {
            deletePersonCascade(personId);
        }
        jdbcTemplate.update("DELETE FROM taikhoan WHERE ten_dang_nhap = ?", phone);

        return Map.of("deleted", true);
    }

    @PostMapping("/deleteTestRole")
    public Map<String, Object> deleteTestRole(
            @RequestHeader(value = SECRET_HEADER, required = false) String secret,
            @RequestBody Map<String, Object> body
    ) {
        guard(secret, body);
        String roleName = requireString(body, "name");
        List<Long> roleIds = jdbcTemplate.queryForList(
                "SELECT ma_vai_tro FROM vaitro WHERE ten_vai_tro = ?",
                Long.class,
                roleName
        );
        for (Long roleId : roleIds) {
            deleteRoleById(roleId);
        }
        return Map.of("deleted", true);
    }

    @PostMapping("/softDeleteUser")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void softDeleteUser(
            @RequestHeader(value = SECRET_HEADER, required = false) String secret,
            @RequestBody Map<String, Object> body
    ) {
        guard(secret, body);
        String phone = requireString(body, "phone");
        jdbcTemplate.update(
                "UPDATE taikhoan SET trang_thai_hoat_dong = false, thoi_diem_cap_nhat = CURRENT_TIMESTAMP WHERE ten_dang_nhap = ?",
                phone
        );
    }

    @PostMapping("/setUserActive")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void setUserActive(
            @RequestHeader(value = SECRET_HEADER, required = false) String secret,
            @RequestBody Map<String, Object> body
    ) {
        guard(secret, body);
        String phone = requireString(body, "phone");
        boolean isActive = parseBoolean(body.get("isActive"));
        jdbcTemplate.update(
                "UPDATE taikhoan SET trang_thai_hoat_dong = ?, thoi_diem_cap_nhat = CURRENT_TIMESTAMP WHERE ten_dang_nhap = ?",
                isActive, phone
        );
    }

    // =========================================================================
    // 4.2 JVM Runtime & Fault-Injection Hooks
    // =========================================================================

    @PostMapping("/getExpiredToken")
    public Map<String, Object> getExpiredToken(
            @RequestHeader(value = SECRET_HEADER, required = false) String secret,
            @RequestBody Map<String, Object> body
    ) {
        guard(secret, body);
        String phone = requireString(body, "phone");

        List<Map<String, Object>> rows = jdbcTemplate.queryForList(
                "SELECT t.ma_nguoi, v.ten_vai_tro " +
                        "FROM taikhoan t JOIN vaitro v ON t.ma_vai_tro = v.ma_vai_tro " +
                        "WHERE t.ten_dang_nhap = ?",
                phone
        );
        if (rows.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found: " + phone);
        }
        Map<String, Object> row = rows.getFirst();
        String subject = String.valueOf(row.get("ma_nguoi"));
        String roleName = String.valueOf(row.get("ten_vai_tro"));

        Instant now = Instant.now();
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .issuer("mayday")
                .issuedAt(now.minusSeconds(7200))
                .expiresAt(now.minusSeconds(3600))
                .subject(subject)
                .claim("role", roleName)
                .claim("scope", roleName)
                .build();

        String token = jwtEncoder.encode(JwtEncoderParameters.from(claims)).getTokenValue();
        return Map.of("token", token);
    }

    @PostMapping("/resetTestHooks")
    public ResponseEntity<Void> resetTestHooks(
            @RequestHeader(value = SECRET_HEADER, required = false) String secret,
            @RequestBody(required = false) Map<String, Object> body
    ) {
        guard(secret, body);
        return ResponseEntity.noContent().build();
    }

    // =========================================================================
    // 4.3 Weeks 1-3 Fixtures & Cleanup
    // =========================================================================

    @PostMapping("/prepareStaffFixture")
    public Map<String, Object> prepareStaffFixture(
            @RequestHeader(value = SECRET_HEADER, required = false) String secret,
            @RequestBody Map<String, Object> body
    ) {
        guard(secret, body);
        String tag = uniqueTag("staff");

        Long branchId = insertBranch("Test Branch " + tag, "Test Address " + tag, true);
        Long departmentId = insertDepartment("Test Dept " + tag, branchId);
        Long roomId = insertRoom("Test Room " + tag, departmentId);

        Long otherBranchId = insertBranch("Test Other Branch " + tag, "Test Other Address " + tag, true);
        Long otherBranchDepartmentId = insertDepartment("Test Other Branch Dept " + tag, otherBranchId);

        Long otherDepartmentId = insertDepartment("Test Other Dept " + tag, branchId);
        Long otherDepartmentRoomId = insertRoom("Test Other Dept Room " + tag, otherDepartmentId);

        Long deletedBranchId = insertBranch("Test Deleted Branch " + tag, "Test Deleted Address " + tag, false);
        Long deletedDepartmentId = insertDepartment("Test Deleted Dept " + tag, deletedBranchId);
        jdbcTemplate.update("DELETE FROM khoaphong WHERE ma_khoa_phong = ?", deletedDepartmentId);
        jdbcTemplate.update("DELETE FROM chinhanh WHERE ma_chi_nhanh = ?", deletedBranchId);

        testFixtureCleanups.push(() -> {
            deleteRoomCascade(roomId);
            deleteRoomCascade(otherDepartmentRoomId);
            deleteDepartmentCascade(departmentId);
            deleteDepartmentCascade(otherDepartmentId);
            deleteDepartmentCascade(otherBranchDepartmentId);
            deleteBranchCascade(branchId);
            deleteBranchCascade(otherBranchId);
        });

        Map<String, Object> response = new LinkedHashMap<>();
        response.put("branch_id", branchId);
        response.put("department_id", departmentId);
        response.put("room_id", roomId);
        response.put("other_branch_department_id", otherBranchDepartmentId);
        response.put("other_department_room_id", otherDepartmentRoomId);
        response.put("deleted_branch_id", deletedBranchId);
        response.put("deleted_department_id", deletedDepartmentId);
        return response;
    }

    @PostMapping("/cleanupTestFixtures")
    public Map<String, Object> cleanupTestFixtures(
            @RequestHeader(value = SECRET_HEADER, required = false) String secret,
            @RequestBody(required = false) Map<String, Object> body
    ) {
        guard(secret, body);
        Runnable action;
        while ((action = testFixtureCleanups.poll()) != null) {
            action.run();
        }
        userLinkedRecordIds.clear();
        return Map.of("cleaned", true);
    }

    @PostMapping("/prepareUserWithLinkedData")
    public Map<String, Object> prepareUserWithLinkedData(
            @RequestHeader(value = SECRET_HEADER, required = false) String secret,
            @RequestBody Map<String, Object> body
    ) {
        guard(secret, body);
        String phone = requireString(body, "phone");
        Long personId = findPersonIdByPhone(phone)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found: " + phone));

        ensureBenhNhanExists(personId);
        Long recordId = insertMedicalRecord(personId, "CAP", "pending", null, null);

        userLinkedRecordIds.computeIfAbsent(phone, ignored -> Collections.synchronizedList(new ArrayList<>()))
                .add(recordId);
        testFixtureCleanups.push(() -> deleteMedicalRecordCascade(recordId));

        return Map.of("ok", true);
    }

    @PostMapping("/prepareBranchDependencies")
    public Map<String, Object> prepareBranchDependencies(
            @RequestHeader(value = SECRET_HEADER, required = false) String secret,
            @RequestBody Map<String, Object> body
    ) {
        guard(secret, body);
        Long branchId = requireLong(body, "branchId");
        boolean withStaff = parseBoolean(body.get("withStaff"));
        String tag = uniqueTag("branchdep");

        Long departmentId = insertDepartment("Test Dep Dept " + tag, branchId);
        Long roomId = withStaff ? insertRoom("Test Dep Room " + tag, departmentId) : null;

        testFixtureCleanups.push(() -> {
            if (roomId != null) {
                deleteRoomCascade(roomId);
            }
            deleteDepartmentCascade(departmentId);
        });

        Map<String, Object> response = new LinkedHashMap<>();
        response.put("department_id", departmentId);
        response.put("room_id", roomId);
        return response;
    }

    @PostMapping("/cleanupWeek3Resources")
    public Map<String, Object> cleanupWeek3Resources(
            @RequestHeader(value = SECRET_HEADER, required = false) String secret,
            @RequestBody Map<String, Object> body
    ) {
        guard(secret, body);
        for (Long branchId : extractLongList(body, "branchIds")) {
            deleteBranchCascade(branchId);
        }
        for (Long roleId : extractLongList(body, "roleIds")) {
            deleteRoleById(roleId);
        }
        for (Long permissionId : extractLongList(body, "permissionIds")) {
            jdbcTemplate.update("DELETE FROM vaitroquyenhan WHERE ma_quyen_han = ?", permissionId);
            jdbcTemplate.update("DELETE FROM quyenhan WHERE ma_quyen_han = ?", permissionId);
        }
        return Map.of("cleaned", true);
    }

    @PostMapping("/restoreRolePermission")
    public Map<String, Object> restoreRolePermission(
            @RequestHeader(value = SECRET_HEADER, required = false) String secret,
            @RequestBody Map<String, Object> body
    ) {
        guard(secret, body);
        Long roleId = requireLong(body, "roleId");
        Long permissionId = requireLong(body, "permissionId");

        jdbcTemplate.update(
                "INSERT INTO vaitroquyenhan (ma_vai_tro, ma_quyen_han, thoi_diem_gan) " +
                        "VALUES (?, ?, CURRENT_TIMESTAMP) " +
                        "ON CONFLICT (ma_vai_tro, ma_quyen_han) DO NOTHING",
                roleId, permissionId
        );
        return Map.of("ok", true);
    }

    // =========================================================================
    // 4.4 Weeks 4-5 Fixtures & Cleanup
    // =========================================================================

    @PostMapping("/prepareWeek4OrganizationDependency")
    public Map<String, Object> prepareWeek4OrganizationDependency(
            @RequestHeader(value = SECRET_HEADER, required = false) String secret,
            @RequestBody Map<String, Object> body
    ) {
        guard(secret, body);
        String kind = requireString(body, "kind");

        if ("staff_department".equals(kind)) {
            Long departmentId = requireLong(body, "departmentId");
            Long branchId = findBranchIdByDepartment(departmentId);
            return createDisposableStaffFixture(branchId, departmentId, null);
        }
        if ("staff_room".equals(kind)) {
            Long roomId = requireLong(body, "roomId");
            Long departmentId = optionalLong(body, "departmentId");
            if (departmentId == null) {
                departmentId = findDepartmentIdByRoom(roomId);
            }
            Long branchId = departmentId != null ? findBranchIdByDepartment(departmentId) : null;
            return createDisposableStaffFixture(branchId, departmentId, roomId);
        }
        if ("template_tree".equals(kind)) {
            String codeTemplate = requireString(body, "codeTemplate");
            Long templateId = findTemplateIdByCodeOrId(codeTemplate);
            String tag = uniqueTag("w4tree");

            return executeAsDoctor(doctorId -> {
                Integer maxOrder = jdbcTemplate.queryForObject(
                        "SELECT COALESCE(MAX(thu_tu), 0) FROM phanmau WHERE ma_mau = ?",
                        Integer.class,
                        templateId
                );
                int baseOrder = maxOrder == null ? 0 : maxOrder;

                Long section1Id = insertSection(templateId, "Section 1 " + tag, baseOrder + 1, true, "BAC_SI");
                Long section2Id = insertSection(templateId, "Section 2 " + tag, baseOrder + 2, false, "BENH_NHAN");

                Long q1Id = insertQuestion(
                        templateId, section1Id, truncateCode("Q1_" + tag, 50),
                        "Question 1 " + tag, "CHON_MOT", true, 1
                );
                insertOption(q1Id, "CHON_MOT", truncateCode("OPT1_" + tag, 50), "Option 1", 1);
                insertOption(q1Id, "CHON_MOT", truncateCode("OPT2_" + tag, 50), "Option 2", 2);

                Long q2Id = insertQuestion(
                        templateId, section2Id, truncateCode("Q2_" + tag, 50),
                        "Question 2 " + tag, "CHU", false, 1
                );

                String fixtureId = newFixtureId("w4-tree");
                fixtureCleanups.put(fixtureId, () -> executeAsDoctorVoid(ignored -> {
                    deleteQuestionCascadeInternal(q1Id);
                    deleteQuestionCascadeInternal(q2Id);
                    deleteSectionCascadeInternal(section1Id);
                    deleteSectionCascadeInternal(section2Id);
                }));

                Map<String, Object> response = new LinkedHashMap<>();
                response.put("fixtureId", fixtureId);
                response.put("sectionIds", List.of(section1Id, section2Id));
                response.put("questionIds", List.of(q1Id, q2Id));
                return response;
            });
        }
        if ("template_in_use".equals(kind)) {
            String codeTemplate = requireString(body, "codeTemplate");
            Long templateId = findTemplateIdByCodeOrId(codeTemplate);
            String fixtureId = createTemplateUsageFixture("w4-inuse", templateId);
            return Map.of("fixtureId", fixtureId);
        }

        throw new ResponseStatusException(
                HttpStatus.BAD_REQUEST,
                "Unsupported prepareWeek4OrganizationDependency kind: " + kind
        );
    }

    @PostMapping("/cleanupWeek4OrganizationDependencies")
    public Map<String, Object> cleanupWeek4OrganizationDependencies(
            @RequestHeader(value = SECRET_HEADER, required = false) String secret,
            @RequestBody Map<String, Object> body
    ) {
        guard(secret, body);
        runFixtureCleanups(extractStringList(body, "fixtureIds"));
        return Map.of("cleaned", true);
    }

    @PostMapping("/prepareWeek5TemplateUsage")
    public Map<String, Object> prepareWeek5TemplateUsage(
            @RequestHeader(value = SECRET_HEADER, required = false) String secret,
            @RequestBody Map<String, Object> body
    ) {
        guard(secret, body);
        String codeTemplate = requireString(body, "codeTemplate");
        Long templateId = findTemplateIdByCodeOrId(codeTemplate);
        String fixtureId = createTemplateUsageFixture("w5-usage", templateId);
        return Map.of("fixtureIds", List.of(fixtureId));
    }

    @PostMapping("/cleanupWeek5Fixtures")
    public Map<String, Object> cleanupWeek5Fixtures(
            @RequestHeader(value = SECRET_HEADER, required = false) String secret,
            @RequestBody Map<String, Object> body
    ) {
        guard(secret, body);
        runFixtureCleanups(extractStringList(body, "fixtureIds"));
        return Map.of("cleaned", true);
    }

    // =========================================================================
    // 4.5 Weeks 6-9 Fixtures & Cleanup
    // =========================================================================

    @PostMapping("/prepareWeek6Fixtures")
    public Map<String, Object> prepareWeek6Fixtures(
            @RequestHeader(value = SECRET_HEADER, required = false) String secret,
            @RequestBody Map<String, Object> body
    ) {
        guard(secret, body);
        String uniquePrefix = requireString(body, "uniquePrefix");
        String tag = uniqueTag("w6");

        return executeAsDoctor(doctorId -> {
            String templateCode = truncateCode(uniquePrefix + "_ACT_" + tag, 50);
            String templateName = uniquePrefix + " Active Template " + tag;
            Long templateId = insertTemplate(templateCode, templateName, "NHAP", doctorId);
            Long sectionId = insertSection(templateId, uniquePrefix + " Section 1", 1, true, "BAC_SI");

            Long textQId = insertQuestion(
                    templateId, sectionId, truncateCode(uniquePrefix + "_TXT_" + tag, 50),
                    uniquePrefix + " Text Question", "CHU", true, 1
            );
            Long choiceQId = insertQuestion(
                    templateId, sectionId, truncateCode(uniquePrefix + "_OPT_" + tag, 50),
                    uniquePrefix + " Choice Question", "CHON_MOT", true, 2
            );
            Long choiceOptId = insertOption(
                    choiceQId, "CHON_MOT", truncateCode("OPT_" + tag, 50),
                    uniquePrefix + " Primary Option", 1
            );
            Long jsonQId = insertQuestion(
                    templateId, sectionId, truncateCode(uniquePrefix + "_JSON_" + tag, 50),
                    uniquePrefix + " JSON Question", "CHU", false, 3
            );
            Long foreignChoiceQId = insertQuestion(
                    templateId, sectionId, truncateCode(uniquePrefix + "_FOPT_" + tag, 50),
                    uniquePrefix + " Foreign Choice Question", "CHON_MOT", false, 4
            );
            Long foreignOptionId = insertOption(
                    foreignChoiceQId, "CHON_MOT", truncateCode("FOPT_" + tag, 50),
                    uniquePrefix + " Foreign Option", 1
            );
            publishTemplate(templateId);

            Long inactiveTemplateId = insertTemplate(
                    truncateCode(uniquePrefix + "_INACT_" + tag, 50),
                    uniquePrefix + " Inactive Template " + tag,
                    "NGUNG_DUNG",
                    doctorId
            );

            Long crossTemplateId = insertTemplate(
                    truncateCode(uniquePrefix + "_CROSS_" + tag, 50),
                    uniquePrefix + " Cross Template " + tag,
                    "NHAP",
                    doctorId
            );
            Long crossSectionId = insertSection(crossTemplateId, uniquePrefix + " Cross Section", 1, true, "BAC_SI");
            Long crossQuestionId = insertQuestion(
                    crossTemplateId, crossSectionId, truncateCode(uniquePrefix + "_CQ_" + tag, 50),
                    uniquePrefix + " Cross Question", "CHU", false, 1
            );
            publishTemplate(crossTemplateId);

            String fixtureId = newFixtureId("w6-fix");
            fixtureCleanups.put(fixtureId, () -> executeAsDoctorVoid(ignored -> {
                deleteTemplateCascadeInternal(templateId);
                deleteTemplateCascadeInternal(inactiveTemplateId);
                deleteTemplateCascadeInternal(crossTemplateId);
            }));

            List<Map<String, Object>> recordQuestions = List.of(
                    Map.of("question_id", textQId),
                    Map.of("question_id", choiceQId),
                    Map.of("question_id", jsonQId)
            );
            List<Map<String, Object>> recordAnswers = List.of(
                    Map.of("question_id", textQId, "answer_text", uniquePrefix + " sample text answer"),
                    Map.of("question_id", choiceQId, "question_option_id", choiceOptId),
                    Map.of("question_id", jsonQId, "answer_value", Map.of("key", uniquePrefix + "_value"))
            );

            var screening = classificationService.getClassifyQuestions();
            List<Map<String, Object>> screeningQuestions = buildScreeningQuestionsPayload(screening.getData());
            String durationQuestionId = screening.getData().stream()
                    .map(ClassifyQuestionDto::getQuestionId)
                    .filter(id -> "THOI_GIAN_BENH_TUAN".equals(id) || "DURATION_WEEKS".equals(id))
                    .findFirst().orElseThrow();
            List<Map<String, Object>> validAnswers = new ArrayList<>();
            validAnswers.add(Map.of("question_id", durationQuestionId, "option_value", 5));
            if (screening.getData().stream().anyMatch(q -> "HAS_PRIOR_EPISODES".equals(q.getQuestionId()))) {
                validAnswers.add(Map.of("question_id", "HAS_PRIOR_EPISODES", "option_value", false));
            }
            Map<String, Object> classification = new LinkedHashMap<>();
            classification.put("classificationTemplateId", screening.getClassificationTemplateId());
            classification.put("validAnswers", validAnswers);
            classification.put("noMatchAnswers", List.of(
                    Map.of("question_id", durationQuestionId, "option_value", "no_match_" + tag)
            ));

            Map<String, Object> absentValues = new LinkedHashMap<>();
            absentValues.put("medicalRecordId", nextAbsentId("hosobenhan", "ma_ho_so"));
            absentValues.put("patientId", nextAbsentId("nguoi", "ma_nguoi"));
            absentValues.put("templateId", nextAbsentId("maubieu", "ma_mau"));
            absentValues.put("questionId", nextAbsentId("cauhoi", "ma_cau_hoi"));
            absentValues.put("optionValue", "absent_opt_" + tag);

            Map<String, Object> templateMap = new LinkedHashMap<>();
            templateMap.put("id", templateId);
            templateMap.put("code", templateCode);
            templateMap.put("name", templateName);

            Map<String, Object> response = new LinkedHashMap<>();
            response.put("fixtureIds", List.of(fixtureId));
            response.put("template", templateMap);
            response.put("screeningQuestions", screeningQuestions);
            response.put("recordQuestions", recordQuestions);
            response.put("recordAnswers", recordAnswers);
            response.put("classification", classification);
            response.put("crossTemplateQuestionId", crossQuestionId);
            response.put("crossTemplateAnswer", Map.of(
                    "question_id", crossQuestionId,
                    "answer_text", uniquePrefix + " cross template answer"
            ));
            response.put("inactiveTemplateId", inactiveTemplateId);
            response.put("foreignQuestionOptionId", foreignOptionId);
            response.put("absentValues", absentValues);
            return response;
        });
    }

    @PostMapping("/prepareWeek6MedicalRecord")
    public Map<String, Object> prepareWeek6MedicalRecord(
            @RequestHeader(value = SECRET_HEADER, required = false) String secret,
            @RequestBody Map<String, Object> body
    ) {
        guard(secret, body);
        return createMedicalRecordFixture(body, true);
    }

    @PostMapping("/cleanupWeek6Fixtures")
    public Map<String, Object> cleanupWeek6Fixtures(
            @RequestHeader(value = SECRET_HEADER, required = false) String secret,
            @RequestBody Map<String, Object> body
    ) {
        guard(secret, body);
        for (Long recordId : extractLongList(body, "medicalRecordIds")) {
            deleteMedicalRecordCascade(recordId);
        }
        for (Long rawPatientId : extractLongList(body, "patientIds")) {
            Long patientId = resolvePersonIdIfExists(rawPatientId);
            if (patientId != null) {
                List<Long> recordIds = jdbcTemplate.queryForList(
                        "SELECT ma_ho_so FROM hosobenhan WHERE ma_benh_nhan = ?",
                        Long.class,
                        patientId
                );
                for (Long recordId : recordIds) {
                    deleteMedicalRecordCascade(recordId);
                }
                jdbcTemplate.update("DELETE FROM nhatkyuashangngay WHERE ma_benh_nhan = ?", patientId);
                jdbcTemplate.update("DELETE FROM chukytheodoiuas7 WHERE ma_benh_nhan = ?", patientId);
            }
        }
        runFixtureCleanups(extractStringList(body, "fixtureIds"));
        return Map.of("cleaned", true);
    }

    @PostMapping("/prepareWeek7Fixtures")
    public Map<String, Object> prepareWeek7Fixtures(
            @RequestHeader(value = SECRET_HEADER, required = false) String secret,
            @RequestBody Map<String, Object> body
    ) {
        guard(secret, body);
        String uniquePrefix = requireString(body, "uniquePrefix");
        String tag = uniqueTag("w7");

        return executeAsDoctor(doctorId -> {
            Long templateId = insertTemplate(
                    truncateCode(uniquePrefix + "_W7_" + tag, 50),
                    uniquePrefix + " Week 7 Template " + tag,
                    "NHAP",
                    doctorId
            );
            Long sectionId = insertSection(templateId, uniquePrefix + " Section", 1, true, "BAC_SI");

            Long choiceQId = insertQuestion(
                    templateId, sectionId, truncateCode(uniquePrefix + "_CH_" + tag, 50),
                    uniquePrefix + " Choice Question", "CHON_MOT", true, 1
            );
            Long choiceOptId = insertOption(
                    choiceQId, "CHON_MOT", truncateCode("CH_" + tag, 50),
                    uniquePrefix + " Choice Option", 1
            );
            Long textQId = insertQuestion(
                    templateId, sectionId, truncateCode(uniquePrefix + "_TX_" + tag, 50),
                    uniquePrefix + " Text Question", "CHU", false, 2
            );
            Long jsonQId = insertQuestion(
                    templateId, sectionId, truncateCode(uniquePrefix + "_JS_" + tag, 50),
                    uniquePrefix + " JSON Question", "CHU", false, 3
            );
            Long foreignQId = insertQuestion(
                    templateId, sectionId, truncateCode(uniquePrefix + "_FO_" + tag, 50),
                    uniquePrefix + " Foreign Choice Question", "CHON_MOT", false, 4
            );
            Long foreignOptId = insertOption(
                    foreignQId, "CHON_MOT", truncateCode("FO_" + tag, 50),
                    uniquePrefix + " Foreign Option", 1
            );

            Long absentQuestionId = nextAbsentId("cauhoi", "ma_cau_hoi");

            String fixtureId = newFixtureId("w7-fix");
            fixtureCleanups.put(fixtureId, () -> deleteTemplateCascade(templateId));

            Map<String, Object> questions = new LinkedHashMap<>();
            questions.put("choice", Map.of("question_id", choiceQId, "question_option_id", choiceOptId));
            questions.put("text", Map.of("question_id", textQId));
            questions.put("json", Map.of("question_id", jsonQId));
            questions.put("foreignOption", Map.of("question_id", foreignQId, "question_option_id", foreignOptId));

            Map<String, Object> response = new LinkedHashMap<>();
            response.put("fixtureIds", List.of(fixtureId));
            response.put("template", Map.of("id", templateId));
            response.put("questions", questions);
            response.put("absentQuestionId", absentQuestionId);
            return response;
        });
    }

    @PostMapping("/prepareWeek7MedicalRecord")
    public Map<String, Object> prepareWeek7MedicalRecord(
            @RequestHeader(value = SECRET_HEADER, required = false) String secret,
            @RequestBody Map<String, Object> body
    ) {
        guard(secret, body);
        return createMedicalRecordFixture(body, false);
    }

    @PostMapping("/cleanupWeek7Fixtures")
    public Map<String, Object> cleanupWeek7Fixtures(
            @RequestHeader(value = SECRET_HEADER, required = false) String secret,
            @RequestBody Map<String, Object> body
    ) {
        guard(secret, body);
        runFixtureCleanups(extractStringList(body, "fixtureIds"));
        return Map.of("cleaned", true);
    }

    @PostMapping("/prepareWeek8LesionPhoto")
    public Map<String, Object> prepareWeek8LesionPhoto(
            @RequestHeader(value = SECRET_HEADER, required = false) String secret,
            @RequestBody Map<String, Object> body
    ) {
        guard(secret, body);
        String uniquePrefix = optionalString(body, "uniquePrefix");
        String tag = uniqueTag(uniquePrefix == null || uniquePrefix.isBlank() ? "w8photo" : uniquePrefix);
        Long rawPatientId = optionalLong(body, "patientId");
        Long medicalRecordId = optionalLong(body, "medicalRecordId");
        Long episodeId = requireLong(body, "episodeId");
        Long locationId = requireLong(body, "locationId");

        if (medicalRecordId == null) {
            List<Long> ids = jdbcTemplate.queryForList(
                    "SELECT ma_ho_so_man FROM dottonthuongda WHERE ma_dot_ton_thuong_da = ? LIMIT 1",
                    Long.class,
                    episodeId
            );
            if (ids.isEmpty() || ids.getFirst() == null) {
                throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Medical record not found for episode: " + episodeId);
            }
            medicalRecordId = ids.getFirst();
        }

        Long accountId = null;
        if (rawPatientId != null) {
            Long personId = resolvePersonIdIfExists(rawPatientId);
            if (personId != null) {
                List<Long> accountIds = jdbcTemplate.queryForList(
                        "SELECT ma_tai_khoan FROM taikhoan WHERE ma_nguoi = ? LIMIT 1",
                        Long.class,
                        personId
                );
                if (!accountIds.isEmpty()) {
                    accountId = accountIds.getFirst();
                }
            }
        }

        String safeFile = tag.replaceAll("[^A-Za-z0-9._-]", "_");
        String fileName = safeFile + ".jpg";
        String storagePath = "test-fixtures/lesions/" + fileName;
        String fileUrl = "https://storage.mayday.test/lesions/" + fileName;

        Long attachmentId = Objects.requireNonNull(jdbcTemplate.queryForObject(
                "INSERT INTO tepdinhkem " +
                        "(ma_ho_so, ma_tai_khoan, ten_tep_goc, duong_dan_luu_tru, duong_dan_url, " +
                        "dinh_dang_tep, loai_phuong_tien, dung_luong_byte, phan_loai_muc_dich, mo_ta_tep) " +
                        "VALUES (?, ?, ?, ?, ?, 'image/jpeg', 'image', 1024, 'LESION_PHOTO', 'Test lesion photo') " +
                        "RETURNING ma_tep_dinh_kem",
                Long.class,
                medicalRecordId, accountId, fileName, storagePath, fileUrl
        ), "Failed to insert tepdinhkem");

        Long photoId = Objects.requireNonNull(jdbcTemplate.queryForObject(
                "INSERT INTO anhchuptonthuong " +
                        "(ma_tep_dinh_kem, ma_dot_ton_thuong_da, ma_vi_tri_ton_thuong, thoi_diem_chup, moc_tien_trien, url_anh) " +
                        "VALUES (?, ?, ?, CURRENT_TIMESTAMP, 'baseline', ?) " +
                        "RETURNING ma_anh",
                Long.class,
                attachmentId, episodeId, locationId, fileUrl
        ), "Failed to insert anhchuptonthuong");

        String fixtureId = newFixtureId("w8-photo");
        fixtureCleanups.put(fixtureId, () -> {
            jdbcTemplate.update("DELETE FROM anhchuptonthuong WHERE ma_anh = ?", photoId);
            jdbcTemplate.update("DELETE FROM tepdinhkem WHERE ma_tep_dinh_kem = ?", attachmentId);
        });

        Map<String, Object> response = new LinkedHashMap<>();
        response.put("fixtureId", fixtureId);
        response.put("attachmentId", attachmentId);
        response.put("fileUrl", fileUrl);
        return response;
    }

    @PostMapping("/cleanupWeek8Fixtures")
    public Map<String, Object> cleanupWeek8Fixtures(
            @RequestHeader(value = SECRET_HEADER, required = false) String secret,
            @RequestBody Map<String, Object> body
    ) {
        guard(secret, body);
        runFixtureCleanups(extractStringList(body, "fixtureIds"));
        return Map.of("cleaned", true);
    }

    // =========================================================================
    // 4.6 Week 10 Fixtures & Cleanup
    // =========================================================================

    @PostMapping("/prepareWeek10Fixtures")
    public Map<String, Object> prepareWeek10Fixtures(
            @RequestHeader(value = SECRET_HEADER, required = false) String secret,
            @RequestBody Map<String, Object> body
    ) {
        guard(secret, body);
        String uniquePrefix = optionalString(body, "uniquePrefix");
        String tag = uniqueTag("w10");
        String prefix = uniquePrefix == null || uniquePrefix.isBlank() ? "W10" : uniquePrefix;

        return executeAsDoctor(doctorId -> {
            Long templateId = insertTemplate(
                    truncateCode(prefix + "_" + tag, 50),
                    prefix + " Week 10 Template " + tag,
                    "DANG_DUNG",
                    doctorId
            );
            String fixtureId = newFixtureId("w10-tmpl");
            fixtureCleanups.put(fixtureId, () -> deleteTemplateCascade(templateId));

            return Map.of(
                    "fixtureIds", List.of(fixtureId),
                    "templateId", templateId
            );
        });
    }

    @PostMapping("/prepareWeek10MedicalRecord")
    public Map<String, Object> prepareWeek10MedicalRecord(
            @RequestHeader(value = SECRET_HEADER, required = false) String secret,
            @RequestBody Map<String, Object> body
    ) {
        guard(secret, body);
        return createMedicalRecordFixture(body, false);
    }

    @PostMapping("/prepareWeek10LabResult")
    public Map<String, Object> prepareWeek10LabResult(
            @RequestHeader(value = SECRET_HEADER, required = false) String secret,
            @RequestBody Map<String, Object> body
    ) {
        guard(secret, body);
        Long labRequestItemId = requireLong(body, "labRequestItemId");
        String resultValue = optionalString(body, "resultValue");
        Long rawConcludedBy = optionalLong(body, "concludedBy");
        String resultNote = optionalString(body, "resultNote");

        Long concludedBy = null;
        if (rawConcludedBy != null) {
            concludedBy = resolvePersonId(rawConcludedBy);
            ensureNhanVienExists(concludedBy);
        }

        jdbcTemplate.update(
                "INSERT INTO ketquaxetnghiem " +
                        "(ma_chi_tiet_xn, gia_tri_ket_qua, bac_si_ket_luan, ghi_chu_ket_qua, thoi_diem_tao, thoi_diem_cap_nhat) " +
                        "VALUES (?, ?, ?, ?, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP) " +
                        "ON CONFLICT (ma_chi_tiet_xn) DO UPDATE SET " +
                        "gia_tri_ket_qua = EXCLUDED.gia_tri_ket_qua, " +
                        "bac_si_ket_luan = EXCLUDED.bac_si_ket_luan, " +
                        "ghi_chu_ket_qua = EXCLUDED.ghi_chu_ket_qua, " +
                        "thoi_diem_cap_nhat = CURRENT_TIMESTAMP",
                labRequestItemId, resultValue, concludedBy, resultNote
        );

        return Map.of("ok", true);
    }

    @PostMapping("/cleanupWeek10Fixtures")
    public Map<String, Object> cleanupWeek10Fixtures(
            @RequestHeader(value = SECRET_HEADER, required = false) String secret,
            @RequestBody Map<String, Object> body
    ) {
        guard(secret, body);
        runFixtureCleanups(extractStringList(body, "fixtureIds"));
        return Map.of("cleaned", true);
    }

    // =========================================================================
    // Guards
    // =========================================================================

    private void guard(String secret, Map<String, Object> body) {
//        verifySecret(secret);
        verifyTestDatabase(body);
    }

    private void verifySecret(String provided) {
        if (!expectedSecret.isEmpty() && !MessageDigest.isEqual(
                expectedSecret.getBytes(StandardCharsets.UTF_8),
                Objects.toString(provided, "").getBytes(StandardCharsets.UTF_8)
        )) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Invalid test adapter secret");
        }
    }

    private void verifyTestDatabase(Map<String, Object> body) {
        String expected = optionalString(body, "expectedDatabaseName");
        String actual = currentDatabase();
        if (expected == null || expected.isBlank() || !actual.equals(expected)) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "Refusing to mutate non-test database: expected '" + expected + "', actual '" + actual + "'"
            );
        }
    }

    private String currentDatabase() {
        String actual = jdbcTemplate.queryForObject("SELECT current_database()", String.class);
        return actual == null ? "" : actual;
    }

    // =========================================================================
    // Fixture Creation Helpers
    // =========================================================================

    private Long insertBranch(String name, String address, boolean active) {
        Long id = jdbcTemplate.queryForObject(
                "INSERT INTO chinhanh (ten_chi_nhanh, dia_chi, so_dien_thoai, trang_thai, thoi_diem_tao, thoi_diem_cap_nhat) " +
                        "VALUES (?, ?, NULL, ?, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP) RETURNING ma_chi_nhanh",
                Long.class,
                name, address, active
        );
        return Objects.requireNonNull(id, "Failed to insert branch");
    }

    private Long insertDepartment(String name, Long branchId) {
        Long id = jdbcTemplate.queryForObject(
                "INSERT INTO khoaphong (ten_khoa_phong, loai_khoa, mo_ta, ma_chi_nhanh, thoi_diem_tao, thoi_diem_cap_nhat) " +
                        "VALUES (?, 'CHUYEN_KHOA', NULL, ?, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP) RETURNING ma_khoa_phong",
                Long.class,
                name, branchId
        );
        return Objects.requireNonNull(id, "Failed to insert department");
    }

    private Long insertRoom(String name, Long departmentId) {
        Long id = jdbcTemplate.queryForObject(
                "INSERT INTO phongkham (ten_phong_kham, mo_ta, ma_khoa_phong, thoi_diem_tao, thoi_diem_cap_nhat) " +
                        "VALUES (?, NULL, ?, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP) RETURNING ma_phong_kham",
                Long.class,
                name, departmentId
        );
        return Objects.requireNonNull(id, "Failed to insert room");
    }

    private Long insertTemplate(String code, String name, String status, Long doctorId) {
        String catalog = resolveTemplateCatalogCode();
        Long id = jdbcTemplate.queryForObject(
                "INSERT INTO maubieu " +
                        "(ma_code, phien_ban, loai_mau, ten_mau, mo_ta, trang_thai, ma_nguoi_tao, pham_vi_chia_se, " +
                        "thoi_diem_tao, thoi_diem_cap_nhat, thoi_diem_phat_hanh) " +
                        "VALUES (?, 1, ?, ?, ?, ?, ?, 'RIENG_TU', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, " +
                        "CASE WHEN ? = 'DANG_DUNG' THEN CURRENT_TIMESTAMP ELSE NULL END) " +
                        "RETURNING ma_mau",
                Long.class,
                code, catalog, name, "Test fixture template " + code, status, doctorId, status
        );
        return Objects.requireNonNull(id, "Failed to insert maubieu");
    }

    private void publishTemplate(Long templateId) {
        jdbcTemplate.update(
                "UPDATE maubieu SET trang_thai = 'DANG_DUNG', thoi_diem_phat_hanh = CURRENT_TIMESTAMP, " +
                        "thoi_diem_cap_nhat = CURRENT_TIMESTAMP WHERE ma_mau = ?",
                templateId
        );
    }

    private Long insertSection(Long templateId, String title, int order, boolean required, String respondent) {
        Long id = jdbcTemplate.queryForObject(
                "INSERT INTO phanmau (ma_mau, tieu_de, mo_ta, thu_tu, bat_buoc, nguoi_tra_loi) " +
                        "VALUES (?, ?, '', ?, ?, ?) RETURNING ma_phan",
                Long.class,
                templateId, title, order, required, respondent
        );
        return Objects.requireNonNull(id, "Failed to insert phanmau");
    }

    private Long insertQuestion(
            Long templateId,
            Long sectionId,
            String code,
            String text,
            String type,
            boolean required,
            int order
    ) {
        Long id = jdbcTemplate.queryForObject(
                "INSERT INTO cauhoi (ma_mau, ma_phan, ma_code, noi_dung, loai_cau_hoi, bat_buoc, thu_tu) " +
                        "VALUES (?, ?, ?, ?, ?, ?, ?) RETURNING ma_cau_hoi",
                Long.class,
                templateId, sectionId, code, text, type, required, order
        );
        return Objects.requireNonNull(id, "Failed to insert cauhoi");
    }

    private Long insertOption(Long questionId, String questionType, String code, String text, int order) {
        Long id = jdbcTemplate.queryForObject(
                "INSERT INTO luachon (ma_cau_hoi, loai_cau_hoi, ma_code, noi_dung, thu_tu) " +
                        "VALUES (?, ?, ?, ?, ?) RETURNING ma_lua_chon",
                Long.class,
                questionId, questionType, code, text, order
        );
        return Objects.requireNonNull(id, "Failed to insert luachon");
    }

    private String createTemplateUsageFixture(String prefix, Long templateId) {
        String phone = generateUniquePhone();
        Long patientId = Objects.requireNonNull(jdbcTemplate.queryForObject(
                "INSERT INTO nguoi (ho_ten, gioi_tinh, so_dien_thoai, thoi_diem_tao, thoi_diem_cap_nhat) " +
                        "VALUES (?, 'Nam', ?, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP) RETURNING ma_nguoi",
                Long.class,
                "Test Patient " + phone, phone
        ), "Failed to insert nguoi");
        ensureBenhNhanExists(patientId);

        Long recordId = insertMedicalRecord(patientId, "CAP", "pending", templateId, null);

        String fixtureId = newFixtureId(prefix);
        fixtureCleanups.put(fixtureId, () -> {
            deleteMedicalRecordCascade(recordId);
            deletePersonCascade(patientId);
        });
        return fixtureId;
    }

    private Map<String, Object> createDisposableStaffFixture(Long branchId, Long departmentId, Long roomId) {
        String phone = generateUniquePhone();
        Long roleId = findStaffRoleId();

        Long personId = Objects.requireNonNull(jdbcTemplate.queryForObject(
                "INSERT INTO nguoi (ho_ten, gioi_tinh, so_dien_thoai, thoi_diem_tao, thoi_diem_cap_nhat) " +
                        "VALUES (?, 'Nam', ?, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP) RETURNING ma_nguoi",
                Long.class,
                "Test Staff " + phone, phone
        ), "Failed to insert nguoi");

        jdbcTemplate.update(
                "INSERT INTO nhanvien (ma_nhan_vien, ma_chi_nhanh, ma_khoa_phong, ma_phong_kham) VALUES (?, ?, ?, ?)",
                personId, branchId, departmentId, roomId
        );

        Long accountId = Objects.requireNonNull(jdbcTemplate.queryForObject(
                "INSERT INTO taikhoan (ma_nguoi, ma_vai_tro, ten_dang_nhap, mat_khau_ma_hoa, trang_thai_hoat_dong, thoi_diem_tao, thoi_diem_cap_nhat) " +
                        "VALUES (?, ?, ?, '{noop}TestStaff123!', true, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP) RETURNING ma_tai_khoan",
                Long.class,
                personId, roleId, phone
        ), "Failed to insert taikhoan");

        String fixtureId = newFixtureId("w4-staff");
        fixtureCleanups.put(fixtureId, () -> deletePersonCascade(personId));

        Map<String, Object> response = new LinkedHashMap<>();
        response.put("fixtureId", fixtureId);
        response.put("staffId", accountId);
        return response;
    }

    private Map<String, Object> createMedicalRecordFixture(Map<String, Object> body, boolean includeRecordPayload) {
        Long rawPatientId = requireLong(body, "patientId");
        Long patientId = resolvePersonId(rawPatientId);
        String rawTemplateId = optionalString(body, "templateId");
        String status = optionalString(body, "status");
        if (status == null || status.isBlank()) {
            status = "pending";
        }
        Long rawAssignedDoctorId = optionalLong(body, "assignedDoctorId");
        Long rawCreatedBy = optionalLong(body, "createdBy");

        Long templatePk = resolveTemplateIdIfExists(rawTemplateId);
        String recordType = resolveRecordType(rawTemplateId, templatePk);

        Long createdBy = null;
        if (rawCreatedBy != null) {
            createdBy = resolvePersonIdIfExists(rawCreatedBy);
            if (createdBy != null) {
                ensureNhanVienExists(createdBy);
            }
        }

        ensureBenhNhanExists(patientId);
        Long recordId = insertMedicalRecord(patientId, recordType, status, templatePk, createdBy);

        Long assignedDoctorId = null;
        if (rawAssignedDoctorId != null) {
            assignedDoctorId = resolvePersonId(rawAssignedDoctorId);
            ensureNhanVienExists(assignedDoctorId);
            insertClinicSession(recordId, assignedDoctorId, recordType);
        }

        String fixtureId = newFixtureId("medrec");
        fixtureCleanups.put(fixtureId, () -> deleteMedicalRecordCascade(recordId));

        Map<String, Object> response = new LinkedHashMap<>();
        response.put("fixtureId", fixtureId);
        response.put("medicalRecordId", recordId);
        if (includeRecordPayload) {
            Map<String, Object> record = new LinkedHashMap<>();
            record.put("medical_record_id", recordId);
            record.put("patient_id", patientId);
            record.put("template_id", templatePk != null ? templatePk : rawTemplateId);
            record.put("status", status);
            record.put("assigned_doctor_id", assignedDoctorId);
            record.put("created_by", createdBy);
            response.put("record", record);
        }
        return response;
    }

    private Long insertMedicalRecord(
            Long patientId,
            String recordType,
            String status,
            Long templateId,
            Long createdBy
    ) {
        Long recordId;
        if (hasAutoGeneratedId("hosobenhan", "ma_ho_so")) {
            recordId = jdbcTemplate.queryForObject(
                    "INSERT INTO hosobenhan (ma_benh_nhan, loai_benh_an, trang_thai, ma_mau_ban_dau, ma_nguoi_tao, thoi_diem_kham_lan_dau) " +
                            "VALUES (?, ?, ?, ?, ?, CURRENT_TIMESTAMP) RETURNING ma_ho_so",
                    Long.class,
                    patientId, recordType, status, templateId, createdBy
            );
        } else {
            recordId = jdbcTemplate.queryForObject(
                    "SELECT COALESCE(MAX(ma_ho_so), 0) + 1 FROM hosobenhan",
                    Long.class
            );
            jdbcTemplate.update(
                    "INSERT INTO hosobenhan (ma_ho_so, ma_benh_nhan, loai_benh_an, trang_thai, ma_mau_ban_dau, ma_nguoi_tao, thoi_diem_kham_lan_dau) " +
                            "VALUES (?, ?, ?, ?, ?, ?, CURRENT_TIMESTAMP)",
                    recordId, patientId, recordType, status, templateId, createdBy
            );
        }
        Objects.requireNonNull(recordId, "Failed to insert hosobenhan");

        if ("MAN".equals(recordType)) {
            jdbcTemplate.update(
                    "INSERT INTO benhanmaydayman (ma_ho_so) VALUES (?) ON CONFLICT (ma_ho_so) DO NOTHING",
                    recordId
            );
            jdbcTemplate.update(
                    "INSERT INTO benhsucacdotbenhtruoc (ma_ho_so) VALUES (?)",
                    recordId
            );
            jdbcTemplate.update(
                    "INSERT INTO tiensubanthan (ma_ho_so) VALUES (?)",
                    recordId
            );
        } else {
            jdbcTemplate.update(
                    "INSERT INTO benhanmaydaycap (ma_ho_so, thoi_diem_cap_nhat) VALUES (?, CURRENT_TIMESTAMP) ON CONFLICT (ma_ho_so) DO NOTHING",
                    recordId
            );
            jdbcTemplate.update(
                    "INSERT INTO tinhtrangnhiemtrung (ma_ho_so) VALUES (?)",
                    recordId
            );
        }
        return recordId;
    }

    private Long insertClinicSession(Long recordId, Long doctorId, String recordType) {
        Long sessionId;
        if (hasAutoGeneratedId("phienkham", "ma_phien_kham")) {
            sessionId = jdbcTemplate.queryForObject(
                    "INSERT INTO phienkham (ma_ho_so, ma_bac_si, loai_benh_an, ngay_kham, lan_kham_thu, loai_phien_kham) " +
                            "VALUES (?, ?, ?, CURRENT_DATE, 1, ?) RETURNING ma_phien_kham",
                    Long.class,
                    recordId, doctorId, recordType, recordType
            );
        } else {
            sessionId = jdbcTemplate.queryForObject(
                    "SELECT COALESCE(MAX(ma_phien_kham), 0) + 1 FROM phienkham",
                    Long.class
            );
            jdbcTemplate.update(
                    "INSERT INTO phienkham (ma_phien_kham, ma_ho_so, ma_bac_si, loai_benh_an, ngay_kham, lan_kham_thu, loai_phien_kham) " +
                            "VALUES (?, ?, ?, ?, CURRENT_DATE, 1, ?)",
                    sessionId, recordId, doctorId, recordType, recordType
            );
        }
        Objects.requireNonNull(sessionId, "Failed to insert phienkham");

        if ("MAN".equals(recordType)) {
            jdbcTemplate.update(
                    "INSERT INTO phienkhamman (ma_phien_kham) VALUES (?) ON CONFLICT (ma_phien_kham) DO NOTHING",
                    sessionId
            );
        } else {
            jdbcTemplate.update(
                    "INSERT INTO phienkhamcap (ma_phien_kham) VALUES (?) ON CONFLICT (ma_phien_kham) DO NOTHING",
                    sessionId
            );
        }
        return sessionId;
    }

    private List<Map<String, Object>> buildScreeningQuestionsPayload(List<ClassifyQuestionDto> questions) {
        if (questions == null) {
            return List.of();
        }
        List<Map<String, Object>> result = new ArrayList<>();
        for (ClassifyQuestionDto q : questions) {
            List<Map<String, Object>> options = new ArrayList<>();
            if (q.getOptions() != null) {
                for (ClassifyQuestionDto.OptionItem opt : q.getOptions()) {
                    Map<String, Object> optMap = new LinkedHashMap<>();
                    optMap.put("id", opt.getId());
                    optMap.put("option_text", opt.getOptionText());
                    optMap.put("option_value", opt.getOptionValue());
                    options.add(optMap);
                }
            }
            Map<String, Object> qMap = new LinkedHashMap<>();
            qMap.put("question_id", q.getQuestionId());
            qMap.put("question_text", q.getQuestionText());
            qMap.put("type_question", q.getTypeQuestion());
            qMap.put("options", options);
            result.add(qMap);
        }
        return result;
    }

    // =========================================================================
    // Cascade Cleanup Helpers (Idempotent, Reverse FK Order)
    // =========================================================================

    private void runFixtureCleanups(List<String> fixtureIds) {
        for (String fixtureId : fixtureIds) {
            Runnable action = fixtureCleanups.remove(fixtureId);
            if (action != null) {
                action.run();
            }
        }
    }

    private void deleteQuestionCascade(Long questionId) {
        if (questionId == null) {
            return;
        }
        executeAsDoctorVoid(ignored -> deleteQuestionCascadeInternal(questionId));
    }

    private void deleteQuestionCascadeInternal(Long questionId) {
        if (questionId == null) {
            return;
        }
        jdbcTemplate.update("UPDATE cauhoi SET ma_cau_hoi_cha = NULL WHERE ma_cau_hoi_cha = ?", questionId);
        jdbcTemplate.update("DELETE FROM luachon WHERE ma_cau_hoi = ?", questionId);
        jdbcTemplate.update("DELETE FROM cauhoi WHERE ma_cau_hoi = ?", questionId);
    }

    private void deleteSectionCascade(Long sectionId) {
        if (sectionId == null) {
            return;
        }
        executeAsDoctorVoid(ignored -> deleteSectionCascadeInternal(sectionId));
    }

    private void deleteSectionCascadeInternal(Long sectionId) {
        if (sectionId == null) {
            return;
        }
        List<Long> questionIds = jdbcTemplate.queryForList(
                "SELECT ma_cau_hoi FROM cauhoi WHERE ma_phan = ?",
                Long.class,
                sectionId
        );
        for (Long questionId : questionIds) {
            deleteQuestionCascadeInternal(questionId);
        }
        jdbcTemplate.update("DELETE FROM phanmau WHERE ma_phan = ?", sectionId);
    }

    private void deleteTemplateCascade(Long templateId) {
        if (templateId == null) {
            return;
        }
        executeAsDoctorVoid(ignored -> deleteTemplateCascadeInternal(templateId));
    }

    private void deleteTemplateCascadeInternal(Long templateId) {
        if (templateId == null) {
            return;
        }
        List<Long> creators = jdbcTemplate.queryForList(
                "SELECT ma_nguoi_tao FROM maubieu WHERE ma_mau = ? AND ma_nguoi_tao IS NOT NULL",
                Long.class,
                templateId
        );
        List<Long> recordIds = jdbcTemplate.queryForList(
                "SELECT ma_ho_so FROM hosobenhan WHERE ma_mau_ban_dau = ?",
                Long.class,
                templateId
        );
        for (Long recordId : recordIds) {
            deleteMedicalRecordCascade(recordId);
        }
        jdbcTemplate.update(
                "UPDATE maubieu SET trang_thai = 'NHAP', thoi_diem_cap_nhat = CURRENT_TIMESTAMP WHERE ma_mau = ?",
                templateId
        );
        List<Long> sectionIds = jdbcTemplate.queryForList(
                "SELECT ma_phan FROM phanmau WHERE ma_mau = ?",
                Long.class,
                templateId
        );
        for (Long sectionId : sectionIds) {
            deleteSectionCascadeInternal(sectionId);
        }
        jdbcTemplate.update("DELETE FROM maubieu WHERE ma_mau = ?", templateId);

        for (Long creatorId : creators) {
            cleanupEphemeralDoctorIfUnused(creatorId);
        }
    }

    private void deleteMedicalRecordCascade(Long recordId) {
        if (recordId == null) {
            return;
        }
        jdbcTemplate.update(
                "DELETE FROM ketquaxetnghiem WHERE ma_chi_tiet_xn IN (" +
                        "SELECT ct.ma_chi_tiet_xn FROM chitietphieuxetnghiem ct " +
                        "JOIN phieuyeucauxetnghiem p ON ct.ma_phieu_xet_nghiem = p.ma_phieu_xet_nghiem " +
                        "WHERE p.ma_ho_so = ?)",
                recordId
        );
        jdbcTemplate.update(
                "DELETE FROM chitietphieuxetnghiem WHERE ma_phieu_xet_nghiem IN (" +
                        "SELECT ma_phieu_xet_nghiem FROM phieuyeucauxetnghiem WHERE ma_ho_so = ?)",
                recordId
        );
        jdbcTemplate.update("DELETE FROM phieuyeucauxetnghiem WHERE ma_ho_so = ?", recordId);

        jdbcTemplate.update(
                "DELETE FROM chitietdonthuoc WHERE ma_don_thuoc IN (" +
                        "SELECT ma_don_thuoc FROM donthuoc WHERE ma_ho_so = ?)",
                recordId
        );
        jdbcTemplate.update("DELETE FROM donthuoc WHERE ma_ho_so = ?", recordId);

        jdbcTemplate.update("DELETE FROM nhatkyuashangngay WHERE ma_ho_so_man = ?", recordId);

        // Lesion photos, locations, episodes, and attachments
        jdbcTemplate.update(
                "DELETE FROM anhchuptonthuong WHERE ma_tep_dinh_kem IN (" +
                        "SELECT ma_tep_dinh_kem FROM tepdinhkem WHERE ma_ho_so = ?) " +
                        "OR ma_dot_ton_thuong_da IN (" +
                        "SELECT ma_dot_ton_thuong_da FROM dottonthuongda WHERE ma_ho_so_man = ?) " +
                        "OR ma_vi_tri_ton_thuong IN (" +
                        "SELECT vt.ma_vi_tri_ton_thuong FROM vitritonthuong vt " +
                        "JOIN dottonthuongda d ON vt.ma_dot_ton_thuong_da = d.ma_dot_ton_thuong_da " +
                        "WHERE d.ma_ho_so_man = ?)",
                recordId, recordId, recordId
        );
        jdbcTemplate.update(
                "DELETE FROM vitritonthuong WHERE ma_dot_ton_thuong_da IN (" +
                        "SELECT ma_dot_ton_thuong_da FROM dottonthuongda WHERE ma_ho_so_man = ?)",
                recordId
        );
        jdbcTemplate.update("DELETE FROM dottonthuongda WHERE ma_ho_so_man = ?", recordId);
        jdbcTemplate.update("DELETE FROM tepdinhkem WHERE ma_ho_so = ?", recordId);

        jdbcTemplate.update(
                "DELETE FROM chitiettonthuongcaptinh WHERE ma_phien_kham IN (" +
                        "SELECT ma_phien_kham FROM phienkham WHERE ma_ho_so = ?)",
                recordId
        );
        jdbcTemplate.update(
                "DELETE FROM chitiettonthuongsanphu WHERE ma_phien_kham IN (" +
                        "SELECT ma_phien_kham FROM phienkham WHERE ma_ho_so = ?)",
                recordId
        );
        jdbcTemplate.update(
                "DELETE FROM dauhieusinhton WHERE ma_phien_kham IN (" +
                        "SELECT ma_phien_kham FROM phienkham WHERE ma_ho_so = ?)",
                recordId
        );
        jdbcTemplate.update(
                "DELETE FROM phienkhamcap WHERE ma_phien_kham IN (" +
                        "SELECT ma_phien_kham FROM phienkham WHERE ma_ho_so = ?)",
                recordId
        );
        jdbcTemplate.update(
                "DELETE FROM phienkhamman WHERE ma_phien_kham IN (" +
                        "SELECT ma_phien_kham FROM phienkham WHERE ma_ho_so = ?)",
                recordId
        );
        jdbcTemplate.update("DELETE FROM phienkham WHERE ma_ho_so = ?", recordId);

        jdbcTemplate.update("DELETE FROM tinhtrangnhiemtrung WHERE ma_ho_so = ?", recordId);
        jdbcTemplate.update("DELETE FROM tiensubanthan WHERE ma_ho_so = ?", recordId);
        jdbcTemplate.update("DELETE FROM benhsucacdotbenhtruoc WHERE ma_ho_so = ?", recordId);
        jdbcTemplate.update("DELETE FROM hoancanhkhoiphatdiung WHERE ma_ho_so = ?", recordId);
        jdbcTemplate.update("DELETE FROM benhanmaydaycap WHERE ma_ho_so = ?", recordId);
        jdbcTemplate.update("DELETE FROM benhanmaydayman WHERE ma_ho_so = ?", recordId);
        jdbcTemplate.update("DELETE FROM hosobenhan WHERE ma_ho_so = ?", recordId);
    }

    private void deletePersonCascade(Long personId) {
        if (personId == null) {
            return;
        }
        List<Long> ownedRecords = jdbcTemplate.queryForList(
                "SELECT ma_ho_so FROM hosobenhan WHERE ma_benh_nhan = ?",
                Long.class,
                personId
        );
        for (Long recordId : ownedRecords) {
            deleteMedicalRecordCascade(recordId);
        }

        // Clean any lesion rows attached directly to this patient
        jdbcTemplate.update(
                "DELETE FROM anhchuptonthuong WHERE ma_dot_ton_thuong_da IN (" +
                        "SELECT ma_dot_ton_thuong_da FROM dottonthuongda WHERE ma_benh_nhan = ?) " +
                        "OR ma_vi_tri_ton_thuong IN (" +
                        "SELECT vt.ma_vi_tri_ton_thuong FROM vitritonthuong vt " +
                        "JOIN dottonthuongda d ON vt.ma_dot_ton_thuong_da = d.ma_dot_ton_thuong_da " +
                        "WHERE d.ma_benh_nhan = ?)",
                personId, personId
        );
        jdbcTemplate.update(
                "DELETE FROM vitritonthuong WHERE ma_dot_ton_thuong_da IN (" +
                        "SELECT ma_dot_ton_thuong_da FROM dottonthuongda WHERE ma_benh_nhan = ?)",
                personId
        );
        jdbcTemplate.update("DELETE FROM dottonthuongda WHERE ma_benh_nhan = ?", personId);

        // Remove lab results/requests, prescriptions, and sessions created by this staff user
        jdbcTemplate.update("UPDATE ketquaxetnghiem SET bac_si_ket_luan = NULL WHERE bac_si_ket_luan = ?", personId);
        jdbcTemplate.update(
                "DELETE FROM ketquaxetnghiem WHERE ma_chi_tiet_xn IN (" +
                        "SELECT ct.ma_chi_tiet_xn FROM chitietphieuxetnghiem ct " +
                        "JOIN phieuyeucauxetnghiem p ON ct.ma_phieu_xet_nghiem = p.ma_phieu_xet_nghiem " +
                        "WHERE p.ma_bac_si = ?)",
                personId
        );
        jdbcTemplate.update(
                "DELETE FROM chitietphieuxetnghiem WHERE ma_phieu_xet_nghiem IN (" +
                        "SELECT ma_phieu_xet_nghiem FROM phieuyeucauxetnghiem WHERE ma_bac_si = ?)",
                personId
        );
        jdbcTemplate.update("DELETE FROM phieuyeucauxetnghiem WHERE ma_bac_si = ?", personId);

        jdbcTemplate.update(
                "DELETE FROM chitietdonthuoc WHERE ma_don_thuoc IN (" +
                        "SELECT ma_don_thuoc FROM donthuoc WHERE ma_bac_si = ?)",
                personId
        );
        jdbcTemplate.update("DELETE FROM donthuoc WHERE ma_bac_si = ?", personId);

        jdbcTemplate.update("DELETE FROM nhatkyuashangngay WHERE ma_benh_nhan = ?", personId);
        jdbcTemplate.update("DELETE FROM chukytheodoiuas7 WHERE ma_benh_nhan = ?", personId);

        jdbcTemplate.update(
                "DELETE FROM chitiettonthuongcaptinh WHERE ma_phien_kham IN (" +
                        "SELECT ma_phien_kham FROM phienkham WHERE ma_bac_si = ?)",
                personId
        );
        jdbcTemplate.update(
                "DELETE FROM chitiettonthuongsanphu WHERE ma_phien_kham IN (" +
                        "SELECT ma_phien_kham FROM phienkham WHERE ma_bac_si = ?)",
                personId
        );
        jdbcTemplate.update(
                "DELETE FROM dauhieusinhton WHERE ma_bac_si = ? OR ma_phien_kham IN (" +
                        "SELECT ma_phien_kham FROM phienkham WHERE ma_bac_si = ?)",
                personId, personId
        );
        jdbcTemplate.update(
                "DELETE FROM phienkhamcap WHERE ma_phien_kham IN (" +
                        "SELECT ma_phien_kham FROM phienkham WHERE ma_bac_si = ?)",
                personId
        );
        jdbcTemplate.update(
                "DELETE FROM phienkhamman WHERE ma_phien_kham IN (" +
                        "SELECT ma_phien_kham FROM phienkham WHERE ma_bac_si = ?)",
                personId
        );
        jdbcTemplate.update("DELETE FROM phienkham WHERE ma_bac_si = ?", personId);

        jdbcTemplate.update("UPDATE hosobenhan SET ma_nguoi_tao = NULL WHERE ma_nguoi_tao = ?", personId);
        Integer createdTemplates = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM maubieu WHERE ma_nguoi_tao = ?",
                Integer.class,
                personId
        );
        if (createdTemplates != null && createdTemplates > 0) {
            executeAsDoctorVoid(ignored ->
                    jdbcTemplate.update("UPDATE maubieu SET ma_nguoi_tao = NULL WHERE ma_nguoi_tao = ?", personId)
            );
        }
        jdbcTemplate.update("UPDATE vaitroquyenhan SET ma_nguoi_gan = NULL WHERE ma_nguoi_gan = ?", personId);

        // Notifications, device tokens, and attachment account links
        jdbcTemplate.update(
                "DELETE FROM thongbao WHERE ma_tai_khoan IN (SELECT ma_tai_khoan FROM taikhoan WHERE ma_nguoi = ?)",
                personId
        );
        jdbcTemplate.update(
                "DELETE FROM thietbinhanthongbao WHERE ma_tai_khoan IN (SELECT ma_tai_khoan FROM taikhoan WHERE ma_nguoi = ?)",
                personId
        );
        jdbcTemplate.update(
                "UPDATE tepdinhkem SET ma_tai_khoan = NULL WHERE ma_tai_khoan IN (SELECT ma_tai_khoan FROM taikhoan WHERE ma_nguoi = ?)",
                personId
        );

        jdbcTemplate.update("DELETE FROM taikhoan WHERE ma_nguoi = ?", personId);
        jdbcTemplate.update("DELETE FROM nhanvien WHERE ma_nhan_vien = ?", personId);
        jdbcTemplate.update("DELETE FROM benhnhan WHERE ma_benh_nhan = ?", personId);
        jdbcTemplate.update("DELETE FROM nguoi WHERE ma_nguoi = ?", personId);
    }

    private void deleteRoleById(Long roleId) {
        if (roleId == null) {
            return;
        }
        jdbcTemplate.update("DELETE FROM vaitroquyenhan WHERE ma_vai_tro = ?", roleId);
        jdbcTemplate.update("UPDATE vaitro SET ma_vai_tro_cha = NULL WHERE ma_vai_tro_cha = ?", roleId);
        jdbcTemplate.update("DELETE FROM vaitro WHERE ma_vai_tro = ?", roleId);
    }

    private void deleteRoomCascade(Long roomId) {
        if (roomId == null) {
            return;
        }
        jdbcTemplate.update("UPDATE nhanvien SET ma_phong_kham = NULL WHERE ma_phong_kham = ?", roomId);
        jdbcTemplate.update("UPDATE phienkham SET ma_phong_kham = NULL WHERE ma_phong_kham = ?", roomId);
        jdbcTemplate.update("DELETE FROM phongkham WHERE ma_phong_kham = ?", roomId);
    }

    private void deleteDepartmentCascade(Long departmentId) {
        if (departmentId == null) {
            return;
        }
        List<Long> roomIds = jdbcTemplate.queryForList(
                "SELECT ma_phong_kham FROM phongkham WHERE ma_khoa_phong = ?",
                Long.class,
                departmentId
        );
        for (Long roomId : roomIds) {
            deleteRoomCascade(roomId);
        }
        jdbcTemplate.update("UPDATE nhanvien SET ma_khoa_phong = NULL WHERE ma_khoa_phong = ?", departmentId);
        jdbcTemplate.update("DELETE FROM khoaphong WHERE ma_khoa_phong = ?", departmentId);
    }

    private void deleteBranchCascade(Long branchId) {
        if (branchId == null) {
            return;
        }
        List<Long> departmentIds = jdbcTemplate.queryForList(
                "SELECT ma_khoa_phong FROM khoaphong WHERE ma_chi_nhanh = ?",
                Long.class,
                branchId
        );
        for (Long departmentId : departmentIds) {
            deleteDepartmentCascade(departmentId);
        }
        if (isColumnNullable("nhanvien", "ma_chi_nhanh")) {
            jdbcTemplate.update("UPDATE nhanvien SET ma_chi_nhanh = NULL WHERE ma_chi_nhanh = ?", branchId);
        }
        jdbcTemplate.update("DELETE FROM chinhanh WHERE ma_chi_nhanh = ?", branchId);
    }

    // =========================================================================
    // Session Doctor Context (mayday.ma_nguoi)
    // =========================================================================

    private record SessionDoctor(Long personId, boolean ephemeral) {
    }

    private <T> T executeAsDoctor(Function<Long, T> action) {
        return transactionTemplate.execute(status -> {
            SessionDoctor doctor = resolveOrCreateSessionDoctor();
            setSessionDoctor(doctor.personId());
            T result = action.apply(doctor.personId());
            if (doctor.ephemeral()) {
                cleanupEphemeralDoctorIfUnused(doctor.personId());
            }
            return result;
        });
    }

    private void executeAsDoctorVoid(Consumer<Long> action) {
        executeAsDoctor(doctorId -> {
            action.accept(doctorId);
            return null;
        });
    }

    private void setSessionDoctor(Long doctorPersonId) {
        jdbcTemplate.queryForObject(
                "SELECT set_config('mayday.ma_nguoi', CAST(? AS VARCHAR), true)",
                String.class,
                doctorPersonId
        );
    }

    private SessionDoctor resolveOrCreateSessionDoctor() {
        List<Long> existingDoctors = jdbcTemplate.queryForList(
                "SELECT t.ma_nguoi " +
                        "FROM taikhoan t " +
                        "JOIN vaitro v ON t.ma_vai_tro = v.ma_vai_tro " +
                        "LEFT JOIN nhanvien nv ON nv.ma_nhan_vien = t.ma_nguoi " +
                        "WHERE LOWER(v.ten_vai_tro) IN ('doctor', 'bac_si') " +
                        "ORDER BY " +
                        "CASE LOWER(v.ten_vai_tro) WHEN 'doctor' THEN 0 ELSE 1 END, " +
                        "CASE WHEN nv.ma_nhan_vien IS NOT NULL THEN 0 ELSE 1 END, " +
                        "CASE WHEN t.trang_thai_hoat_dong THEN 0 ELSE 1 END, " +
                        "t.ma_tai_khoan ASC " +
                        "LIMIT 1",
                Long.class
        );
        if (!existingDoctors.isEmpty()) {
            return new SessionDoctor(existingDoctors.getFirst(), false);
        }

        List<Long> doctorRoles = jdbcTemplate.queryForList(
                "SELECT ma_vai_tro FROM vaitro " +
                        "WHERE LOWER(ten_vai_tro) IN ('doctor', 'bac_si') " +
                        "ORDER BY CASE LOWER(ten_vai_tro) WHEN 'doctor' THEN 0 ELSE 1 END, ma_vai_tro ASC " +
                        "LIMIT 1",
                Long.class
        );
        if (doctorRoles.isEmpty()) {
            throw new ResponseStatusException(
                    HttpStatus.INTERNAL_SERVER_ERROR,
                    "Database must have a 'doctor' role in vaitro to modify maubieu/phanmau/cauhoi"
            );
        }

        String phone = generateUniquePhone();
        Long personId = Objects.requireNonNull(jdbcTemplate.queryForObject(
                "INSERT INTO nguoi (ho_ten, gioi_tinh, so_dien_thoai, thoi_diem_tao, thoi_diem_cap_nhat) " +
                        "VALUES (?, 'Nam', ?, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP) RETURNING ma_nguoi",
                Long.class,
                "Test Adapter Doctor " + phone, phone
        ), "Failed to insert ephemeral doctor nguoi");
        ensureNhanVienExists(personId);
        jdbcTemplate.update(
                "INSERT INTO taikhoan (ma_nguoi, ma_vai_tro, ten_dang_nhap, mat_khau_ma_hoa, trang_thai_hoat_dong, thoi_diem_tao, thoi_diem_cap_nhat) " +
                        "VALUES (?, ?, ?, '{noop}TestDoc123!', true, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP)",
                personId, doctorRoles.getFirst(), phone
        );
        ephemeralDoctorIds.add(personId);
        return new SessionDoctor(personId, true);
    }

    private void cleanupEphemeralDoctorIfUnused(Long personId) {
        if (personId == null || !ephemeralDoctorIds.contains(personId)) {
            return;
        }
        Integer refs = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM maubieu WHERE ma_nguoi_tao = ?",
                Integer.class,
                personId
        );
        if (refs == null || refs == 0) {
            ephemeralDoctorIds.remove(personId);
            jdbcTemplate.update("DELETE FROM taikhoan WHERE ma_nguoi = ?", personId);
            jdbcTemplate.update("DELETE FROM nhanvien WHERE ma_nhan_vien = ?", personId);
            jdbcTemplate.update("DELETE FROM nguoi WHERE ma_nguoi = ?", personId);
        }
    }

    // =========================================================================
    // Entity / Schema Lookup Helpers
    // =========================================================================

    private String resolveTemplateCatalogCode() {
        List<String> preferred = jdbcTemplate.queryForList(
                "SELECT ma_loai_mau FROM danhmucloaimau WHERE ma_loai_mau = ? LIMIT 1",
                String.class,
                DEFAULT_TEMPLATE_CATALOG
        );
        if (!preferred.isEmpty()) {
            return preferred.getFirst();
        }
        List<String> any = jdbcTemplate.queryForList(
                "SELECT ma_loai_mau FROM danhmucloaimau ORDER BY ma_loai_mau ASC LIMIT 1",
                String.class
        );
        if (!any.isEmpty()) {
            return any.getFirst();
        }
        jdbcTemplate.update(
                "INSERT INTO danhmucloaimau (ma_loai_mau, ten_loai, mo_ta) VALUES (?, 'Bệnh án', 'Danh mục mẫu bệnh án') " +
                        "ON CONFLICT (ma_loai_mau) DO NOTHING",
                DEFAULT_TEMPLATE_CATALOG
        );
        return DEFAULT_TEMPLATE_CATALOG;
    }

    private Long findTemplateIdByCodeOrId(String codeOrId) {
        List<Long> byCode = jdbcTemplate.queryForList(
                "SELECT ma_mau FROM maubieu WHERE ma_code = ? ORDER BY phien_ban DESC, ma_mau DESC LIMIT 1",
                Long.class,
                codeOrId
        );
        if (!byCode.isEmpty()) {
            return byCode.getFirst();
        }
        Long numeric = tryParseLong(codeOrId);
        if (numeric != null) {
            List<Long> byId = jdbcTemplate.queryForList(
                    "SELECT ma_mau FROM maubieu WHERE ma_mau = ? LIMIT 1",
                    Long.class,
                    numeric
            );
            if (!byId.isEmpty()) {
                return byId.getFirst();
            }
        }
        throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Template not found: " + codeOrId);
    }

    private Long resolveTemplateIdIfExists(String codeOrId) {
        if (codeOrId == null || codeOrId.isBlank()) {
            return null;
        }
        Long numeric = tryParseLong(codeOrId);
        if (numeric != null) {
            List<Long> byId = jdbcTemplate.queryForList(
                    "SELECT ma_mau FROM maubieu WHERE ma_mau = ? LIMIT 1",
                    Long.class,
                    numeric
            );
            if (!byId.isEmpty()) {
                return byId.getFirst();
            }
        }
        List<Long> byCode = jdbcTemplate.queryForList(
                "SELECT ma_mau FROM maubieu WHERE ma_code = ? ORDER BY phien_ban DESC, ma_mau DESC LIMIT 1",
                Long.class,
                codeOrId
        );
        return byCode.isEmpty() ? null : byCode.getFirst();
    }

    private Optional<Long> findPersonIdByPhone(String phone) {
        List<Long> ids = jdbcTemplate.queryForList(
                "SELECT ma_nguoi FROM taikhoan WHERE ten_dang_nhap = ? LIMIT 1",
                Long.class,
                phone
        );
        if (!ids.isEmpty()) {
            return Optional.of(ids.getFirst());
        }
        ids = jdbcTemplate.queryForList(
                "SELECT ma_nguoi FROM nguoi WHERE so_dien_thoai = ? LIMIT 1",
                Long.class,
                phone
        );
        return ids.isEmpty() ? Optional.empty() : Optional.of(ids.getFirst());
    }

    private Long resolvePersonId(Long id) {
        Long resolved = resolvePersonIdIfExists(id);
        if (resolved == null) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Person/user not found: " + id);
        }
        return resolved;
    }

    private Long resolvePersonIdIfExists(Long id) {
        if (id == null) {
            return null;
        }
        Integer personExists = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM nguoi WHERE ma_nguoi = ?",
                Integer.class,
                id
        );
        if (personExists != null && personExists > 0) {
            return id;
        }
        List<Long> byAccount = jdbcTemplate.queryForList(
                "SELECT ma_nguoi FROM taikhoan WHERE ma_tai_khoan = ? LIMIT 1",
                Long.class,
                id
        );
        return byAccount.isEmpty() ? null : byAccount.getFirst();
    }

    private void ensureBenhNhanExists(Long personId) {
        jdbcTemplate.update(
                "INSERT INTO benhnhan (ma_benh_nhan) VALUES (?) ON CONFLICT (ma_benh_nhan) DO NOTHING",
                personId
        );
    }

    private void ensureNhanVienExists(Long personId) {
        Integer exists = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM nhanvien WHERE ma_nhan_vien = ?",
                Integer.class,
                personId
        );
        if (exists != null && exists > 0) {
            return;
        }
        if (isColumnNullable("nhanvien", "ma_chi_nhanh")) {
            jdbcTemplate.update(
                    "INSERT INTO nhanvien (ma_nhan_vien) VALUES (?) ON CONFLICT (ma_nhan_vien) DO NOTHING",
                    personId
            );
        } else {
            List<Long> branches = jdbcTemplate.queryForList(
                    "SELECT ma_chi_nhanh FROM chinhanh ORDER BY ma_chi_nhanh ASC LIMIT 1",
                    Long.class
            );
            Long branchId = branches.isEmpty() ? null : branches.getFirst();
            jdbcTemplate.update(
                    "INSERT INTO nhanvien (ma_nhan_vien, ma_chi_nhanh) VALUES (?, ?) ON CONFLICT (ma_nhan_vien) DO NOTHING",
                    personId, branchId
            );
        }
    }

    private Long findBranchIdByDepartment(Long departmentId) {
        List<Long> ids = jdbcTemplate.queryForList(
                "SELECT ma_chi_nhanh FROM khoaphong WHERE ma_khoa_phong = ? LIMIT 1",
                Long.class,
                departmentId
        );
        if (ids.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Department not found: " + departmentId);
        }
        return ids.getFirst();
    }

    private Long findDepartmentIdByRoom(Long roomId) {
        List<Long> ids = jdbcTemplate.queryForList(
                "SELECT ma_khoa_phong FROM phongkham WHERE ma_phong_kham = ? LIMIT 1",
                Long.class,
                roomId
        );
        if (ids.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Room not found: " + roomId);
        }
        return ids.getFirst();
    }

    private Long findStaffRoleId() {
        List<Long> ids = jdbcTemplate.queryForList(
                "SELECT ma_vai_tro FROM vaitro " +
                        "ORDER BY CASE LOWER(ten_vai_tro) " +
                        "WHEN 'doctor' THEN 0 " +
                        "WHEN 'nurse' THEN 1 " +
                        "WHEN 'technician' THEN 2 " +
                        "WHEN 'staff' THEN 3 " +
                        "ELSE 4 END, ma_vai_tro ASC LIMIT 1",
                Long.class
        );
        if (ids.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "No roles found in vaitro");
        }
        return ids.getFirst();
    }

    private Long nextAbsentId(String tableName, String idColumn) {
        Long maxId = jdbcTemplate.queryForObject(
                "SELECT COALESCE(MAX(" + idColumn + "), 0) FROM " + tableName,
                Long.class
        );
        return (maxId == null ? 0L : maxId) + 100_000L + sequence.getAndIncrement();
    }

    private boolean hasAutoGeneratedId(String tableName, String columnName) {
        List<Map<String, Object>> rows = jdbcTemplate.queryForList(
                "SELECT is_identity, column_default FROM information_schema.columns " +
                        "WHERE table_schema = current_schema() AND LOWER(table_name) = LOWER(?) AND LOWER(column_name) = LOWER(?)",
                tableName, columnName
        );
        if (rows.isEmpty()) {
            return false;
        }
        Map<String, Object> row = rows.getFirst();
        Object isIdentity = row.get("is_identity");
        Object columnDefault = row.get("column_default");
        return "YES".equalsIgnoreCase(String.valueOf(isIdentity)) || columnDefault != null;
    }

    private boolean isColumnNullable(String tableName, String columnName) {
        List<String> rows = jdbcTemplate.queryForList(
                "SELECT is_nullable FROM information_schema.columns " +
                        "WHERE table_schema = current_schema() AND LOWER(table_name) = LOWER(?) AND LOWER(column_name) = LOWER(?)",
                String.class,
                tableName, columnName
        );
        return rows.isEmpty() || "YES".equalsIgnoreCase(rows.getFirst());
    }

    private String resolveRecordType(String rawTemplateId, Long templatePk) {
        if (rawTemplateId != null) {
            String upper = rawTemplateId.toUpperCase(Locale.ROOT);
            if (upper.contains("ACUTE") || upper.equals("CAP")) {
                return "CAP";
            }
            if (upper.contains("CHRONIC") || upper.equals("MAN")) {
                return "MAN";
            }
        }
        if (templatePk != null) {
            List<String> codes = jdbcTemplate.queryForList(
                    "SELECT ma_code FROM maubieu WHERE ma_mau = ? LIMIT 1",
                    String.class,
                    templatePk
            );
            if (!codes.isEmpty() && codes.getFirst() != null
                    && codes.getFirst().toUpperCase(Locale.ROOT).contains("ACUTE")) {
                return "CAP";
            }
            // Default to MAN (chronic) for dynamic template records so Week 8 lesion & Week 9 UAS7 flows work.
            return "MAN";
        }
        return "CAP";
    }

    // =========================================================================
    // Request Parsing & Utility Helpers
    // =========================================================================

    private String uniqueTag(String prefix) {
        return prefix + "_" + sequence.getAndIncrement() + "_" + (System.nanoTime() & 0xFFFFFL);
    }

    private String truncateCode(String value, int maxLength) {
        if (value == null) {
            return "";
        }
        if (value.length() <= maxLength) {
            return value;
        }
        String suffix = "_" + sequence.getAndIncrement();
        int keep = Math.max(1, maxLength - suffix.length());
        return value.substring(0, keep) + suffix;
    }

    private String newFixtureId(String prefix) {
        return prefix + "-" + UUID.randomUUID();
    }

    private String generateUniquePhone() {
        long num = (Math.abs(System.nanoTime()) + sequence.getAndIncrement() * 97L) % 100_000_000L;
        return String.format("09%08d", num);
    }

    private Long tryParseLong(String text) {
        if (text == null || text.isBlank()) {
            return null;
        }
        try {
            return Long.parseLong(text.trim());
        } catch (NumberFormatException ignored) {
            return null;
        }
    }

    private String requireString(Map<String, Object> body, String key) {
        String value = optionalString(body, key);
        if (value == null || value.isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Missing required field: " + key);
        }
        return value;
    }

    private String optionalString(Map<String, Object> body, String key) {
        if (body == null) {
            return null;
        }
        Object raw = body.get(key);
        return raw == null ? null : String.valueOf(raw);
    }

    private Long requireLong(Map<String, Object> body, String key) {
        Long value = optionalLong(body, key);
        if (value == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Missing required numeric field: " + key);
        }
        return value;
    }

    private Long optionalLong(Map<String, Object> body, String key) {
        if (body == null) {
            return null;
        }
        Object raw = body.get(key);
        if (raw == null) {
            return null;
        }
        if (raw instanceof Number number) {
            return number.longValue();
        }
        String text = String.valueOf(raw).trim();
        if (text.isEmpty() || "null".equalsIgnoreCase(text)) {
            return null;
        }
        try {
            return Long.parseLong(text);
        } catch (NumberFormatException ex) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid numeric field: " + key);
        }
    }

    private boolean parseBoolean(Object raw) {
        if (raw instanceof Boolean bool) {
            return bool;
        }
        if (raw instanceof Number number) {
            return number.intValue() != 0;
        }
        if (raw == null) {
            return false;
        }
        String text = String.valueOf(raw).trim();
        return "true".equalsIgnoreCase(text) || "1".equals(text);
    }

    private List<Long> extractLongList(Map<String, Object> body, String key) {
        if (body == null || !(body.get(key) instanceof Collection<?> items)) {
            return List.of();
        }
        List<Long> result = new ArrayList<>();
        for (Object item : items) {
            if (item instanceof Number number) {
                result.add(number.longValue());
            } else if (item != null) {
                String text = String.valueOf(item).trim();
                if (!text.isEmpty() && !"null".equalsIgnoreCase(text)) {
                    try {
                        result.add(Long.parseLong(text));
                    } catch (NumberFormatException ignored) {
                    }
                }
            }
        }
        return result;
    }

    private List<String> extractStringList(Map<String, Object> body, String key) {
        if (body == null || !(body.get(key) instanceof Collection<?> items)) {
            return List.of();
        }
        List<String> result = new ArrayList<>();
        for (Object item : items) {
            if (item != null) {
                String text = String.valueOf(item).trim();
                if (!text.isEmpty()) {
                    result.add(text);
                }
            }
        }
        return result;
    }
}
