package mayday.configurations;

import com.google.auth.oauth2.GoogleCredentials;
import com.google.firebase.FirebaseApp;
import com.google.firebase.FirebaseOptions;
import com.google.firebase.internal.ApacheHttp2Transport;
import com.google.firebase.messaging.FirebaseMessaging;
import lombok.extern.slf4j.Slf4j;
import org.apache.hc.client5.http.impl.async.CloseableHttpAsyncClient;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;

@Slf4j
@Configuration
public class FirebaseConfig {

    @Value("${mayday.firebase.credentials-path:}")
    private String credentialsPath;

    @Value("${mayday.firebase.project-id:}")
    private String projectId;

    @Bean
    public FirebaseApp firebaseApp() {
        if (!FirebaseApp.getApps().isEmpty()) {
            return FirebaseApp.getInstance();
        }

        GoogleCredentials credentials;
        if (credentialsPath != null && !credentialsPath.isBlank()) {
            String trimmedPath = credentialsPath.trim();
            log.info("Khởi tạo FirebaseApp từ file credentials: {}", trimmedPath);
            try (InputStream serviceAccount = new FileInputStream(trimmedPath)) {
                credentials = GoogleCredentials.fromStream(serviceAccount);
            } catch (IOException ex) {
                log.warn("Không đọc được file Firebase credentials ({}); bỏ qua khởi tạo FirebaseApp: {}",
                        trimmedPath, ex.getMessage());
                return null;
            }
        } else {
            log.info("Khởi tạo FirebaseApp bằng Application Default Credentials (GCP IAM)");
            try {
                credentials = GoogleCredentials.getApplicationDefault();
            } catch (IOException ex) {
                log.warn("Chưa cấu hình Firebase credentials/ADC; bỏ qua khởi tạo FirebaseApp ở môi trường hiện tại: {}",
                        ex.getMessage());
                return null;
            }
        }

        // httpclient5 5.6+ auto-decompresses while preserving Content-Encoding, causing double-gunzip ("Not in GZIP format").
        CloseableHttpAsyncClient httpClient = ApacheHttp2Transport.defaultHttpAsyncClientBuilder()
                .disableContentCompression()
                .build();

        FirebaseOptions.Builder optionsBuilder = FirebaseOptions.builder()
                .setCredentials(credentials)
                .setHttpTransport(new ApacheHttp2Transport(httpClient));
        if (projectId != null && !projectId.isBlank()) {
            optionsBuilder.setProjectId(projectId.trim());
        }

        return FirebaseApp.initializeApp(optionsBuilder.build());
    }

    @Bean
    public FirebaseMessaging firebaseMessaging(ObjectProvider<FirebaseApp> firebaseAppProvider) {
        FirebaseApp firebaseApp = firebaseAppProvider.getIfAvailable();
        if (firebaseApp == null) {
            return null;
        }
        return FirebaseMessaging.getInstance(firebaseApp);
    }
}
