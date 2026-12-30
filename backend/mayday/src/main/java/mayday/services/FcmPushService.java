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

        for (String token : tokens) {
            try {
                Message.Builder builder = Message.builder()
                        .setToken(token)
                        .setNotification(Notification.builder()
                                .setTitle(title)
                                .setBody(body)
                                .build());

                if (data != null && !data.isEmpty()) {
                    builder.putAllData(data);
                }

                firebaseMessaging.send(builder.build());
            } catch (FirebaseMessagingException ex) {
                MessagingErrorCode errorCode = ex.getMessagingErrorCode();
                if (errorCode == MessagingErrorCode.UNREGISTERED
                        || errorCode == MessagingErrorCode.INVALID_ARGUMENT) {
                    jdbcTemplate.queryForObject("""
                            SELECT public.fn_go_thiet_bi(
                                'FCM'::text, ?::text, 'TOKEN_HET_HIEU_LUC'::text, ?::bigint
                            )
                            """, Integer.class, token, maTaiKhoan);
                } else {
                    log.warn("Gửi FCM thất bại cho maTaiKhoan={}: {}", maTaiKhoan, ex.getMessage());
                }
            }
        }
    }
}
