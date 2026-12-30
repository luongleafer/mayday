package mayday.services;

import lombok.RequiredArgsConstructor;
import mayday.dto.responses.ApiResponseEnum;
import mayday.exceptions.api.ApiException;
import mayday.repositories.TaiKhoanRepository;
import mayday.services.notifications.BusinessNotificationService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.OffsetDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class AuthSecurityService {

    private static final SecureRandom RANDOM = new SecureRandom();

    private final JdbcTemplate jdbcTemplate;
    private final TaiKhoanRepository taiKhoanRepository;
    private final PasswordEncoder passwordEncoder;

    @Autowired(required = false)
    private BusinessNotificationService businessNotificationService;

    @Value("${mayday.auth.otp-hmac-secret:mayday-otp-secret-key}")
    private String otpSecret;

    // 4.7.4: Yêu cầu mã OTP khôi phục mật khẩu
    @Transactional
    public Map<String, Object> requestPasswordResetOtp(String username, String channel, String ipAddress) {
        if (username == null || username.isBlank()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, ApiResponseEnum.NOT_ENOUGH_PARAMETER, "username is required");
        }
        String resolvedChannel = (channel == null || channel.isBlank()) ? "SMS" : channel.trim().toUpperCase();
        String otpCode = String.format("%06d", RANDOM.nextInt(1_000_000));
        byte[] otpHash = hmacSha256(otpCode);

        Map<String, Object> row = jdbcTemplate.queryForMap("""
                SELECT ket_qua, ma_khoi_phuc_moi, kenh, dia_chi_gui
                FROM public.fn_tao_ma_khoi_phuc(?, ?, ?::inet, INTERVAL '5 minutes', INTERVAL '60 seconds', 5, ?)
                """, username.trim(), otpHash, ipAddress, resolvedChannel);

        String result = String.valueOf(row.get("ket_qua"));
        if ("OK".equals(result) && businessNotificationService != null) {
            taiKhoanRepository.findByTenDangNhap(username.trim()).ifPresent(acc ->
                    businessNotificationService.onPasswordResetOtpRequested(
                            acc.getMaTaiKhoan(),
                            String.valueOf(row.get("kenh")),
                            row.get("dia_chi_gui") == null ? null : String.valueOf(row.get("dia_chi_gui"))
                    )
            );
        }

        Map<String, Object> out = new LinkedHashMap<>();
        out.put("result", result);
        out.put("channel", row.get("kenh"));
        return out;
    }

    // 4.7.5: Xác minh mã OTP (cảnh báo nếu sai quá 5 lần bị vô hiệu hóa)
    @Transactional
    public Map<String, Object> verifyPasswordResetOtp(String username, String otpCode) {
        if (username == null || username.isBlank() || otpCode == null || otpCode.isBlank()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, ApiResponseEnum.NOT_ENOUGH_PARAMETER, "username and otp are required");
        }
        byte[] otpHash = hmacSha256(otpCode.trim());
        String result = jdbcTemplate.queryForObject(
                "SELECT public.fn_kiem_tra_ma_khoi_phuc(?, ?)",
                String.class, username.trim(), otpHash);

        if ("HET_LUOT".equals(result) && businessNotificationService != null) {
            taiKhoanRepository.findByTenDangNhap(username.trim()).ifPresent(acc ->
                    businessNotificationService.onPasswordResetOtpLocked(acc.getMaTaiKhoan())
            );
        }
        return Map.of("result", result == null ? "KHONG_HOP_LE" : result);
    }

    // 4.7.5 & 4.7.6: Đặt lại mật khẩu bằng OTP
    @Transactional
    public Map<String, Object> resetPasswordWithOtp(String username, String otpCode, String newPassword) {
        if (username == null || username.isBlank() || otpCode == null || otpCode.isBlank()
                || newPassword == null || newPassword.isBlank()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, ApiResponseEnum.NOT_ENOUGH_PARAMETER,
                    "username, otp, and new_password are required");
        }
        byte[] otpHash = hmacSha256(otpCode.trim());
        String encoded = passwordEncoder.encode(newPassword);
        String result = jdbcTemplate.queryForObject(
                "SELECT public.fn_dat_lai_mat_khau(?, ?, ?)",
                String.class, username.trim(), otpHash, encoded);

        if (businessNotificationService != null) {
            taiKhoanRepository.findByTenDangNhap(username.trim()).ifPresent(acc -> {
                if ("OK".equals(result)) {
                    businessNotificationService.onPasswordResetSuccess(acc.getMaTaiKhoan());
                } else if ("HET_LUOT".equals(result)) {
                    businessNotificationService.onPasswordResetOtpLocked(acc.getMaTaiKhoan());
                }
            });
        }
        return Map.of("result", result == null ? "KHONG_HOP_LE" : result);
    }

    // 4.7.9: Phát hiện tái sử dụng refresh token đã dùng (rotation & thu hồi toàn bộ phiên)
    @Transactional
    public Map<String, Object> rotateRefreshToken(String rawRefreshToken) {
        if (rawRefreshToken == null || rawRefreshToken.isBlank()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, ApiResponseEnum.NOT_ENOUGH_PARAMETER, "refresh_token is required");
        }
        byte[] hash = sha256(rawRefreshToken.trim());
        List<Map<String, Object>> rows = jdbcTemplate.queryForList("""
                SELECT r.ma_refresh_token, r.ma_phien_dang_nhap, r.thoi_diem_het_han, r.thoi_diem_da_su_dung,
                       p.ma_tai_khoan, p.thoi_diem_thu_hoi
                FROM public.refreshtoken r
                JOIN public.phiendangnhap p ON p.ma_phien_dang_nhap = r.ma_phien_dang_nhap
                WHERE r.token_hash = ?
                """, hash);

        if (rows.isEmpty()) {
            throw new ApiException(HttpStatus.UNAUTHORIZED, ApiResponseEnum.INVALID_TOKEN, "Invalid refresh token");
        }
        Map<String, Object> row = rows.getFirst();
        Long tokenId = ((Number) row.get("ma_refresh_token")).longValue();
        Long sessionId = ((Number) row.get("ma_phien_dang_nhap")).longValue();
        Long accountId = ((Number) row.get("ma_tai_khoan")).longValue();
        Object usedAt = row.get("thoi_diem_da_su_dung");
        Object revokedAt = row.get("thoi_diem_thu_hoi");

        if (usedAt != null) {
            jdbcTemplate.update("""
                    UPDATE public.phiendangnhap
                    SET thoi_diem_thu_hoi = CURRENT_TIMESTAMP,
                        ly_do_thu_hoi = 'TAI_SU_DUNG_REFRESH_TOKEN'
                    WHERE ma_tai_khoan = ? AND thoi_diem_thu_hoi IS NULL
                    """, accountId);
            if (businessNotificationService != null) {
                businessNotificationService.onRefreshTokenReuseDetected(accountId, sessionId);
            }
            throw new ApiException(HttpStatus.UNAUTHORIZED, ApiResponseEnum.INVALID_TOKEN,
                    "Phát hiện tái sử dụng refresh token; toàn bộ phiên đã bị thu hồi.");
        }

        if (revokedAt != null) {
            throw new ApiException(HttpStatus.UNAUTHORIZED, ApiResponseEnum.INVALID_TOKEN, "Phiên đăng nhập đã bị thu hồi.");
        }

        jdbcTemplate.update("UPDATE public.refreshtoken SET thoi_diem_da_su_dung = CURRENT_TIMESTAMP WHERE ma_refresh_token = ?", tokenId);

        byte[] newRaw = new byte[32];
        RANDOM.nextBytes(newRaw);
        String newToken = java.util.Base64.getUrlEncoder().withoutPadding().encodeToString(newRaw);
        byte[] newHash = sha256(newToken);
        OffsetDateTime newExpiry = OffsetDateTime.now().plusDays(30);

        jdbcTemplate.update("""
                INSERT INTO public.refreshtoken (ma_phien_dang_nhap, token_hash, thoi_diem_het_han)
                VALUES (?, ?, ?)
                """, sessionId, newHash, newExpiry);
        jdbcTemplate.update("UPDATE public.phiendangnhap SET thoi_diem_hoat_dong_cuoi = CURRENT_TIMESTAMP WHERE ma_phien_dang_nhap = ?", sessionId);

        return Map.of("refresh_token", newToken, "session_id", sessionId);
    }

    // 4.7.10: Thu hồi phiên đăng nhập từ xa (báo mất thiết bị hoặc quản trị thu hồi)
    @Transactional
    public Map<String, Object> revokeSession(Long sessionId, Long callerPersonId, boolean isAdmin, String reason) {
        List<Map<String, Object>> rows = jdbcTemplate.queryForList("""
                SELECT p.ma_phien_dang_nhap, p.ma_tai_khoan, t.ma_nguoi
                FROM public.phiendangnhap p
                JOIN public.taikhoan t ON t.ma_tai_khoan = p.ma_tai_khoan
                WHERE p.ma_phien_dang_nhap = ?
                """, sessionId);
        if (rows.isEmpty()) {
            throw new ApiException(HttpStatus.NOT_FOUND, ApiResponseEnum.NOT_FOUND, "Login session not found");
        }
        Long ownerPersonId = ((Number) rows.getFirst().get("ma_nguoi")).longValue();
        Long accountId = ((Number) rows.getFirst().get("ma_tai_khoan")).longValue();
        if (!isAdmin && !ownerPersonId.equals(callerPersonId)) {
            throw new ApiException(HttpStatus.FORBIDDEN, ApiResponseEnum.UNAUTHORIZED, "Cannot revoke another user's session");
        }
        String effectiveReason = (reason == null || reason.isBlank())
                ? (isAdmin ? "QUAN_TRI_THU_HOI" : "BAO_MAT_THIET_BI")
                : reason.trim();

        jdbcTemplate.update("""
                UPDATE public.phiendangnhap
                SET thoi_diem_thu_hoi = COALESCE(thoi_diem_thu_hoi, CURRENT_TIMESTAMP),
                    ly_do_thu_hoi = COALESCE(ly_do_thu_hoi, ?)
                WHERE ma_phien_dang_nhap = ?
                """, effectiveReason, sessionId);

        if (businessNotificationService != null) {
            businessNotificationService.onSessionRevoked(accountId, sessionId, effectiveReason);
        }
        return Map.of("session_id", sessionId, "revoked", true);
    }

    private byte[] hmacSha256(String value) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(otpSecret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            return mac.doFinal(value.getBytes(StandardCharsets.UTF_8));
        } catch (Exception ex) {
            throw new IllegalStateException("Cannot compute HMAC-SHA256", ex);
        }
    }

    private byte[] sha256(String value) {
        try {
            return MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8));
        } catch (Exception ex) {
            throw new IllegalStateException("Cannot compute SHA-256", ex);
        }
    }
}
