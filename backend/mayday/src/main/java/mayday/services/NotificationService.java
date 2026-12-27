package mayday.services;

import lombok.RequiredArgsConstructor;
import mayday.dto.responses.ApiResponse;
import mayday.dto.responses.ApiResponseEnum;
import mayday.dto.responses.NotificationItemResponse;
import mayday.entities.thongbao.ThongBao;
import mayday.exceptions.api.ApiException;
import mayday.repositories.TaiKhoanRepository;
import mayday.repositories.ThongBaoRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
public class NotificationService {

    private static final int MAX_PAGE_SIZE = 100;

    private final TaiKhoanRepository taiKhoanRepository;
    private final ThongBaoRepository thongBaoRepository;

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

        List<NotificationItemResponse> data = thongBaoRepository
                .findVisibleNotifications(maTaiKhoan, appCode, PageRequest.of(page - 1, limit))
                .map(this::toResponse)
                .getContent();

        return ApiResponse.ok(data);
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
