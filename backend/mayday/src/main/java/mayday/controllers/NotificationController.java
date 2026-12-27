package mayday.controllers;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import mayday.dto.requests.RegisterDeviceTokenRequest;
import mayday.dto.responses.ApiResponse;
import mayday.dto.responses.DeviceTokenRegistrationResponse;
import mayday.services.DeviceTokenService;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping({"/api/v1/notifications", "/api/notifications"})
@RequiredArgsConstructor
public class NotificationController {

    private final DeviceTokenService deviceTokenService;

    @PostMapping({"", "/"})
    public ResponseEntity<ApiResponse<DeviceTokenRegistrationResponse>> registerDeviceToken(
            @Valid @RequestBody RegisterDeviceTokenRequest request,
            Authentication authentication) {
        Long maNguoi = Long.parseLong(authentication.getName());
        return ResponseEntity.ok(deviceTokenService.registerToken(maNguoi, request));
    }
}
