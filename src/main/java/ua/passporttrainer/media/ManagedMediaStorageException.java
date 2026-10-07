package ua.passporttrainer.media;

/** Indicates that managed media storage could not complete a filesystem operation. */
public final class ManagedMediaStorageException extends RuntimeException {

    public ManagedMediaStorageException(String message) {
        super(message);
    }

    public ManagedMediaStorageException(String message, Throwable cause) {
        super(message, cause);
    }
}
