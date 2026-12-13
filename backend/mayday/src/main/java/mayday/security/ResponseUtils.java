package mayday.security;


import jakarta.servlet.http.HttpServletResponse;
import mayday.dto.responses.ApiResponse;
import org.springframework.http.HttpStatus;
import tools.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.nio.charset.Charset;

public class ResponseUtils {
    public static <T> void writeResponse(HttpServletResponse response,
                                         HttpStatus status,
                                         ApiResponse<T> body) throws IOException {
        response.setStatus(status.value());
        response.setCharacterEncoding(Charset.defaultCharset());
        response.setContentType("application/json");
        ObjectMapper mapper = new ObjectMapper();
        var writer = response.getWriter();
        mapper.writeValue(writer, body);
        response.flushBuffer();
    }
}
