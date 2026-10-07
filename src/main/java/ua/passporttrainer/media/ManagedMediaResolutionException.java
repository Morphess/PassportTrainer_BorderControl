package ua.passporttrainer.media;

import java.util.Objects;

/** Typed failure for unsafe, unavailable, or integrity-invalid managed media. */
public final class ManagedMediaResolutionException extends RuntimeException {

    public enum Reason {
        INVALID_METADATA,
        INVALID_REFERENCE,
        MISSING_FILE,
        CHECKSUM_MISMATCH
    }

    private final Reason reason;

    public ManagedMediaResolutionException(Reason reason, String message) {
        super(message);
        this.reason = Objects.requireNonNull(reason, "reason");
    }

    public ManagedMediaResolutionException(Reason reason, String message, Throwable cause) {
        super(message, cause);
        this.reason = Objects.requireNonNull(reason, "reason");
    }

    public Reason reason() {
        return reason;
    }
}
