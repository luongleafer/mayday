package mayday.services.notifications;

import mayday.entities.thongbao.ThongBao;
import mayday.repositories.TaiKhoanRepository;
import mayday.repositories.ThongBaoRepository;
import mayday.services.FcmPushService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyMap;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class NotificationDispatchAndBusinessTest {

    @Mock
    private ThongBaoRepository thongBaoRepository;

    @Mock
    private TaiKhoanRepository taiKhoanRepository;

    @Mock
    private JdbcTemplate jdbcTemplate;

    @Mock
    private FcmPushService fcmPushService;

    private NotificationDispatchService dispatchService;
    private BusinessNotificationService businessService;
    private NotificationSchedulerService schedulerService;

    @BeforeEach
    void setUp() {
        dispatchService = new NotificationDispatchService(
                thongBaoRepository, taiKhoanRepository, jdbcTemplate, fcmPushService, null);
        ReflectionTestUtils.setField(dispatchService, "appCode", "DRMAYDAY_WEB");

        businessService = new BusinessNotificationService(dispatchService, jdbcTemplate);
        schedulerService = new NotificationSchedulerService(jdbcTemplate, dispatchService, businessService);
        ReflectionTestUtils.setField(schedulerService, "pendingRecordTimeoutMinutes", 30L);
        ReflectionTestUtils.setField(schedulerService, "labTimeoutHours", 24L);

        lenient().when(thongBaoRepository.saveAndFlush(any(ThongBao.class))).thenAnswer(inv -> {
            ThongBao tb = inv.getArgument(0);
            tb.setMaThongBao(100L);
            return tb;
        });
        lenient().when(jdbcTemplate.queryForObject(
                org.mockito.ArgumentMatchers.contains("du_lieu ->> 'dedup_key'"),
                eq(Boolean.class), any(), any()))
                .thenReturn(false);
    }

    @Test
    void dispatchNotifyPersonSavesAndPushes() {
        when(taiKhoanRepository.findActiveAccountIdByPersonId(11L)).thenReturn(Optional.of(501L));

        dispatchService.notifyPerson(
                11L,
                NotificationType.DON_THUOC,
                "Bạn có đơn thuốc mới",
                "Chi tiết đơn thuốc.",
                Map.of("ma_ho_so", 7L, "url", "/my-medical-record/7"),
                true
        );

        ArgumentCaptor<ThongBao> captor = ArgumentCaptor.forClass(ThongBao.class);
        verify(thongBaoRepository).saveAndFlush(captor.capture());
        assertEquals(501L, captor.getValue().getMaTaiKhoan());
        assertEquals("DON_THUOC", captor.getValue().getMaLoaiThongBao());
        assertEquals("DRMAYDAY_WEB", captor.getValue().getMaUngDung());
        verify(fcmPushService).sendToAccount(eq(501L), eq("Bạn có đơn thuốc mới"), eq("Chi tiết đơn thuốc."), anyMap());
    }

    @Test
    void dispatchSkipsWhenDedupKeyAlreadyExists() {
        when(taiKhoanRepository.findActiveAccountIdByPersonId(11L)).thenReturn(Optional.of(501L));
        when(jdbcTemplate.queryForObject(
                org.mockito.ArgumentMatchers.contains("du_lieu ->> 'dedup_key'"),
                eq(Boolean.class), eq(501L), eq("DEDUP_1")))
                .thenReturn(true);

        dispatchService.notifyPerson(
                11L,
                NotificationType.NHAC_TAI_KHAM,
                "Nhắc lịch",
                "Nội dung",
                Map.of("dedup_key", "DEDUP_1"),
                true
        );

        verify(thongBaoRepository, never()).saveAndFlush(any());
        verify(fcmPushService, never()).sendToAccount(any(), any(), any(), any());
    }

    @Test
    void medicalRecordAndLabNotificationsRespectRecipientsAndPrivacy() {
        when(taiKhoanRepository.findActiveAccountIdByPersonId(10L)).thenReturn(Optional.of(100L));
        when(taiKhoanRepository.findActiveAccountIdByPersonId(20L)).thenReturn(Optional.of(200L));
        when(jdbcTemplate.queryForList(anyString(), eq(Long.class), eq("receptionist"), eq("doctor")))
                .thenReturn(List.of(300L, 301L));
        lenient().when(jdbcTemplate.queryForList(
                org.mockito.ArgumentMatchers.contains("SELECT ho_ten FROM public.nguoi"),
                eq(String.class), eq(10L)))
                .thenReturn(List.of("Nguyễn Văn An"));
        lenient().when(jdbcTemplate.queryForList(
                org.mockito.ArgumentMatchers.contains("SELECT ho_ten FROM public.nguoi"),
                eq(String.class), eq(20L)))
                .thenReturn(List.of("Trần Thị Bình"));
        lenient().when(jdbcTemplate.queryForList(
                org.mockito.ArgumentMatchers.contains("SELECT ho_ten FROM public.nguoi"),
                eq(String.class), eq(20L)))
                .thenReturn(List.of("BS. Trần Thị Bình"));
        lenient().when(jdbcTemplate.queryForList(
                org.mockito.ArgumentMatchers.contains("FROM public.chitietphieuxetnghiem"),
                eq(String.class), eq(99L)))
                .thenReturn(List.of("Định lượng IgE toàn phần"));

        // 4.1.1: Tạo hồ sơ mới
        businessService.onMedicalRecordCreatedPending(88L, 10L, "CAP");
        // 4.6.4 & 4.6.5: Có kết quả xét nghiệm bất thường - không lộ giá trị kết quả vào tiêu đề
        businessService.onLabResultsRecorded(88L, 99L, 10L, 20L, true, true);

        ArgumentCaptor<ThongBao> captor = ArgumentCaptor.forClass(ThongBao.class);
        verify(thongBaoRepository, times(5)).saveAndFlush(captor.capture());

        List<ThongBao> saved = captor.getAllValues();
        ThongBao staffRecordNotif = saved.stream()
                .filter(t -> t.getMaTaiKhoan().equals(300L) && "HO_SO_BENH_AN".equals(t.getMaLoaiThongBao()))
                .findFirst()
                .orElseThrow();
        assertTrue(staffRecordNotif.getTieuDe().contains("Nguyễn Văn An"));
        assertTrue(staffRecordNotif.getNoiDung().contains("Nguyễn Văn An"));
        assertTrue(staffRecordNotif.getNoiDung().contains("Mề đay cấp tính"));
        assertFalse(staffRecordNotif.getNoiDung().contains("#88"));
        assertFalse(staffRecordNotif.getNoiDung().contains("CAP"));

        ThongBao patientLabNotif = saved.stream()
                .filter(t -> t.getMaTaiKhoan().equals(100L) && "KET_QUA_CAN_LAM_SANG".equals(t.getMaLoaiThongBao()))
                .findFirst()
                .orElseThrow();
        assertFalse(patientLabNotif.getTieuDe().contains("IgE"));
        assertTrue(patientLabNotif.getTieuDe().contains("cần lưu ý"));
        assertTrue(patientLabNotif.getNoiDung().contains("Định lượng IgE toàn phần"));
        assertTrue(patientLabNotif.getNoiDung().contains("Trần Thị Bình"));
        assertFalse(patientLabNotif.getNoiDung().contains("#99"));

        ThongBao doctorLabNotif = saved.stream()
                .filter(t -> t.getMaTaiKhoan().equals(200L) && "KET_QUA_CAN_LAM_SANG".equals(t.getMaLoaiThongBao()))
                .findFirst()
                .orElseThrow();
        assertTrue(doctorLabNotif.getTieuDe().contains("Nguyễn Văn An"));
        assertTrue(doctorLabNotif.getNoiDung().contains("Nguyễn Văn An"));
    }

    @Test
    void uas7HighScoreAndRedFlagEmergencyNotifyDoctorsAndStaff() {
        when(taiKhoanRepository.findActiveAccountIdByPersonId(10L)).thenReturn(Optional.of(100L));
        when(taiKhoanRepository.findActiveAccountIdByPersonId(20L)).thenReturn(Optional.of(200L));
        when(jdbcTemplate.queryForList(
                org.mockito.ArgumentMatchers.contains("FROM public.phienkham"),
                eq(Long.class), eq(77L)))
                .thenReturn(List.of(20L));
        when(jdbcTemplate.queryForList(anyString(), eq(Long.class), eq("doctor"), eq("receptionist"), eq("admin")))
                .thenReturn(List.of(200L, 300L, 400L));

        // 4.4.2: Điểm nặng (>= 5) cảnh báo bác sĩ
        businessService.onUas7DailyScoreRecorded(10L, 77L, LocalDate.of(2026, 12, 30), 6);
        // 4.4.7: Báo động đỏ / gọi cấp cứu
        businessService.onRedFlagEmergency(10L, 555L, true);

        ArgumentCaptor<ThongBao> captor = ArgumentCaptor.forClass(ThongBao.class);
        verify(thongBaoRepository, times(6)).saveAndFlush(captor.capture());
        assertTrue(captor.getAllValues().stream()
                .anyMatch(t -> t.getMaTaiKhoan().equals(200L) && "NHAC_NHAT_KY".equals(t.getMaLoaiThongBao())));
        assertTrue(captor.getAllValues().stream()
                .anyMatch(t -> t.getMaTaiKhoan().equals(300L) && "CANH_BAO_KHAN_CAP".equals(t.getMaLoaiThongBao())));
    }

    @Test
    void schedulerDispatchesFollowUpAndPrescriptionReminders() {
        LocalDate today = LocalDate.of(2026, 12, 30);
        when(taiKhoanRepository.findActiveAccountIdByPersonId(10L)).thenReturn(Optional.of(100L));
        when(taiKhoanRepository.findActiveAccountIdByPersonId(20L)).thenReturn(Optional.of(200L));
        lenient().when(jdbcTemplate.queryForList(
                org.mockito.ArgumentMatchers.contains("SELECT ho_ten FROM public.nguoi"),
                eq(String.class), eq(10L)))
                .thenReturn(List.of("Nguyễn Văn An"));
        lenient().when(jdbcTemplate.queryForList(
                org.mockito.ArgumentMatchers.contains("SELECT ho_ten FROM public.nguoi"),
                eq(String.class), eq(20L)))
                .thenReturn(List.of("Trần Thị Bình"));
        lenient().when(jdbcTemplate.queryForList(
                org.mockito.ArgumentMatchers.contains("FROM public.chitietdonthuoc"),
                eq(String.class), eq(71L)))
                .thenReturn(List.of("Desloratadin 5mg"));

        // 4.2.5: Lịch tái khám hôm nay
        when(jdbcTemplate.queryForList(
                org.mockito.ArgumentMatchers.contains("ngay_hen_tai_kham IN"),
                eq(today), eq(today.plusDays(1)), eq(today.plusDays(3))))
                .thenReturn(List.of(Map.of(
                        "ma_phien_kham", 12L,
                        "ma_ho_so", 88L,
                        "ma_bac_si", 20L,
                        "ngay_hen_tai_kham", java.sql.Date.valueOf(today),
                        "ma_benh_nhan", 10L,
                        "loai_benh_an", "MAN"
                )));
        when(jdbcTemplate.queryForList(
                org.mockito.ArgumentMatchers.contains("p.ngay_hen_tai_kham < ?"),
                eq(today), eq(today.minusDays(30))))
                .thenReturn(List.of());

        schedulerService.checkFollowUpAppointments(today);

        // 4.5.5: Đơn thuốc 7 ngày tạo 6 ngày trước -> kết thúc ngày mai
        when(jdbcTemplate.queryForList(
                org.mockito.ArgumentMatchers.contains("FROM public.donthuoc"),
                any(OffsetDateTime.class)))
                .thenReturn(List.of(Map.of(
                        "ma_don_thuoc", 71L,
                        "ma_ho_so", 88L,
                        "thoi_diem_tao", OffsetDateTime.of(2026, 12, 24, 9, 0, 0, 0, java.time.ZoneOffset.ofHours(7)),
                        "thoi_gian_dung", "7 ngày",
                        "ma_benh_nhan", 10L
                )));

        schedulerService.checkPrescriptionsNearingCompletion(today);

        ArgumentCaptor<ThongBao> captor = ArgumentCaptor.forClass(ThongBao.class);
        verify(thongBaoRepository, times(3)).saveAndFlush(captor.capture());
        List<ThongBao> allSaved = captor.getAllValues();
        Set<String> types = allSaved.stream()
                .map(ThongBao::getMaLoaiThongBao)
                .collect(java.util.stream.Collectors.toSet());
        assertTrue(types.contains("NHAC_TAI_KHAM"));
        assertTrue(types.contains("DON_THUOC"));
        assertTrue(allSaved.stream().anyMatch(n -> n.getNoiDung().contains("Mề đay mạn tính") && n.getNoiDung().contains("30/12/2026") && n.getNoiDung().contains("Trần Thị Bình")));
        assertTrue(allSaved.stream().anyMatch(n -> n.getNoiDung().contains("Desloratadin 5mg") && n.getNoiDung().contains("31/12/2026")));
        assertTrue(allSaved.stream().noneMatch(n -> n.getNoiDung().contains("#88") || n.getNoiDung().contains("#71")));
    }

    @Test
    void securityAndDeviceAndSystemBroadcastCoverRemainingFlows() {
        when(jdbcTemplate.queryForList(
                org.mockito.ArgumentMatchers.contains("FROM public.taikhoan WHERE trang_thai_hoat_dong = TRUE"),
                eq(Long.class)))
                .thenReturn(List.of(100L, 200L));

        // 4.7.9: Reuse refresh token
        when(jdbcTemplate.queryForList(anyString(), eq(Long.class), eq("admin")))
                .thenReturn(List.of(400L));
        businessService.onRefreshTokenReuseDetected(100L, 9L);

        // 4.9.2 & 4.9.3: Transfer & remove device token
        businessService.onDeviceTokenRegistered(100L, 5L, true);
        businessService.onDeviceTokenRemoved(100L, "NGUOI_DUNG_TAT");

        // 4.9.4: Broadcast
        int count = dispatchService.notifyAllActiveUsers(
                List.of(), null, NotificationType.HE_THONG,
                "Bảo trì hệ thống", "Hệ thống bảo trì lúc 23:00.", Map.of("url", "/notifications"), false);
        assertEquals(2, count);

        verify(thongBaoRepository, times(6)).saveAndFlush(any(ThongBao.class));
        // 4.9.3 does not send push, 4.9.4 had sendPush=false
        verify(fcmPushService, times(3)).sendToAccount(any(), any(), any(), anyMap());
    }
}
