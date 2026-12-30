package mayday.controllers;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import mayday.dto.requests.RegisterDeviceTokenRequest;
import mayday.dto.requests.UnregisterDeviceTokenRequest;
import mayday.dto.responses.ApiResponse;
import mayday.dto.responses.DeviceTokenRegistrationResponse;
import mayday.dto.responses.NotificationItemResponse;
import mayday.dto.responses.NotificationListResponse;
import mayday.services.DeviceTokenService;
import mayday.services.NotificationService;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping({"/api/v1/notifications", "/api/notifications"})
@RequiredArgsConstructor
public class NotificationController {

    private final DeviceTokenService deviceTokenService;
    private final NotificationService notificationService;

    @PostMapping({"", "/"})
    public ResponseEntity<ApiResponse<DeviceTokenRegistrationResponse>> registerDeviceToken(
            @Valid @RequestBody RegisterDeviceTokenRequest request,
            Authentication authentication) {
        Long maNguoi = Long.parseLong(authentication.getName());
        return ResponseEntity.ok(deviceTokenService.registerToken(maNguoi, request));
    }

    @DeleteMapping("/devices")
    public ResponseEntity<ApiResponse<Map<String, Object>>> unregisterDeviceToken(
            @Valid @RequestBody(required = false) UnregisterDeviceTokenRequest request,
            @RequestParam(name = "fcm_token", required = false) String fcmTokenParam,
            Authentication authentication) {
        Long maNguoi = Long.parseLong(authentication.getName());
        String fcmToken = request != null && request.getFcmToken() != null
                ? request.getFcmToken()
                : fcmTokenParam;
        return ResponseEntity.ok(deviceTokenService.unregisterToken(maNguoi, fcmToken, "NGUOI_DUNG_TAT"));
    }

    @PostMapping("/test-push")
    public ResponseEntity<ApiResponse<NotificationItemResponse>> sendTestPush(
            @RequestBody(required = false) Map<String, String> body,
            Authentication authentication) {
        Long maNguoi = Long.parseLong(authentication.getName());
        String title = body != null ? body.get("title") : null;
        String message = body != null ? body.get("body") : null;
        return ResponseEntity.ok(notificationService.sendTestNotification(maNguoi, title, message));
    }

    @GetMapping({"", "/"})
    public ResponseEntity<NotificationListResponse> getNotifications(
            @RequestParam(name = "page", defaultValue = "1") int page,
            @RequestParam(name = "limit", defaultValue = "20") int limit,
            Authentication authentication) {
        Long maNguoi = Long.parseLong(authentication.getName());
        return ResponseEntity.ok(notificationService.getNotifications(maNguoi, page, limit));
    }


    @PutMapping("/{id}/read")
    public ResponseEntity<ApiResponse<NotificationItemResponse>> markNotificationAsRead(
            @PathVariable("id") Long maThongBao,
            Authentication authentication) {
        Long maNguoi = Long.parseLong(authentication.getName());
        return ResponseEntity.ok(notificationService.markAsRead(maNguoi, maThongBao));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<ApiResponse<Map<String, Object>>> deleteNotification(
            @PathVariable("id") Long maThongBao,
            Authentication authentication) {
        Long maNguoi = Long.parseLong(authentication.getName());
        return ResponseEntity.ok(notificationService.deleteNotification(maNguoi, maThongBao));
    }
}
