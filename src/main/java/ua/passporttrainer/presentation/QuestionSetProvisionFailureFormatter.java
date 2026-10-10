package ua.passporttrainer.presentation;

import java.util.Objects;
import java.util.ResourceBundle;

import ua.passporttrainer.service.QuestionSetProvisionException;

/** Presentation-safe provisioning errors: never expose dependency IDs or filesystem paths. */
public final class QuestionSetProvisionFailureFormatter {
    private final ResourceBundle resources;

    public QuestionSetProvisionFailureFormatter(ResourceBundle resources) {
        this.resources = Objects.requireNonNull(resources, "resources");
    }

    public String format(QuestionSetProvisionException failure) {
        Objects.requireNonNull(failure, "failure");
        String key = switch (failure.reason()) {
            case ASSESSMENT_ARCHIVED -> "examination.authored.error.archived";
            case VERSION_MISMATCH -> "examination.authored.error.stale";
            case ASSESSMENT_NOT_FOUND, VERSION_NOT_FOUND, NO_PUBLISHED_VERSION ->
                    "examination.authored.error.unavailable";
            case MISSING_MEDIA -> "examination.authored.error.mediaMissing";
            case MEDIA_CHECKSUM_MISMATCH -> "examination.authored.error.checksum";
            case INVALID_MEDIA_METADATA, MEDIA_CONTAINMENT, INVALID_CATALOGUE_REFERENCE,
                    UNSUPPORTED_MEDIA_REFERENCE -> "examination.authored.error.mediaInvalid";
            case MISSING_QUESTION_VERSION, INVALID_SNAPSHOT -> "examination.authored.error.content";
            case REPOSITORY_FAILURE -> "examination.authored.error.load";
            case GENERATED_COMPONENT_FAILED -> "examination.hybrid.error.generation";
            case GEOGRAPHIC_SCOPE_FAILURE -> "geography.runtime.failure";
            case UNSUPPORTED_SOURCE -> "examination.failure.unexpected";
        };
        return resources.getString(key);
    }
}
