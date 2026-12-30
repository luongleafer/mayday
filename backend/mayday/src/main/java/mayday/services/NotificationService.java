package mayday.services;

import lombok.RequiredArgsConstructor;
import mayday.dto.responses.ApiResponse;
import mayday.dto.responses.ApiResponseEnum;
import mayday.dto.responses.NotificationItemResponse;
import mayday.dto.responses.NotificationListResponse;
import mayday.entities.thongbao.ThongBao;
import mayday.exceptions.api.ApiException;
import mayday.repositories.TaiKhoanRepository;
import mayday.repositories.ThongBaoRepository;
import jakarta.persistence.EntityManager;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class NotificationService {

    private static final int MAX_PAGE_SIZE = 100;

    private final TaiKhoanRepository taiKhoanRepository;
    private final ThongBaoRepository thongBaoRepository;
    private final JdbcTemplate jdbcTemplate;
    private final EntityManager entityManager;
    private final FcmPushService fcmPushService;

    @Value("${mayday.notifications.app-code:DRMAYDAY_WEB}")
    private String appCode;

    @Transactional(readOnly = true)
    public NotificationListResponse getNotifications(
            Long maNguoi,
            int page,
            int limit) {
        if (page < 1 || limit < 1 || limit > MAX_PAGE_SIZE) {
            throw new ApiException(
                    HttpStatus.BAD_REQUEST,
                    ApiResponseEnum.INVALID_PARAMETER_VALUE,
                    "page phải từ 1 trở lên; limit phải từ 1 đến " + MAX_PAGE_SIZE + "."
            );
        }

        Long maTaiKhoan = taiKhoanRepository.findActiveAccountIdByPersonId(maNguoi)
                .orElseThrow(() -> new ApiException(
                        HttpStatus.FORBIDDEN,
                        ApiResponseEnum.UNAUTHORIZED,
                        "Không tìm thấy tài khoản đang hoạt động."
                ));

        Page<ThongBao> notificationPage = thongBaoRepository
                .findVisibleNotifications(maTaiKhoan, appCode, PageRequest.of(page - 1, limit));

        List<NotificationItemResponse> data = notificationPage
                .map(this::toResponse)
                .getContent();

        long unreadCount = thongBaoRepository.countUnreadNotifications(maTaiKhoan, appCode);

        return NotificationListResponse.ok(
                data,
                notificationPage.getTotalElements(),
                unreadCount
        );
    }

    @Transactional
    public ApiResponse<NotificationItemResponse> markAsRead(Long maNguoi, Long maThongBao) {
        Long maTaiKhoan = taiKhoanRepository.findActiveAccountIdByPersonId(maNguoi)
                .orElseThrow(() -> new ApiException(
                        HttpStatus.FORBIDDEN,
                        ApiResponseEnum.UNAUTHORIZED,
                        "Không tìm thấy tài khoản đang hoạt động."
                ));

        ThongBao notification = thongBaoRepository.findById(maThongBao)
                .orElseThrow(() -> new ApiException(
                        HttpStatus.NOT_FOUND,
                        ApiResponseEnum.NOT_FOUND,
                        "Không tìm thấy thông báo."
                ));

        if (!notification.getMaTaiKhoan().equals(maTaiKhoan)) {
            throw new ApiException(
                    HttpStatus.FORBIDDEN,
                    ApiResponseEnum.UNAUTHORIZED,
                    "Bạn không có quyền cập nhật thông báo này."
            );
        }
        if (notification.getThoiDiemXoa() != null) {
            throw new ApiException(
                    HttpStatus.NOT_FOUND,
                    ApiResponseEnum.NOT_FOUND,
                    "Không tìm thấy thông báo."
            );
        }

        Boolean updated = jdbcTemplate.queryForObject("""
                SELECT public.fn_danh_dau_da_doc(?::bigint, ?::bigint)
                """, Boolean.class, maThongBao, maTaiKhoan);
        if (!Boolean.TRUE.equals(updated)) {
            throw new ApiException(
                    HttpStatus.NOT_FOUND,
                    ApiResponseEnum.NOT_FOUND,
                    "Không tìm thấy thông báo."
            );
        }

        entityManager.refresh(notification);
        return ApiResponse.ok(toResponse(notification));
    }

    @Transactional
    public ApiResponse<Map<String, Object>> deleteNotification(Long maNguoi, Long maThongBao) {
        Long maTaiKhoan = taiKhoanRepository.findActiveAccountIdByPersonId(maNguoi)
                .orElseThrow(() -> new ApiException(
                        HttpStatus.FORBIDDEN,
                        ApiResponseEnum.UNAUTHORIZED,
                        "Không tìm thấy tài khoản đang hoạt động."
                ));

        ThongBao notification = thongBaoRepository.findById(maThongBao)
                .orElseThrow(() -> new ApiException(
                        HttpStatus.NOT_FOUND,
                        ApiResponseEnum.NOT_FOUND,
                        "Không tìm thấy thông báo."
                ));

        if (!notification.getMaTaiKhoan().equals(maTaiKhoan)) {
            throw new ApiException(
                    HttpStatus.FORBIDDEN,
                    ApiResponseEnum.UNAUTHORIZED,
                    "Bạn không có quyền xóa thông báo này."
            );
        }
        if (notification.getThoiDiemXoa() != null) {
            throw new ApiException(
                    HttpStatus.NOT_FOUND,
                    ApiResponseEnum.NOT_FOUND,
                    "Không tìm thấy thông báo."
            );
        }

        Boolean deleted = jdbcTemplate.queryForObject("""
                SELECT public.fn_xoa_thong_bao(?::bigint, ?::bigint)
                """, Boolean.class, maThongBao, maTaiKhoan);
        if (!Boolean.TRUE.equals(deleted)) {
            throw new ApiException(
                    HttpStatus.NOT_FOUND,
                    ApiResponseEnum.NOT_FOUND,
                    "Không tìm thấy thông báo."
            );
        }

        return ApiResponse.ok(Map.of());
    }

    @Transactional
    public ApiResponse<NotificationItemResponse> sendTestNotification(
            Long maNguoi,
            String customTitle,
            String customBody) {
        Long maTaiKhoan = taiKhoanRepository.findActiveAccountIdByPersonId(maNguoi)
                .orElseThrow(() -> new ApiException(
                        HttpStatus.FORBIDDEN,
                        ApiResponseEnum.UNAUTHORIZED,
                        "Không tìm thấy tài khoản đang hoạt động."
                ));
        String title = (customTitle != null && !customTitle.isBlank())
                ? customTitle.trim()
                : "Thông báo test cho Mayday";
        if (title.length() > 200) {
            throw new ApiException(
                    HttpStatus.BAD_REQUEST,
                    ApiResponseEnum.INVALID_PARAMETER_VALUE,
                    "Tiêu đề thông báo tối đa 200 ký tự."
            );
        }
        String body = (customBody != null && !customBody.isBlank())
                ? customBody.trim()
                : "Kết nối tới FCM thành công";

        // 1. Lưu vào bảng thongbao để đồng bộ hộp thư trong ứng dụng
        ThongBao thongBao = new ThongBao();
        thongBao.setMaTaiKhoan(maTaiKhoan);
        thongBao.setMaLoaiThongBao("HE_THONG");
        thongBao.setMaUngDung(appCode);
        thongBao.setTieuDe(title);
        thongBao.setNoiDung(body);
        ThongBao saved = thongBaoRepository.save(thongBao);

        Map<String, String> pushData = Map.of(
                "ma_thong_bao", String.valueOf(saved.getMaThongBao()),
                "ma_loai_thong_bao", "HE_THONG",
                "url", "/notifications"
        );

        // 2. Gửi Push sau khi transaction commit để tránh giữ kết nối DB hoặc rollback nhầm
        if (TransactionSynchronizationManager.isActualTransactionActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    fcmPushService.sendToAccount(maTaiKhoan, title, body, pushData);
                }
            });
        } else {
            fcmPushService.sendToAccount(maTaiKhoan, title, body, pushData);
        }

        return ApiResponse.ok(toResponse(saved));
    }

    private NotificationItemResponse toResponse(ThongBao notification) {
        return new NotificationItemResponse(
                notification.getMaThongBao(),
                notification.getMaTaiKhoan(),
                notification.getMaLoaiThongBao(),
                notification.getMaUngDung(),
                notification.getTieuDe(),
                notification.getNoiDung(),
                notification.getDuLieu(),
                notification.getThoiDiemTao(),
                notification.getThoiDiemDoc()
        );
    }
}
