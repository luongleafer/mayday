package mayday.controllers;

import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import mayday.dto.responses.ApiResponse;
import mayday.services.AuthSecurityService;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
@RequestMapping({"/api/v1/auth", "/api/auth"})
@RequiredArgsConstructor
public class AuthSecurityController {

    private final AuthSecurityService authSecurityService;

    @PostMapping("/forgot-password/request-otp")
    public ResponseEntity<ApiResponse<Map<String, Object>>> requestOtp(
            @RequestBody Map<String, String> body,
            HttpServletRequest request
    ) {
        String username = body != null ? body.get("username") : null;
        if (username == null && body != null) {
            username = body.get("phone");
        }
        String channel = body != null ? body.get("channel") : "SMS";
        String forwarded = request.getHeader("X-Forwarded-For");
        String ip = (forwarded != null && !forwarded.isBlank())
                ? forwarded.split(",")[0].trim()
                : request.getRemoteAddr();
        return ResponseEntity.ok(ApiResponse.ok(authSecurityService.requestPasswordResetOtp(username, channel, ip)));
    }

    @PostMapping("/forgot-password/verify-otp")
    public ResponseEntity<ApiResponse<Map<String, Object>>> verifyOtp(@RequestBody Map<String, String> body) {
        String username = body != null ? body.get("username") : null;
        if (username == null && body != null) {
            username = body.get("phone");
        }
        String otp = body != null ? body.get("otp") : null;
        return ResponseEntity.ok(ApiResponse.ok(authSecurityService.verifyPasswordResetOtp(username, otp)));
    }

    @PostMapping("/forgot-password/reset")
    public ResponseEntity<ApiResponse<Map<String, Object>>> resetPassword(@RequestBody Map<String, String> body) {
        String username = body != null ? body.get("username") : null;
        if (username == null && body != null) {
            username = body.get("phone");
        }
        String otp = body != null ? body.get("otp") : null;
        String newPassword = body != null ? body.get("new_password") : null;
        return ResponseEntity.ok(ApiResponse.ok(authSecurityService.resetPasswordWithOtp(username, otp, newPassword)));
    }

    @PostMapping("/refresh")
    public ResponseEntity<ApiResponse<Map<String, Object>>> rotateRefreshToken(@RequestBody Map<String, String> body) {
        String refreshToken = body != null ? body.get("refresh_token") : null;
        return ResponseEntity.ok(ApiResponse.ok(authSecurityService.rotateRefreshToken(refreshToken)));
    }

    @DeleteMapping("/sessions/{id}")
    public ResponseEntity<ApiResponse<Map<String, Object>>> revokeSession(
            @PathVariable("id") Long sessionId,
            @RequestParam(name = "reason", required = false) String reason,
            Authentication authentication
    ) {
        Long callerId = Long.parseLong(authentication.getName());
        boolean isAdmin = authentication.getAuthorities().stream()
                .anyMatch(a -> "ROLE_ADMIN".equalsIgnoreCase(a.getAuthority()));
        return ResponseEntity.ok(ApiResponse.ok(authSecurityService.revokeSession(sessionId, callerId, isAdmin, reason)));
    }
}
