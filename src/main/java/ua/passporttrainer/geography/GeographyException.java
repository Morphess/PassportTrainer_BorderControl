package ua.passporttrainer.geography;

import java.util.Objects;

/** A scope cannot be safely resolved; callers must not substitute WORLD. */
public final class GeographyException extends RuntimeException {
    public enum Reason { UNREVIEWED_ENTITY, UNRESOLVED_ENTITY, REGISTRY_REVISION_MISMATCH }
    private final Reason reason;

    public GeographyException(Reason reason, String message) {
        super(message);
        this.reason = Objects.requireNonNull(reason, "reason");
    }

    public Reason reason() { return reason; }
}
