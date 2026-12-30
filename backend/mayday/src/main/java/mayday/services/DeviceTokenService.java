package mayday.services;

import lombok.RequiredArgsConstructor;
import mayday.dto.requests.RegisterDeviceTokenRequest;
import mayday.dto.responses.ApiResponse;
import mayday.dto.responses.ApiResponseEnum;
import mayday.dto.responses.DeviceTokenRegistrationResponse;
import mayday.entities.thongbao.ThietBiNhanThongBao;
import mayday.exceptions.api.ApiException;
import mayday.repositories.TaiKhoanRepository;
import mayday.repositories.ThietBiNhanThongBaoRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Locale;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class DeviceTokenService {

    private final TaiKhoanRepository taiKhoanRepository;
    private final ThietBiNhanThongBaoRepository thietBiNhanThongBaoRepository;
    private final JdbcTemplate jdbcTemplate;

    @Value("${mayday.notifications.app-code:DRMAYDAY_WEB}")
    private String appCode;

    @Transactional
    public ApiResponse<DeviceTokenRegistrationResponse> registerToken(
            Long maNguoi,
            RegisterDeviceTokenRequest request) {
        Long maTaiKhoan = taiKhoanRepository.findActiveAccountIdByPersonId(maNguoi)
                .orElseThrow(() -> new ApiException(
                        HttpStatus.FORBIDDEN,
                        ApiResponseEnum.UNAUTHORIZED,
                        "Không tìm thấy tài khoản đang hoạt động."
                ));

        String nenTang = request.getDeviceType() == null || request.getDeviceType().isBlank()
                ? null
                : request.getDeviceType().trim().toUpperCase(Locale.ROOT);

        Long maThietBi = jdbcTemplate.queryForObject("""
                SELECT public.fn_dang_ky_thiet_bi(
                    ?::bigint, ?::text, 'FCM'::text, ?::text, ?::text, NULL::bigint, NULL::jsonb
                )
                """, Long.class, maTaiKhoan, appCode, request.getFcmToken().trim(), nenTang);

        ThietBiNhanThongBao thietBi = thietBiNhanThongBaoRepository.findById(maThietBi)
                .orElseThrow(() -> new ApiException(
                        HttpStatus.INTERNAL_SERVER_ERROR,
                        ApiResponseEnum.EXCEPTION,
                        "Không đọc lại được thiết bị vừa đăng ký."
                ));

        DeviceTokenRegistrationResponse data = new DeviceTokenRegistrationResponse(
                thietBi.getMaThietBi(),
                thietBi.getMaTaiKhoan(),
                thietBi.getMaUngDung(),
                thietBi.getNhaCungCap(),
                thietBi.getNenTang(),
                thietBi.getToken(),
                thietBi.getThoiDiemTao(),
                thietBi.getThoiDiemCapNhat()
        );
        return ApiResponse.ok(data);
    }

    @Transactional
    public ApiResponse<Map<String, Object>> unregisterToken(
            Long maNguoi,
            String fcmToken,
            String reason) {
        Long maTaiKhoan = taiKhoanRepository.findActiveAccountIdByPersonId(maNguoi)
                .orElseThrow(() -> new ApiException(
                        HttpStatus.FORBIDDEN,
                        ApiResponseEnum.UNAUTHORIZED,
                        "Không tìm thấy tài khoản đang hoạt động."
                ));

        if (fcmToken == null || fcmToken.isBlank()) {
            throw new ApiException(
                    HttpStatus.BAD_REQUEST,
                    ApiResponseEnum.NOT_ENOUGH_PARAMETER,
                    "Thiếu FCM token để gỡ đăng ký."
            );
        }

        String lyDo = (reason == null || reason.isBlank()) ? "NGUOI_DUNG_TAT" : reason.trim().toUpperCase(Locale.ROOT);
        Integer removed = jdbcTemplate.queryForObject("""
                SELECT public.fn_go_thiet_bi(
                    'FCM'::text, ?::text, ?::text, ?::bigint
                )
                """, Integer.class, fcmToken.trim(), lyDo, maTaiKhoan);

        return ApiResponse.ok(Map.of("removed_count", removed == null ? 0 : removed));
    }
}
