package ua.passporttrainer.media;

/** Indicates that an import source is not a supported, safe decoded image. */
public final class InvalidManagedMediaException extends IllegalArgumentException {

    public InvalidManagedMediaException(String message) {
        super(message);
    }

    public InvalidManagedMediaException(String message, Throwable cause) {
        super(message, cause);
    }
}
