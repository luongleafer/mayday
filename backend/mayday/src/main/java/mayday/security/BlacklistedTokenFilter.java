package mayday.security;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.ServletRequest;
import jakarta.servlet.ServletResponse;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import mayday.dto.responses.ApiResponseEnum;
import mayday.entities.nguoi.TaiKhoan;
import mayday.repositories.TaiKhoanRepository;
import mayday.repositories.TokenHetHanRepository;
import org.springframework.http.HttpStatus;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtException;
import org.springframework.web.filter.GenericFilterBean;

import java.io.IOException;

public class BlacklistedTokenFilter extends GenericFilterBean {

    private static final String AUTHORIZATION_HEADER = "Authorization";
    private static final String BEARER_PREFIX = "Bearer ";

    private final TokenHetHanRepository tokenHetHanRepository;
    private final JwtDecoder jwtDecoder;
    private final TaiKhoanRepository taiKhoanRepository;

    public BlacklistedTokenFilter(TokenHetHanRepository tokenHetHanRepository, JwtDecoder jwtDecoder, TaiKhoanRepository taiKhoanRepository) {
        this.tokenHetHanRepository = tokenHetHanRepository;
        this.jwtDecoder = jwtDecoder;
        this.taiKhoanRepository = taiKhoanRepository;
    }


    @Override
    public void doFilter(ServletRequest request,
                         ServletResponse response,
                         FilterChain chain) throws IOException, ServletException {
        var httpRequest = (HttpServletRequest) request;
        var httpResponse = (HttpServletResponse) response;
        var authHeader = httpRequest.getHeader(AUTHORIZATION_HEADER);
        if (authHeader == null || authHeader.isEmpty()) {
            chain.doFilter(request, response); // continue filter
            return;
        }
        var token = authHeader.substring(BEARER_PREFIX.length());
        if (tokenHetHanRepository.existsById(token)) {
            reject(httpResponse);
            return;
        }
        try {
            var jwt = jwtDecoder.decode(token);
            if (jwt.getSubject() == null) {
                reject(httpResponse);
                return;
            }
            Long personId = Long.parseLong(jwt.getSubject());
            var accountOpt = taiKhoanRepository.findByMaNguoi(personId);
            if (accountOpt.isEmpty() || !accountOpt.get().getTrangThaiHoatDong()) {
                reject(httpResponse);
                return;
            }
        } catch (JwtException exception) {
            reject(httpResponse);
            return;
        }
        chain.doFilter(request, response);
    }

    private void reject(HttpServletResponse response) throws IOException {
        ResponseUtils.writeResponse(response,
                                    HttpStatus.UNAUTHORIZED,
                                    ApiResponseEnum.INVALID_TOKEN.getResponse());

    }
}
