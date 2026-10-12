package ua.passporttrainer.service;

/** A catalogue identity or its safely resolved source is unavailable; never an external path fallback. */
public final class CatalogueMediaSelectionException extends IllegalArgumentException {
    public enum Reason { INVALID_REFERENCE, SOURCE_UNAVAILABLE }

    private final Reason reason;

    public CatalogueMediaSelectionException(Reason reason, String message) {
        super(message);
        this.reason = java.util.Objects.requireNonNull(reason, "reason");
    }

    public CatalogueMediaSelectionException(Reason reason, String message, Throwable cause) {
        super(message, cause);
        this.reason = java.util.Objects.requireNonNull(reason, "reason");
    }

    public Reason reason() { return reason; }
}
