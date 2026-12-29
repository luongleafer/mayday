package mayday.services;

import lombok.RequiredArgsConstructor;
import mayday.dto.responses.ApiResponse;
import mayday.dto.responses.ApiResponseEnum;
import mayday.dto.responses.NotificationItemResponse;
import mayday.dto.responses.PaginatedResponse;
import mayday.entities.thongbao.ThongBao;
import mayday.exceptions.api.ApiException;
import mayday.repositories.TaiKhoanRepository;
import mayday.repositories.ThongBaoRepository;
import jakarta.persistence.EntityManager;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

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

    @Value("${mayday.notifications.app-code:DRMAYDAY_WEB}")
    private String appCode;

    @Transactional(readOnly = true)
    public ApiResponse<List<NotificationItemResponse>> getNotifications(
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

        var notifications = thongBaoRepository
                .findVisibleNotifications(maTaiKhoan, appCode, PageRequest.of(page - 1, limit))
                .map(this::toResponse);

        return new PaginatedResponse<>(notifications.getContent(), notifications.getTotalElements());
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
