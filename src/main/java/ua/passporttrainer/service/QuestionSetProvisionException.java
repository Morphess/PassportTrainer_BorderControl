package ua.passporttrainer.service;

import java.util.Objects;

/** A required snapshot or media dependency failed before session creation. */
public final class QuestionSetProvisionException extends RuntimeException {
    public enum Reason {
        UNSUPPORTED_SOURCE, ASSESSMENT_NOT_FOUND, VERSION_NOT_FOUND, ASSESSMENT_ARCHIVED,
        NO_PUBLISHED_VERSION, VERSION_MISMATCH, MISSING_QUESTION_VERSION, INVALID_SNAPSHOT,
        MISSING_MEDIA, INVALID_MEDIA_METADATA, MEDIA_CONTAINMENT, MEDIA_CHECKSUM_MISMATCH,
        INVALID_CATALOGUE_REFERENCE, UNSUPPORTED_MEDIA_REFERENCE, REPOSITORY_FAILURE,
        GENERATED_COMPONENT_FAILED, GEOGRAPHIC_SCOPE_FAILURE
    }

    private final Reason reason;

    public QuestionSetProvisionException(Reason reason, String message) {
        super(message);
        this.reason = Objects.requireNonNull(reason, "reason");
    }

    public QuestionSetProvisionException(Reason reason, String message, Throwable cause) {
        super(message, cause);
        this.reason = Objects.requireNonNull(reason, "reason");
    }

    public Reason reason() {
        return reason;
    }
}
