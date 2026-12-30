package mayday.controllers;

import jakarta.validation.Valid;
import jakarta.validation.ValidationException;
import mayday.dto.requests.ChangePasswordRequest;
import mayday.dto.requests.SignUpRequest;
import mayday.dto.requests.StaffCreationRequest;
import mayday.dto.responses.ApiResponse;
import mayday.dto.responses.SignUpResponseData;
import mayday.dto.responses.StaffCreationResponse;
import mayday.entities.nguoi.TaiKhoan;
import mayday.entities.nguoi.VaiTro;
import mayday.dto.responses.ApiResponseEnum;
import mayday.exceptions.PasswordMismatchException;
import mayday.exceptions.api.UserExistsException;
import mayday.services.AccountService;
import mayday.services.JwtService;
import mayday.services.notifications.BusinessNotificationService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping({"api/v1/auth", "api/auth"})
public class AccountController {

    private final AccountService accountService;
    private final JwtService jwtService;

    @Autowired(required = false)
    private BusinessNotificationService businessNotificationService;

    @Autowired(required = false)
    private mayday.services.DeviceTokenService deviceTokenService;

    public AccountController(AccountService accountService, JwtService jwtService) {
        this.accountService = accountService;
        this.jwtService = jwtService;
    }

    @PostMapping("/signup")
    public ResponseEntity<ApiResponse<SignUpResponseData>> signUp(@RequestBody @Valid SignUpRequest signUpRequest) {
        TaiKhoan newAccount = accountService.signUp(signUpRequest, (VaiTro) null);
        if (businessNotificationService != null && newAccount != null) {
            String fullName = newAccount.getNguoi() != null ? newAccount.getNguoi().getHoTen() : null;
            businessNotificationService.onPatientSelfSignedUp(newAccount.getMaTaiKhoan(), fullName);
        }
        return ResponseEntity.ok(ApiResponse.ok(new SignUpResponseData(newAccount.getNguoi(), newAccount)));
    }

    @PostMapping("/logout")
    public ResponseEntity<ApiResponse<Object>> logOut(
            Authentication authentication,
            @RequestParam(name = "fcm_token", required = false) String fcmTokenParam,
            @RequestBody(required = false) java.util.Map<String, String> body) {
        Jwt token = (Jwt) authentication.getCredentials();
        assert token != null;
        jwtService.addTokenToBlacklist(token.getTokenValue());
        String fcmToken = fcmTokenParam != null ? fcmTokenParam : (body != null ? body.get("fcm_token") : null);
        if (fcmToken != null && !fcmToken.isBlank() && deviceTokenService != null) {
            try {
                Long maNguoi = Long.parseLong(authentication.getName());
                deviceTokenService.unregisterToken(maNguoi, fcmToken, "DANG_XUAT");
            } catch (Exception ignored) {
            }
        }
        return ResponseEntity.ok(ApiResponse.ok(new Object()));
    }

    @PostMapping("/change-password")
    public ResponseEntity<ApiResponse<Void>> changePassword(@RequestBody @Valid ChangePasswordRequest changePasswordRequest, Authentication authentication) {
        if (!changePasswordRequest.getNewPassword().equals(changePasswordRequest.getConfirmPassword())) {
            return ResponseEntity.badRequest().body(ApiResponseEnum.INVALID_PARAMETER_VALUE.getResponse());
        } else {
//            TaiKhoan account = accountDetails.getTaiKhoan();
            Long accountId = Long.parseLong(authentication.getName());
            accountService.changePassword(accountId, changePasswordRequest.getOldPassword(), changePasswordRequest.getNewPassword());
            return ResponseEntity.ok(ApiResponse.ok(null));
        }
    }

    @PostMapping({"/admin/create-staff", "/create-staff"})
    public ResponseEntity<ApiResponse<StaffCreationResponse>> createStaff(@Valid @RequestBody StaffCreationRequest staffCreationRequest) {
        TaiKhoan newAccount = accountService.createStaff(staffCreationRequest);
        if (businessNotificationService != null && newAccount != null) {
            String fullName = newAccount.getNguoi() != null ? newAccount.getNguoi().getHoTen() : null;
            String roleName = newAccount.getVaiTro() != null ? newAccount.getVaiTro().getTenHienThi() : null;
            businessNotificationService.onAdminCreatedAccount(newAccount.getMaTaiKhoan(), fullName, roleName);
        }
        return ResponseEntity.ok(ApiResponse.ok(new StaffCreationResponse(newAccount.getMaTaiKhoan(), staffCreationRequest)));
    }


    @ExceptionHandler(exception = ValidationException.class)
    public ResponseEntity<ApiResponse<Void>> insufficientArguments() {
        return ResponseEntity.badRequest().body(ApiResponseEnum.NOT_ENOUGH_PARAMETER.getResponse());
    }

    @ExceptionHandler(exception = UserExistsException.class)
    @ResponseStatus(code = HttpStatus.BAD_REQUEST)
    @ResponseBody
    public ApiResponse<Void> userExists() {
        return ApiResponseEnum.USER_EXISTED.getResponse();
    }

    @ExceptionHandler(exception = PasswordMismatchException.class)
    @ResponseStatus(code = HttpStatus.BAD_REQUEST)
    @ResponseBody
    public ApiResponse<Void> passwordMismatch() {
        return ApiResponseEnum.USER_NOT_VALIDATED.getResponse();
    }


}
