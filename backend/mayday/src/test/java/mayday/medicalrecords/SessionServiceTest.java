package mayday.medicalrecords;

import mayday.dto.requests.CreateSessionRequest;
import mayday.exceptions.api.ApiException;
import mayday.services.hosobenhan.SessionService;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.http.HttpStatus;
import java.util.List;
import java.util.Map;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.mockito.ArgumentMatchers.*;

class SessionServiceTest {
    @Test
    void pendingRecordCannotCreateVisitOrWriteAnyRows() {
        JdbcTemplate jdbc = mock(JdbcTemplate.class);
        when(jdbc.queryForList(contains("from hosobenhan"), eq(3L))).thenReturn(List.of(Map.of("trang_thai", "pending")));
        ApiException error = assertThrows(ApiException.class, () -> new SessionService(jdbc).createSession(3L, new CreateSessionRequest(null, null, null, 2L, null), 2L));
        assertEquals(HttpStatus.CONFLICT, error.getStatus());
        verify(jdbc, never()).update(anyString(), any(Object[].class));
    }

    @Test
    void cannotCreateVisitUnderAnotherDoctor() {
        JdbcTemplate jdbc = mock(JdbcTemplate.class);
        when(jdbc.queryForList(contains("from hosobenhan"), eq(3L))).thenReturn(List.of(Map.of("trang_thai", "in_progress")));
        when(jdbc.queryForObject(contains("from nhanvien"), eq(Boolean.class), eq(2L))).thenReturn(true);
        ApiException error = assertThrows(ApiException.class, () -> new SessionService(jdbc).createSession(3L, new CreateSessionRequest(9L, null, null, 2L, null), 2L));
        assertEquals(HttpStatus.FORBIDDEN, error.getStatus());
        verify(jdbc, never()).update(anyString(), any(Object[].class));
    }

    @Test
    void privateTemplateOfAnotherDoctorIsDeniedBeforeWrites() {
        JdbcTemplate jdbc = mock(JdbcTemplate.class);
        when(jdbc.queryForList(contains("from hosobenhan"), eq(3L))).thenReturn(List.of(Map.of("trang_thai", "in_progress")));
        when(jdbc.queryForObject(contains("from nhanvien"), eq(Boolean.class), eq(2L))).thenReturn(true);
        when(jdbc.queryForList(contains("from maubieu"), eq(2L))).thenReturn(List.of(Map.of("loai_mau", "BENH_AN", "trang_thai", "DANG_DUNG", "pham_vi_chia_se", "RIENG_TU", "ma_nguoi_tao", 9L)));
        ApiException error = assertThrows(ApiException.class, () -> new SessionService(jdbc).createSession(3L, new CreateSessionRequest(null, null, null, 2L, null), 2L));
        assertEquals(HttpStatus.FORBIDDEN, error.getStatus());
        verify(jdbc, never()).update(anyString(), any(Object[].class));
    }
}
