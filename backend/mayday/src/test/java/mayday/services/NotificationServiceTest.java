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
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.anyMap;
import static org.mockito.ArgumentMatchers.eq;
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

    @Mock
    private FcmPushService fcmPushService;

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
                .thenReturn(new PageImpl<>(List.of(notification)));

        var response = notificationService.getNotifications(101L, 1, 20);

        assertEquals("1000", response.code());
        assertEquals(1, response.data().size());
        assertEquals(17L, response.data().getFirst().maThongBao());
        assertEquals("DON_THUOC", response.data().getFirst().maLoaiThongBao());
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

    @Test
    void savesAndDispatchesTestPushNotification() {
        ThongBao saved = new ThongBao();
        saved.setMaThongBao(55L);
        saved.setMaTaiKhoan(42L);
        saved.setMaLoaiThongBao("HE_THONG");
        saved.setMaUngDung("DRMAYDAY_WEB");
        saved.setTieuDe("Tiêu đề thử");
        saved.setNoiDung("Nội dung thử");

        when(taiKhoanRepository.findActiveAccountIdByPersonId(101L)).thenReturn(Optional.of(42L));
        when(thongBaoRepository.save(org.mockito.ArgumentMatchers.any(ThongBao.class))).thenReturn(saved);

        var response = notificationService.sendTestNotification(101L, "Tiêu đề thử", "Nội dung thử");

        assertEquals("1000", response.getCode());
        assertEquals(55L, response.getData().maThongBao());
        verify(fcmPushService).sendToAccount(eq(42L), eq("Tiêu đề thử"), eq("Nội dung thử"), anyMap());
    }
}
