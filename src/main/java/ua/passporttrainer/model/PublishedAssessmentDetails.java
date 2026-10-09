package ua.passporttrainer.model;

import java.util.Objects;

/** Immutable publication display identity captured by the provider, not looked up after start. */
public record PublishedAssessmentDetails(String title, int versionNumber) {
    public PublishedAssessmentDetails {
        title = Objects.requireNonNull(title, "title");
        if (title.isBlank() || versionNumber <= 0) {
            throw new IllegalArgumentException("Publication requires a title and positive version number");
        }
    }
}
