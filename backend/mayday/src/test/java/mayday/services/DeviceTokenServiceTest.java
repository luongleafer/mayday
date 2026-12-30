package mayday.services;

import mayday.dto.requests.RegisterDeviceTokenRequest;
import mayday.entities.thongbao.ThietBiNhanThongBao;
import mayday.repositories.TaiKhoanRepository;
import mayday.repositories.ThietBiNhanThongBaoRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.util.ReflectionTestUtils;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class DeviceTokenServiceTest {

    @Mock
    private TaiKhoanRepository taiKhoanRepository;

    @Mock
    private ThietBiNhanThongBaoRepository thietBiNhanThongBaoRepository;

    @Mock
    private JdbcTemplate jdbcTemplate;

    @InjectMocks
    private DeviceTokenService deviceTokenService;

    @BeforeEach
    void setUp() {
        ReflectionTestUtils.setField(deviceTokenService, "appCode", "DRMAYDAY_WEB");
    }

    @Test
    void registersFcmTokenForAuthenticatedAccount() {
        RegisterDeviceTokenRequest request = new RegisterDeviceTokenRequest();
        request.setFcmToken(" fcm-token ");
        request.setDeviceType("android");

        ThietBiNhanThongBao savedDevice = new ThietBiNhanThongBao();
        savedDevice.setMaThietBi(23L);
        savedDevice.setMaTaiKhoan(42L);
        savedDevice.setMaUngDung("DRMAYDAY_WEB");
        savedDevice.setNhaCungCap("FCM");
        savedDevice.setNenTang("ANDROID");
        savedDevice.setToken("fcm-token");

        when(taiKhoanRepository.findActiveAccountIdByPersonId(101L)).thenReturn(Optional.of(42L));
        when(jdbcTemplate.queryForObject(anyString(), eq(Long.class), any(Object[].class))).thenReturn(23L);
        when(thietBiNhanThongBaoRepository.findById(23L)).thenReturn(Optional.of(savedDevice));

        var response = deviceTokenService.registerToken(101L, request);

        assertEquals("1000", response.getCode());
        assertEquals(23L, response.getData().maThietBi());
        assertEquals(42L, response.getData().maTaiKhoan());
        assertEquals("FCM", response.getData().nhaCungCap());
        assertEquals("ANDROID", response.getData().nenTang());
        assertEquals("fcm-token", response.getData().token());
        verify(taiKhoanRepository).findActiveAccountIdByPersonId(101L);
    }

    @Test
    void unregistersFcmTokenForAuthenticatedAccount() {
        when(taiKhoanRepository.findActiveAccountIdByPersonId(101L)).thenReturn(Optional.of(42L));
        when(jdbcTemplate.queryForObject(anyString(), eq(Integer.class), any(Object[].class))).thenReturn(1);

        var response = deviceTokenService.unregisterToken(101L, " fcm-token ", "NGUOI_DUNG_TAT");

        assertEquals("1000", response.getCode());
        assertEquals(1, response.getData().get("removed_count"));
        verify(taiKhoanRepository).findActiveAccountIdByPersonId(101L);
    }
}
