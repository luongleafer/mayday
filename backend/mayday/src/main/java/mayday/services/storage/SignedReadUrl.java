package mayday.services.storage;

import java.net.URL;
import java.time.OffsetDateTime;

public record SignedReadUrl(URL url, OffsetDateTime expiresAt) {
}
