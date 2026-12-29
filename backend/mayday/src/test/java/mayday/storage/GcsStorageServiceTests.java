package mayday.storage;

import com.google.cloud.storage.BlobId;
import com.google.cloud.storage.BlobInfo;
import com.google.cloud.storage.Storage;
import mayday.services.storage.GcsUploadException;
import com.google.cloud.storage.StorageException;
import mayday.services.storage.GcsStorageService;
import mayday.services.storage.SignedReadUrl;
import mayday.services.storage.UnsupportedImageFormatException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.net.URL;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.Arrays;
import java.util.concurrent.TimeUnit;
import java.util.zip.CRC32;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class GcsStorageServiceTests {

    private Storage storage;
    private GcsStorageService service;

    @BeforeEach
    void setUp() {
        storage = mock(Storage.class);
        service = new GcsStorageService(storage, "private-test-bucket");
    }

    @Test
    void rejectsStorageOperationsWithoutConfiguredBucket() throws IOException {
        var unconfiguredService = new GcsStorageService(storage, " ");
        String objectName = "images/12345678-1234-1234-1234-123456789abc";
        byte[] image = validPngBytes();

        assertThrows(StorageException.class, () -> unconfiguredService.uploadImage(image, "image/png"));
        assertThrows(StorageException.class, () -> unconfiguredService.createSignedReadUrl(objectName));
        assertThrows(StorageException.class, () -> unconfiguredService.deleteImage(objectName));
        verifyNoInteractions(storage);
    }

    @Test
    void uploadsWithGeneratedObjectNameAndImageMetadata() throws IOException {
        byte[] image = validPngBytes();

        String objectName = service.uploadImage(image, "image/png");

        assertTrue(objectName.matches("images/[0-9a-f-]{36}"));
        ArgumentCaptor<BlobInfo> blobInfoCaptor = ArgumentCaptor.forClass(BlobInfo.class);
        verify(storage).create(blobInfoCaptor.capture(), eq(image), any(Storage.BlobTargetOption[].class));
        BlobInfo uploadedBlob = blobInfoCaptor.getValue();
        assertEquals("private-test-bucket", uploadedBlob.getBucket());
        assertEquals(objectName, uploadedBlob.getName());
        assertEquals("image/png", uploadedBlob.getContentType());
    }

    @Test
    void rejectsImageLargerThanTenMegabytesBeforeUploading() {
        byte[] oversizedImage = new byte[GcsStorageService.MAX_IMAGE_SIZE_BYTES + 1];

        assertThrows(IllegalArgumentException.class, () -> service.uploadImage(oversizedImage, "image/png"));

        verifyNoInteractions(storage);
    }

    @Test
    void acceptsImageAtTenMegabyteLimit() throws IOException {
        byte[] validPng = validPngBytes();
        byte[] imageAtLimit = Arrays.copyOf(validPng, GcsStorageService.MAX_IMAGE_SIZE_BYTES);

        assertTrue(service.uploadImage(imageAtLimit, "image/png").startsWith("images/"));

        verify(storage).create(any(BlobInfo.class), eq(imageAtLimit), any(Storage.BlobTargetOption[].class));
    }

    @Test
    void rejectsNonImageContentTypeBeforeUploading() {
        assertThrows(UnsupportedImageFormatException.class,
                () -> service.uploadImage(new byte[]{1}, "application/pdf"));

        verifyNoInteractions(storage);
    }

    @Test
    void wrapsUnexpectedCloudClientUploadFailures() throws IOException {
        byte[] image = validPngBytes();
        when(storage.create(any(BlobInfo.class), eq(image), any(Storage.BlobTargetOption[].class)))
                .thenThrow(new IllegalStateException("client unavailable"));

        assertThrows(GcsUploadException.class, () -> service.uploadImage(image, "image/png"));
    }

    @Test
    void rejectsUnsupportedRasterContentType() throws IOException {
        assertThrows(UnsupportedImageFormatException.class,
                () -> service.uploadImage(validPngBytes(), "image/tiff"));

        verifyNoInteractions(storage);
    }

    @Test
    void rejectsImageBytesThatDoNotMatchDeclaredMimeType() throws IOException {
        assertThrows(IllegalArgumentException.class,
                () -> service.uploadImage(validPngBytes(), "image/jpeg"));

        verifyNoInteractions(storage);
    }

    @Test
    void rejectsInvalidImageBytes() {
        assertThrows(IllegalArgumentException.class,
                () -> service.uploadImage(new byte[]{1, 2, 3}, "image/png"));

        verifyNoInteractions(storage);
    }

    @Test
    void rejectsOversizedImageDimensionsBeforeDecoding() throws IOException {
        byte[] image = pngWithDimensions(9000, 1);

        IllegalArgumentException exception = assertThrows(
                IllegalArgumentException.class,
                () -> service.uploadImage(image, "image/png")
        );

        assertEquals("Image dimensions exceed supported limits", exception.getMessage());
        verifyNoInteractions(storage);
    }

    @Test
    void rejectsExcessiveDecodedPixelCountBeforeDecoding() throws IOException {
        byte[] image = pngWithDimensions(4000, 4000);

        IllegalArgumentException exception = assertThrows(
                IllegalArgumentException.class,
                () -> service.uploadImage(image, "image/png")
        );

        assertEquals("Image dimensions exceed supported limits", exception.getMessage());
        verifyNoInteractions(storage);
    }

    @Test
    void rejectsObjectNamesThatWereNotGeneratedByTheService() {
        assertThrows(IllegalArgumentException.class, () -> service.deleteImage("../private-object"));
        assertThrows(IllegalArgumentException.class, () -> service.createSignedReadUrl("images/not-a-uuid"));

        verifyNoInteractions(storage);
    }

    @Test
    void deletingAnAbsentObjectIsAnIdempotentNoOp() {
        String objectName = "images/123e4567-e89b-12d3-a456-426614174000";
        when(storage.delete(BlobId.of("private-test-bucket", objectName))).thenReturn(false);

        assertDoesNotThrow(() -> service.deleteImage(objectName));

        verify(storage).delete(BlobId.of("private-test-bucket", objectName));
    }

    @Test
    void createsShortLivedSignedReadUrl() throws Exception {
        String objectName = "images/123e4567-e89b-12d3-a456-426614174000";
        URL signedUrl = new URL("https://storage.example/signed-image"
                + "?X-Goog-Date=20261228T010000Z&X-Goog-Expires=900&X-Goog-Signature=irrelevant");
        when(storage.signUrl(
                any(BlobInfo.class),
                eq(15L),
                eq(TimeUnit.MINUTES),
                any(Storage.SignUrlOption[].class)
        )).thenReturn(signedUrl);

        SignedReadUrl actualUrl = service.createSignedReadUrl(objectName);

        ArgumentCaptor<BlobInfo> blobInfoCaptor = ArgumentCaptor.forClass(BlobInfo.class);
        verify(storage).signUrl(
                blobInfoCaptor.capture(),
                eq(15L),
                eq(TimeUnit.MINUTES),
                any(Storage.SignUrlOption[].class)
        );
        assertEquals(objectName, blobInfoCaptor.getValue().getName());
        assertEquals(signedUrl, actualUrl.url());
        assertEquals("2026-12-28T01:15Z", actualUrl.expiresAt().toString());
    }

    @Test
    void surfacesSignedUrlCreationFailures() {
        String objectName = "images/123e4567-e89b-12d3-a456-426614174000";
        IllegalStateException signingFailure = new IllegalStateException("signing unavailable");
        when(storage.signUrl(
                any(BlobInfo.class),
                eq(15L),
                eq(TimeUnit.MINUTES),
                any(Storage.SignUrlOption[].class)
        )).thenThrow(signingFailure);

        IllegalStateException actual = assertThrows(
                IllegalStateException.class,
                () -> service.createSignedReadUrl(objectName)
        );

        assertSame(signingFailure, actual);
    }

    private byte[] validPngBytes() throws IOException {
        BufferedImage image = new BufferedImage(1, 1, BufferedImage.TYPE_INT_RGB);
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        assertTrue(ImageIO.write(image, "png", output));
        return output.toByteArray();
    }

    private byte[] pngWithDimensions(int width, int height) throws IOException {
        byte[] png = validPngBytes();
        ByteBuffer buffer = ByteBuffer.wrap(png).order(ByteOrder.BIG_ENDIAN);
        buffer.putInt(16, width);
        buffer.putInt(20, height);

        CRC32 headerCrc = new CRC32();
        headerCrc.update(png, 12, 17);
        buffer.putInt(29, (int) headerCrc.getValue());
        return png;
    }
}
