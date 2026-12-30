package mayday.utils;

import java.sql.SQLException;
import java.util.Map;
import org.hibernate.exception.ConstraintViolationException;

/** Nhan dien loi trung du lieu va thong diep rang buoc/trigger tu exception JDBC/Hibernate. */
public final class PersistenceUtils {

    private static final Map<String, String> CONSTRAINT_MESSAGES = Map.ofEntries(
            Map.entry("uq_mau_bieu_phien_ban", "Mã mẫu và phiên bản này đã tồn tại trong hệ thống."),
            Map.entry("ck_mau_bieu_code", "Mã mẫu chỉ được chứa chữ in hoa (A-Z), số (0-9) và dấu gạch dưới (_)."),
            Map.entry("ck_mau_bieu_phien_ban", "Phiên bản mẫu phải là số nguyên từ 1 trở lên."),
            Map.entry("ck_mau_bieu_ten", "Tên mẫu phiếu không được để trống."),
            Map.entry("uq_phan_mau_thu_tu", "Thứ tự nội dung bị trùng trong mẫu phiếu này."),
            Map.entry("ck_phan_mau_tieu_de", "Tiêu đề nội dung không được để trống."),
            Map.entry("ck_phan_mau_thu_tu", "Thứ tự nội dung phải từ 1 trở lên."),
            Map.entry("uq_cau_hoi_code", "Mã câu hỏi đã tồn tại trong mẫu phiếu này."),
            Map.entry("uq_cau_hoi_thu_tu", "Thứ tự câu hỏi bị trùng trong nội dung này."),
            Map.entry("ck_cau_hoi_code", "Mã câu hỏi chỉ được chứa chữ in hoa (A-Z), số (0-9) và dấu gạch dưới (_)."),
            Map.entry("ck_cau_hoi_noi_dung", "Nội dung câu hỏi không được để trống."),
            Map.entry("ck_cau_hoi_thu_tu", "Thứ tự câu hỏi phải từ 1 trở lên."),
            Map.entry("uq_lua_chon_code", "Mã lựa chọn bị trùng trong câu hỏi này."),
            Map.entry("uq_lua_chon_thu_tu", "Thứ tự lựa chọn bị trùng trong câu hỏi này."),
            Map.entry("uq_tbntb_token_hieu_luc", "Thiết bị nhận thông báo này đang được đăng ký."),
            Map.entry("ck_tbntb_token", "Mã thiết bị (FCM token) không hợp lệ."),
            Map.entry("ck_tbntb_nen_tang", "Nền tảng thiết bị chỉ nhận ANDROID, IOS hoặc WEB."),
            Map.entry("ck_thong_bao_tieu_de", "Tiêu đề thông báo không được để trống.")
    );

    private PersistenceUtils() {
    }

    public static SQLException findSqlException(Throwable throwable) {
        Throwable current = throwable;
        while (current != null) {
            if (current instanceof SQLException sqlException) {
                return sqlException;
            }
            current = current.getCause();
        }
        return null;
    }

    public static boolean isUniqueConstraintViolation(Throwable throwable) {
        // SQLState 23505 bieu thi vi pham unique; khong phu thuoc noi dung thong bao loi.
        Throwable current = throwable;
        while (current != null) {
            if (current instanceof ConstraintViolationException violation) {
                return "23505".equals(violation.getSQLState());
            }
            if (current instanceof SQLException sqlException && "23505".equals(sqlException.getSQLState())) {
                return true;
            }
            current = current.getCause();
        }
        return false;
    }

    public static boolean isInsufficientPrivilegeViolation(Throwable throwable) {
        SQLException sqlException = findSqlException(throwable);
        return sqlException != null && "42501".equals(sqlException.getSQLState());
    }

    public static String resolveConstraintOrTriggerMessage(Throwable throwable) {
        Throwable current = throwable;
        while (current != null) {
            if (current instanceof ConstraintViolationException violation) {
                String constraint = violation.getConstraintName();
                if (constraint != null) {
                    String mapped = CONSTRAINT_MESSAGES.get(constraint.toLowerCase());
                    if (mapped != null) {
                        return mapped;
                    }
                }
            }
            current = current.getCause();
        }

        SQLException sqlException = findSqlException(throwable);
        if (sqlException == null || sqlException.getMessage() == null) {
            return null;
        }

        String raw = sqlException.getMessage();
        String lower = raw.toLowerCase();
        for (Map.Entry<String, String> entry : CONSTRAINT_MESSAGES.entrySet()) {
            if (lower.contains(entry.getKey())) {
                return entry.getValue();
            }
        }

        String state = sqlException.getSQLState();
        if ("P0001".equals(state) || "42501".equals(state)) {
            String firstLine = raw.split("\\R", 2)[0].trim();
            if (firstLine.startsWith("ERROR:")) {
                firstLine = firstLine.substring("ERROR:".length()).trim();
            }
            if (!firstLine.isBlank()) {
                return firstLine;
            }
        }

        return null;
    }
}
