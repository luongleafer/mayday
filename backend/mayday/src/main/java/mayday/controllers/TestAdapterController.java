package mayday.controllers;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Profile;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Instant;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentLinkedDeque;
import java.util.concurrent.atomic.AtomicLong;

@Profile("test")
@RestController
@RequestMapping("/internal/test-adapter")
public class TestAdapterController {

    private static final String SECRET_HEADER = "X-Test-Adapter-Secret";
    private static final String DEFAULT_WEEK10_TEMPLATE = "TMPL_URT_ACUTE";

    private final JdbcTemplate jdbcTemplate;
    private final JwtEncoder jwtEncoder;
    private final String expectedSecret;

    private final AtomicLong sequence = new AtomicLong(1);
    private final Deque<Runnable> testFixtureCleanups = new ConcurrentLinkedDeque<>();
    private final Map<String, List<Long>> userLinkedRecordIds = new ConcurrentHashMap<>();
    private final Map<String, Runnable> fixtureCleanups = new ConcurrentHashMap<>();

    public TestAdapterController(
            JdbcTemplate jdbcTemplate,
            JwtEncoder jwtEncoder,
            @Value("${mayday.test-adapter.secret:}") String expectedSecret
    ) {
        this.jdbcTemplate = jdbcTemplate;
        this.jwtEncoder = jwtEncoder;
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

        jdbcTemplate.update("DELETE FROM taikhoan WHERE ten_dang_nhap = ?", phone);
        for (Long personId : personIds) {
            deletePersonCascade(personId);
        }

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
        Long recordId = insertMedicalRecord(personId, "CAP", "pending");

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

        throw new ResponseStatusException(
                HttpStatus.NOT_IMPLEMENTED,
                "prepareWeek4OrganizationDependency kind is not supported yet: " + kind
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

    // =========================================================================
    // 4.5 Weeks 6-9 Fixtures & Cleanup
    // =========================================================================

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

    // =========================================================================
    // 4.6 Week 10 Fixtures & Cleanup
    // =========================================================================

    @PostMapping("/prepareWeek10Fixtures")
    public Map<String, Object> prepareWeek10Fixtures(
            @RequestHeader(value = SECRET_HEADER, required = false) String secret,
            @RequestBody Map<String, Object> body
    ) {
        guard(secret, body);
        String fixtureId = newFixtureId("w10-tmpl");
        fixtureCleanups.put(fixtureId, () -> {
            // Static built-in template (TMPL_URT_ACUTE); no database row to remove.
        });
        return Map.of(
                "fixtureIds", List.of(fixtureId),
                "templateId", DEFAULT_WEEK10_TEMPLATE
        );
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
        String templateId = optionalString(body, "templateId");
        String status = optionalString(body, "status");
        if (status == null || status.isBlank()) {
            status = "pending";
        }
        Long rawAssignedDoctorId = optionalLong(body, "assignedDoctorId");
        Long createdBy = optionalLong(body, "createdBy");

        String recordType = resolveRecordType(templateId);
        ensureBenhNhanExists(patientId);
        Long recordId = insertMedicalRecord(patientId, recordType, status);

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
            record.put("template_id", templateId != null ? templateId : ("MAN".equals(recordType) ? "TMPL_URT_CHRONIC" : DEFAULT_WEEK10_TEMPLATE));
            record.put("status", status);
            record.put("assigned_doctor_id", assignedDoctorId);
            record.put("created_by", createdBy);
            response.put("record", record);
        }
        return response;
    }

    private Long insertMedicalRecord(Long patientId, String recordType, String status) {
        Long recordId;
        if (hasAutoGeneratedId("hosobenhan", "ma_ho_so")) {
            recordId = jdbcTemplate.queryForObject(
                    "INSERT INTO hosobenhan (ma_benh_nhan, loai_benh_an, trang_thai, thoi_diem_kham_lan_dau) " +
                            "VALUES (?, ?, ?, CURRENT_TIMESTAMP) RETURNING ma_ho_so",
                    Long.class,
                    patientId, recordType, status
            );
        } else {
            recordId = jdbcTemplate.queryForObject(
                    "select last_value + 1 from hosobenhan_ma_ho_so_seq",
                    Long.class
            );
            jdbcTemplate.update(
                    "INSERT INTO hosobenhan (ma_benh_nhan, loai_benh_an, trang_thai, thoi_diem_kham_lan_dau) " +
                            "VALUES (?, ?, ?, CURRENT_TIMESTAMP)",
                    recordId, patientId, recordType, status
            );
        }
        Objects.requireNonNull(recordId, "Failed to insert hosobenhan");

        if ("MAN".equals(recordType)) {
            jdbcTemplate.update(
                    "INSERT INTO benhanmaydayman (ma_ho_so) VALUES (?) ON CONFLICT (ma_ho_so) DO NOTHING",
                    recordId
            );
        } else {
            jdbcTemplate.update(
                    "INSERT INTO benhanmaydaycap (ma_ho_so, thoi_diem_cap_nhat) VALUES (?, CURRENT_TIMESTAMP) ON CONFLICT (ma_ho_so) DO NOTHING",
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
                    "SELECT last_value + 1 from phienkham_ma_phien_kham_seq",
                    Long.class
            );
            jdbcTemplate.update(
                    "INSERT INTO phienkham ( ma_ho_so, ma_bac_si, loai_benh_an, ngay_kham, lan_kham_thu, loai_phien_kham) " +
                            "VALUES (?, ?, ?, CURRENT_DATE, 1, ?)",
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

        jdbcTemplate.update("UPDATE vaitroquyenhan SET ma_nguoi_gan = NULL WHERE ma_nguoi_gan = ?", personId);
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
    // Entity / Schema Lookup Helpers
    // =========================================================================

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

    private String resolveRecordType(String templateId) {
        if (templateId != null && (templateId.equalsIgnoreCase("TMPL_URT_CHRONIC")
                || templateId.equalsIgnoreCase("MAN")
                || templateId.toUpperCase(Locale.ROOT).contains("CHRONIC"))) {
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

    private String newFixtureId(String prefix) {
        return prefix + "-" + UUID.randomUUID();
    }

    private String generateUniquePhone() {
        long num = (Math.abs(System.nanoTime()) + sequence.getAndIncrement() * 97L) % 100_000_000L;
        return String.format("09%08d", num);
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
