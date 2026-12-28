package mayday.services.storage;

public class UnsupportedImageFormatException extends IllegalArgumentException {

    public UnsupportedImageFormatException(String message) {
        super(message);
    }

    public UnsupportedImageFormatException(String message, Throwable cause) {
        super(message, cause);
    }
}
