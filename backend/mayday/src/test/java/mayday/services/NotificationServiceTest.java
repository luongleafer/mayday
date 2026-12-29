package mayday.services;

import mayday.entities.thongbao.ThongBao;
import mayday.exceptions.api.ApiException;
import mayday.repositories.TaiKhoanRepository;
import mayday.repositories.ThongBaoRepository;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.util.ReflectionTestUtils;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class NotificationServiceTest {

    @Mock
    private TaiKhoanRepository taiKhoanRepository;

    @Mock
    private ThongBaoRepository thongBaoRepository;

    @Mock
    private JdbcTemplate jdbcTemplate;

    @Mock
    private EntityManager entityManager;

    @InjectMocks
    private NotificationService notificationService;

    @BeforeEach
    void setUp() {
        ReflectionTestUtils.setField(notificationService, "appCode", "DRMAYDAY_WEB");
    }

    @Test
    void listsCurrentUsersNotificationsForCurrentApp() {
        ThongBao notification = new ThongBao();
        notification.setMaThongBao(17L);
        notification.setMaTaiKhoan(42L);
        notification.setMaLoaiThongBao("DON_THUOC");
        notification.setTieuDe("Đơn thuốc mới");

        when(taiKhoanRepository.findActiveAccountIdByPersonId(101L)).thenReturn(Optional.of(42L));
        when(thongBaoRepository.findVisibleNotifications(42L, "DRMAYDAY_WEB", PageRequest.of(0, 20)))
                .thenReturn(new PageImpl<>(List.of(notification), PageRequest.of(0, 20), 23));

        var response = notificationService.getNotifications(101L, 1, 20);

        assertEquals("1000", response.getCode());
        assertEquals(1, response.getData().size());
        assertEquals(23, ((mayday.dto.responses.PaginatedResponse<?>) response).getTotalRecords());
        assertEquals(17L, response.getData().getFirst().maThongBao());
        assertEquals("DON_THUOC", response.getData().getFirst().maLoaiThongBao());
        verify(taiKhoanRepository).findActiveAccountIdByPersonId(101L);
        verify(thongBaoRepository).findVisibleNotifications(42L, "DRMAYDAY_WEB", PageRequest.of(0, 20));
    }

    @Test
    void rejectsPageNumbersBelowOne() {
        assertThrows(ApiException.class, () -> notificationService.getNotifications(101L, 0, 20));
    }

    @Test
    void marksOwnedNotificationAsRead() {
        ThongBao notification = new ThongBao();
        notification.setMaThongBao(17L);
        notification.setMaTaiKhoan(42L);
        notification.setMaLoaiThongBao("DON_THUOC");
        notification.setTieuDe("Đơn thuốc mới");

        when(taiKhoanRepository.findActiveAccountIdByPersonId(101L)).thenReturn(Optional.of(42L));
        when(thongBaoRepository.findById(17L)).thenReturn(Optional.of(notification));
        when(jdbcTemplate.queryForObject(
                org.mockito.ArgumentMatchers.anyString(),
                org.mockito.ArgumentMatchers.eq(Boolean.class),
                org.mockito.ArgumentMatchers.eq(17L),
                org.mockito.ArgumentMatchers.eq(42L)
        )).thenReturn(true);

        var response = notificationService.markAsRead(101L, 17L);

        assertEquals("1000", response.getCode());
        assertEquals(17L, response.getData().maThongBao());
        verify(entityManager).refresh(notification);
    }

    @Test
    void rejectsMarkingAnotherUsersNotificationAsRead() {
        ThongBao notification = new ThongBao();
        notification.setMaThongBao(17L);
        notification.setMaTaiKhoan(99L);

        when(taiKhoanRepository.findActiveAccountIdByPersonId(101L)).thenReturn(Optional.of(42L));
        when(thongBaoRepository.findById(17L)).thenReturn(Optional.of(notification));

        assertThrows(ApiException.class, () -> notificationService.markAsRead(101L, 17L));
    }

    @Test
    void softDeletesOwnedNotification() {
        ThongBao notification = new ThongBao();
        notification.setMaThongBao(17L);
        notification.setMaTaiKhoan(42L);
        notification.setMaLoaiThongBao("DON_THUOC");
        notification.setTieuDe("Đơn thuốc mới");

        when(taiKhoanRepository.findActiveAccountIdByPersonId(101L)).thenReturn(Optional.of(42L));
        when(thongBaoRepository.findById(17L)).thenReturn(Optional.of(notification));
        when(jdbcTemplate.queryForObject(
                org.mockito.ArgumentMatchers.anyString(),
                org.mockito.ArgumentMatchers.eq(Boolean.class),
                org.mockito.ArgumentMatchers.eq(17L),
                org.mockito.ArgumentMatchers.eq(42L)
        )).thenReturn(true);

        var response = notificationService.deleteNotification(101L, 17L);

        assertEquals("1000", response.getCode());
        assertEquals(true, response.getData().isEmpty());
    }

    @Test
    void rejectsDeletingAnotherUsersNotification() {
        ThongBao notification = new ThongBao();
        notification.setMaThongBao(17L);
        notification.setMaTaiKhoan(99L);

        when(taiKhoanRepository.findActiveAccountIdByPersonId(101L)).thenReturn(Optional.of(42L));
        when(thongBaoRepository.findById(17L)).thenReturn(Optional.of(notification));

        assertThrows(ApiException.class, () -> notificationService.deleteNotification(101L, 17L));
    }
}
