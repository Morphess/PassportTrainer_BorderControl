package ua.passporttrainer.service;

import java.util.Objects;

/** Typed publication-preflight failure; no assessment state has changed when thrown. */
public final class AssessmentPublicationException extends IllegalStateException {

    public enum Reason {
        EMPTY_ASSESSMENT,
        DUPLICATE_QUESTION_VERSION,
        MISSING_QUESTION_VERSION,
        MISSING_QUESTION,
        QUESTION_NOT_ACTIVE,
        INCOMPATIBLE_QUESTION_GEOGRAPHY,
        MISSING_MEDIA,
        ARCHIVED_MEDIA,
        UNRESOLVABLE_MEDIA,
        UNSUPPORTED_CATALOGUE_MEDIA,
        GENERATED_COMPONENT_UNAVAILABLE,
        GENERATED_COMPONENT_FAILED
    }

    private final Reason reason;

    public AssessmentPublicationException(Reason reason, String message) {
        super(message);
        this.reason = Objects.requireNonNull(reason, "reason");
    }

    public AssessmentPublicationException(Reason reason, String message, Throwable cause) {
        super(message, cause);
        this.reason = Objects.requireNonNull(reason, "reason");
    }

    public Reason reason() {
        return reason;
    }
}
