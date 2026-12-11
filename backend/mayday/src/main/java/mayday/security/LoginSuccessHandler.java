package mayday.security;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import mayday.dto.responses.ApiResponse;
import mayday.dto.responses.LoginSuccessResponse;
import mayday.entities.nguoi.TaiKhoan;
import mayday.services.JwtService;
import org.jspecify.annotations.NonNull;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.security.web.authentication.AuthenticationSuccessHandler;

import java.io.IOException;

public class LoginSuccessHandler implements AuthenticationSuccessHandler {

    private final JwtService jwtService;

    public LoginSuccessHandler(JwtService jwtService) {
        this.jwtService = jwtService;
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
        var jwtToken = jwtService.generateJwtForAccount(accountDetails);
        var loginResponse = ApiResponse.ok(new LoginSuccessResponse(taiKhoan, jwtToken));
        ResponseUtils.writeResponse(response, HttpStatus.OK, loginResponse);
    }
}
