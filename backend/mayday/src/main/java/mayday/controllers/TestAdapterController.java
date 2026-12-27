package mayday.controllers;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Profile;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.*;

import java.util.HashMap;
import java.util.Map;

@Profile("test")
@RestController
@RequestMapping("/internal/test-adapter")
public class TestAdapterController {

    private final JdbcTemplate jdbcTemplate;

    public TestAdapterController(
            JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @PostMapping("/assertTestDatabase")
    public Map<String, Object> assertTestDatabase(
            @RequestBody Map<String, Object> body
    ) {
        String expected = String.valueOf(body.get("expectedDatabaseName"));
        String actual = jdbcTemplate.queryForObject("SELECT current_database()", String.class);
        if (actual == null) actual = "";
        boolean isTestDb = actual.equals(expected);
        return Map.of("isTestDatabase", isTestDb, "databaseName", actual);
    }

    @PostMapping("/getRoleIds")
    public Map<String, Object> getRoleIds(
            @RequestBody Map<String, Object> body
    ) {
        String expectedDatabaseName = String.valueOf(body.get("expectedDatabaseName"));
        String sql = "select ma_vai_tro, ten_vai_tro from vaitro";
        var result = jdbcTemplate.queryForList(sql);
        var returnedRoles = new HashMap<String, Object>();
        result.forEach(
                row -> {
                    returnedRoles.put(String.valueOf(row.get("ten_vai_tro")),
                                      Integer.valueOf(String.valueOf(row.get("ma_vai_tro"))));
                }
        );
        return returnedRoles;
    }

    @PostMapping("/promoteUser")
    public Map<String, Object> promoteUser(
            @RequestBody Map<String, Object> body
    ) {
        String phone = String.valueOf(body.get("phone"));
        Long roleId = Long.valueOf(String.valueOf(body.get("roleId")));
        String sql = "update taikhoan set ma_vai_tro = ? where ten_dang_nhap = ?";
        jdbcTemplate.update(sql, roleId, phone);
        return Map.of("roleId", roleId);
    }

    @PostMapping("/deleteUser")
    public Map<String, Object> deleteUser(
            @RequestBody Map<String, Object> body
    ) {
        String phone = String.valueOf(body.get("phone"));
        String sql = "delete from taikhoan where ten_dang_nhap = ?";
        jdbcTemplate.update(sql, phone);
        return Map.of("delete", true);
    }

    @PostMapping("/deleteTestRole")
    public Map<String, Object> deleteTestRole(
            @RequestBody Map<String, Object> body
    ) {
        String roleName = String.valueOf(body.get("name"));
        jdbcTemplate.update("delete from vaitro where ten_vai_tro = ?", roleName);
        return Map.of("deleted", true);
    }

    @PostMapping("/softDeleteUser")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void softDeleteUser(

            @RequestBody Map<String, Object> body
    ) {
        String phone = String.valueOf(body.get("phone"));
        jdbcTemplate.update("update taikhoan set trang_thai_hoat_dong = false where ten_dang_nhap = ?", phone);
    }


    @PostMapping("/setUserActive")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void setUserActive(
            @RequestBody Map<String, Object> body
    ) {
        String phone = String.valueOf(body.get("phone"));
        Boolean isActive = Boolean.valueOf(String.valueOf(body.get("isActive")));
        Long roleId = Long.valueOf(String.valueOf(body.get("roleId")));
        String sql = "update taikhoan set ma_vai_tro = ? where ten_dang_nhap = ?";
        jdbcTemplate.update(sql, phone, roleId);
    }


    @PostMapping("/resetTestHooks")
    public ResponseEntity<Void> resetTestHooks() {
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/prepareStaffFixture")
    public Map<String, Object> prepareStaffFixture() {
        return Map.of(
                "branch_id", 1,
                "department_id", 1,
                "room_id", 1,
                "other_branch_department_id", 4,
                "other_department_room_id", 5,
                "deleted_branch_id", 99,
                "deleted_department_id", 99
        );
    }

    @PostMapping("/cleanupTestFixtures")
    public ResponseEntity<Void> cleanupTestFixtures() {
        return ResponseEntity.noContent().build();
    }

}
