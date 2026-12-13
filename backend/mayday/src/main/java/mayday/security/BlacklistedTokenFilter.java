package mayday.security;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.ServletRequest;
import jakarta.servlet.ServletResponse;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import mayday.dto.responses.ApiResponseEnum;
import mayday.repositories.TokenHetHanRepository;
import org.springframework.http.HttpStatus;
import org.springframework.web.filter.GenericFilterBean;

import java.io.IOException;

public class BlacklistedTokenFilter extends GenericFilterBean {

    private static final String AUTHORIZATION_HEADER = "Authorization";
    private static final String BEARER_PREFIX = "Bearer ";

    private final TokenHetHanRepository tokenHetHanRepository;

    public BlacklistedTokenFilter(TokenHetHanRepository tokenHetHanRepository) {
        this.tokenHetHanRepository = tokenHetHanRepository;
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
            ResponseUtils.writeResponse(httpResponse,
                                        HttpStatus.UNAUTHORIZED,
                                        ApiResponseEnum.INVALID_TOKEN.getResponse());
            return;
        }
        chain.doFilter(request, response);
    }
}
