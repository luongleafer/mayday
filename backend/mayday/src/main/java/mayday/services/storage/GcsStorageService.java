package mayday.services.storage;

import com.google.cloud.storage.BlobId;
import com.google.cloud.storage.BlobInfo;
import com.google.cloud.storage.Storage;
import com.google.cloud.storage.StorageException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Lazy;
import org.springframework.http.InvalidMediaTypeException;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;

import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.stream.ImageInputStream;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.net.URL;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.Iterator;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import java.util.regex.Pattern;

@Service
@Lazy
public class GcsStorageService {

    public static final int MAX_IMAGE_SIZE_BYTES = 10 * 1024 * 1024;
    private static final String IMAGE_OBJECT_PREFIX = "images/";
    private static final long SIGNED_URL_DURATION_MINUTES = 15;
    private static final long SIGNED_URL_DURATION_SECONDS = TimeUnit.MINUTES.toSeconds(SIGNED_URL_DURATION_MINUTES);
    private static final int MAX_IMAGE_DIMENSION = 8192;
    private static final long MAX_IMAGE_PIXELS = 12_000_000L;
    // standard 36-char uuid to ensure image path generation safety
    private static final Pattern SERVER_GENERATED_OBJECT_NAME = Pattern.compile(
            "images/[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}"
    );
    private static final Map<String, String> SUPPORTED_IMAGE_FORMATS = Map.of(
            "image/jpeg", "JPEG",
            "image/png", "PNG",
            "image/gif", "GIF",
            "image/bmp", "BMP"
    );

    private final Storage storage;
    private final String bucketName;

    public GcsStorageService(
            Storage storage,
            @Value("${mayday.storage.gcs.bucket:}") String bucketName
    ) {
        this.storage = storage;
        this.bucketName = bucketName.strip();
    }

    public String uploadImage(byte[] imageBytes, String contentType) {
        String mimeType = validateImage(imageBytes, contentType);

        String objectName = IMAGE_OBJECT_PREFIX + UUID.randomUUID();
        BlobInfo blobInfo = BlobInfo.newBuilder(BlobId.of(requireBucket(), objectName))
                .setContentType(mimeType)
                .build();
        try {
            storage.create(blobInfo, imageBytes);
        } catch (RuntimeException exception) {
            if (exception instanceof StorageException storageException) {
                throw storageException;
            }
            throw new GcsUploadException("GCS image upload failed", exception);
        }
        return objectName;
    }

    public void deleteImage(String objectName) {
        // GCS returns false when the object is already absent; that is an idempotent no-op
        storage.delete(BlobId.of(requireBucket(), requireObjectName(objectName)));
    }

    public SignedReadUrl createSignedReadUrl(String objectName) {
        BlobInfo blobInfo = BlobInfo.newBuilder(BlobId.of(bucketName, requireObjectName(objectName)))
                .build();
        URL url = storage.signUrl(
                blobInfo,
                SIGNED_URL_DURATION_MINUTES,
                TimeUnit.MINUTES,
                Storage.SignUrlOption.withV4Signature()
        );
        return new SignedReadUrl(url, resolveExpiration(url));
    }

    String requireBucket() {
        if (bucketName.isEmpty()) {
            throw new StorageException(503, "Configure mayday.storage.gcs.bucket to use image storage");
        }
        return bucketName;
    }

    private String validateImage(byte[] imageBytes, String contentType) {
        if (imageBytes == null || imageBytes.length == 0) {
            throw new IllegalArgumentException("Image bytes must not be empty");
        }
        if (imageBytes.length > MAX_IMAGE_SIZE_BYTES) {
            throw new IllegalArgumentException("Image must not exceed 10 MiB");
        }
        if (contentType == null) {
            throw new UnsupportedImageFormatException("Image content type is required");
        }

        MediaType declaredType;
        try {
            declaredType = MediaType.parseMediaType(contentType);
        } catch (InvalidMediaTypeException exception) {
            throw new UnsupportedImageFormatException("Unsupported image content type", exception);
        }
        String mimeType = (declaredType.getType() + "/" + declaredType.getSubtype()).toLowerCase(Locale.ROOT);
        String expectedFormat = SUPPORTED_IMAGE_FORMATS.get(mimeType);
        if (expectedFormat == null) {
            throw new UnsupportedImageFormatException("Unsupported image content type");
        }
        validateImageBytes(imageBytes, expectedFormat);
        return mimeType;
    }

    private void validateImageBytes(byte[] imageBytes, String expectedFormat) {
        try (ImageInputStream imageInput = ImageIO.createImageInputStream(new ByteArrayInputStream(imageBytes))) {
            if (imageInput == null) {
                throw new IllegalArgumentException("Image bytes are not a valid supported raster image");
            }

            Iterator<ImageReader> readers = ImageIO.getImageReaders(imageInput);
            if (!readers.hasNext()) {
                throw new IllegalArgumentException("Image bytes are not a valid supported raster image");
            }

            ImageReader reader = readers.next();
            try {
                reader.setInput(imageInput, true, true);
                if (!expectedFormat.equalsIgnoreCase(reader.getFormatName())) {
                    throw new IllegalArgumentException("Image bytes do not match the declared content type");
                }
                int width = reader.getWidth(0);
                int height = reader.getHeight(0);
                if (width <= 0 || height <= 0
                        || width > MAX_IMAGE_DIMENSION || height > MAX_IMAGE_DIMENSION
                        || (long) width * height > MAX_IMAGE_PIXELS) {
                    throw new IllegalArgumentException("Image dimensions exceed supported limits");
                }
                BufferedImage decodedImage = reader.read(0);
                if (decodedImage == null) {
                    throw new IllegalArgumentException("Image bytes are not a valid supported raster image");
                }
            } finally {
                reader.dispose();
            }
        } catch (IOException exception) {
            throw new IllegalArgumentException("Image bytes are not a valid supported raster image", exception);
        }
    }

    private String requireObjectName(String objectName) {
        if (objectName == null || !SERVER_GENERATED_OBJECT_NAME.matcher(objectName).matches()) {
            throw new IllegalArgumentException("Stored object name must match images/<UUID>");
        }
        return objectName;
    }

    private OffsetDateTime resolveExpiration(URL signedUrl) {
        String signedAt = null;
        Long expiresInSeconds = null;
        String query = signedUrl.getQuery();
        if (query != null) {
            for (String part : query.split("&")) {
                String[] pair = part.split("=", 2);
                if (pair.length != 2) {
                    continue;
                }
                String key = URLDecoder.decode(pair[0], StandardCharsets.UTF_8);
                String value = URLDecoder.decode(pair[1], StandardCharsets.UTF_8);
                if ("X-Goog-Date".equals(key)) {
                    signedAt = value;
                } else if ("X-Goog-Expires".equals(key)) {
                    try {
                        expiresInSeconds = Long.parseLong(value);
                    } catch (NumberFormatException ignored) {
                        expiresInSeconds = null;
                    }
                }
            }
        }
        if (signedAt != null && expiresInSeconds != null && expiresInSeconds > 0) {
            Instant start = LocalDateTime.parse(signedAt, DateTimeFormatter.ofPattern("uuuuMMdd'T'HHmmss'Z'"))
                    .toInstant(ZoneOffset.UTC);
            return OffsetDateTime.ofInstant(start.plusSeconds(expiresInSeconds), ZoneOffset.UTC);
        }
        return OffsetDateTime.now(ZoneOffset.UTC).plusSeconds(SIGNED_URL_DURATION_SECONDS);
    }
}
