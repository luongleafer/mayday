package mayday.security;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import mayday.dto.responses.ApiResponse;
import mayday.dto.responses.LoginSuccessResponse;
import mayday.entities.nguoi.TaiKhoan;
import mayday.services.JwtService;
import mayday.services.notifications.BusinessNotificationService;
import org.jspecify.annotations.NonNull;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.core.Authentication;
import org.springframework.security.web.authentication.AuthenticationSuccessHandler;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.HexFormat;

public class LoginSuccessHandler implements AuthenticationSuccessHandler {

    private final JwtService jwtService;
    private final JdbcTemplate jdbcTemplate;
    private final BusinessNotificationService businessNotificationService;

    public LoginSuccessHandler(JwtService jwtService) {
        this(jwtService, null, null);
    }

    public LoginSuccessHandler(
            JwtService jwtService,
            JdbcTemplate jdbcTemplate,
            BusinessNotificationService businessNotificationService) {
        this.jwtService = jwtService;
        this.jdbcTemplate = jdbcTemplate;
        this.businessNotificationService = businessNotificationService;
    }

    @Override
    public void onAuthenticationSuccess(@NonNull HttpServletRequest request,
                                        @NonNull HttpServletResponse response,
                                        Authentication authentication) throws IOException {
        AccountDetails accountDetails = (AccountDetails) authentication.getPrincipal();
        if (accountDetails == null) return;
        TaiKhoan taiKhoan = accountDetails.getTaiKhoan();
        if (taiKhoan == null) {
            return;
        }
        detectNewDeviceLogin(request, taiKhoan.getMaTaiKhoan());
        var jwtToken = jwtService.generateJwtForAccount(accountDetails);
        var loginResponse = ApiResponse.ok(new LoginSuccessResponse(taiKhoan, jwtToken));
        ResponseUtils.writeResponse(response, HttpStatus.OK, loginResponse);
    }

    private void detectNewDeviceLogin(HttpServletRequest request, Long accountId) {
        if (jdbcTemplate == null || accountId == null) {
            return;
        }
        try {
            String userAgent = request.getHeader("User-Agent");
            String forwarded = request.getHeader("X-Forwarded-For");
            String ip = (forwarded != null && !forwarded.isBlank())
                    ? forwarded.split(",")[0].trim()
                    : request.getRemoteAddr();
            String rawFingerprint = (userAgent == null ? "" : userAgent.trim()) + "|" + (ip == null ? "" : ip.trim());
            if (rawFingerprint.equals("|")) {
                return;
            }
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(rawFingerprint.getBytes(StandardCharsets.UTF_8));
            String fingerprint = HexFormat.of().formatHex(digest);

            Integer existingTotal = jdbcTemplate.queryForObject(
                    "SELECT COUNT(*) FROM public.lichsudangnhapthietbi WHERE ma_tai_khoan = ?",
                    Integer.class, accountId);
            Integer matching = jdbcTemplate.queryForObject(
                    "SELECT COUNT(*) FROM public.lichsudangnhapthietbi WHERE ma_tai_khoan = ? AND dau_van_tay = ?",
                    Integer.class, accountId, fingerprint);

            boolean isKnownDevice = matching != null && matching > 0;
            boolean hadPriorLogins = existingTotal != null && existingTotal > 0;

            if (isKnownDevice) {
                jdbcTemplate.update(
                        "UPDATE public.lichsudangnhapthietbi SET thoi_diem_cuoi = CURRENT_TIMESTAMP, dia_chi_ip = ? WHERE ma_tai_khoan = ? AND dau_van_tay = ?",
                        truncate(ip, 100), accountId, fingerprint);
            } else {
                jdbcTemplate.update(
                        "INSERT INTO public.lichsudangnhapthietbi (ma_tai_khoan, dau_van_tay, trinh_duyet, dia_chi_ip) VALUES (?, ?, ?, ?)",
                        accountId, fingerprint, truncate(userAgent, 300), truncate(ip, 100));
                if (hadPriorLogins && businessNotificationService != null) {
                    businessNotificationService.onNewDeviceLogin(accountId, userAgent, ip);
                }
            }
        } catch (Exception ignored) {
            // Bảng lịch sử thiết bị có thể chưa tồn tại trong môi trường test tối giản.
        }
    }

    private String truncate(String val, int maxLen) {
        if (val == null) return null;
        return val.length() <= maxLen ? val : val.substring(0, maxLen);
    }
}
