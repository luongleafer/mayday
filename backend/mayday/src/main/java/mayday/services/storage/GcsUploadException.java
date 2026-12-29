package mayday.services.storage;

public class GcsUploadException extends RuntimeException {

    public GcsUploadException(String message, Throwable cause) {
        super(message, cause);
    }
}
