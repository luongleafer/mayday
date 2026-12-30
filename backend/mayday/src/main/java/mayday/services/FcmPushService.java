package mayday.services;

import com.google.firebase.messaging.FirebaseMessaging;
import com.google.firebase.messaging.FirebaseMessagingException;
import com.google.firebase.messaging.Message;
import com.google.firebase.messaging.MessagingErrorCode;
import com.google.firebase.messaging.Notification;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Map;

@Slf4j
@Service
@RequiredArgsConstructor
public class FcmPushService {

    private final FirebaseMessaging firebaseMessaging;
    private final JdbcTemplate jdbcTemplate;

    @Value("${mayday.notifications.app-code:DRMAYDAY_WEB}")
    private String appCode;

    public void sendToAccount(Long maTaiKhoan, String title, String body, Map<String, String> data) {
        List<String> tokens = jdbcTemplate.queryForList("""
                SELECT token
                FROM public.v_thietbinhanthongbao_hieu_luc
                WHERE ma_tai_khoan = ?
                  AND ma_ung_dung = ?
                  AND nha_cung_cap = 'FCM'
                """, String.class, maTaiKhoan, appCode);

        if (tokens.isEmpty()) {
            log.info("Không có FCM token hiệu lực cho maTaiKhoan={} (appCode={}); bỏ qua gửi push.",
                    maTaiKhoan, appCode);
            return;
        }

        for (String token : tokens) {
            try {
                Message.Builder builder = Message.builder()
                        .setToken(token)
                        .setNotification(Notification.builder()
                                .setTitle(title != null ? title : "")
                                .setBody(body != null ? body : "")
                                .build());

                if (data != null && !data.isEmpty()) {
                    data.forEach((key, value) -> {
                        if (key != null && !key.isBlank() && value != null) {
                            builder.putData(key, value);
                        }
                    });
                }

                String messageId = firebaseMessaging.send(builder.build());
                log.info("Đã gửi FCM thành công cho maTaiKhoan={} (messageId={})", maTaiKhoan, messageId);
            } catch (FirebaseMessagingException ex) {
                MessagingErrorCode errorCode = ex.getMessagingErrorCode();
                if (errorCode == MessagingErrorCode.UNREGISTERED
                        || errorCode == MessagingErrorCode.SENDER_ID_MISMATCH) {
                    log.info("Vô hiệu hóa FCM token không còn hợp lệ cho maTaiKhoan={} (errorCode={})",
                            maTaiKhoan, errorCode);
                    jdbcTemplate.queryForObject("""
                            SELECT public.fn_go_thiet_bi(
                                'FCM'::text, ?::text, 'TOKEN_HET_HIEU_LUC'::text, ?::bigint
                            )
                            """, Integer.class, token, maTaiKhoan);
                } else {
                    log.warn("Gửi FCM thất bại cho maTaiKhoan={} (errorCode={}): {}",
                            maTaiKhoan, errorCode, ex.getMessage());
                }
            } catch (RuntimeException ex) {
                log.warn("Lỗi không mong đợi khi gửi FCM cho maTaiKhoan={}: {}", maTaiKhoan, ex.getMessage());
            }
        }
    }
}
