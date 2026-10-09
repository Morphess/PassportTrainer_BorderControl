package ua.passporttrainer.presentation;

import java.util.Objects;

import ua.passporttrainer.model.AssessmentState;

/** Localized assessment-list row with stable identity hidden from display columns. */
public record AssessmentListItemPresentation(
        String assessmentId,
        AssessmentState state,
        boolean retainedDraft,
        String lifecycle,
        String title,
        String version,
        String updatedAt
) {
    public AssessmentListItemPresentation {
        assessmentId = requireText(assessmentId, "assessmentId");
        state = Objects.requireNonNull(state, "state");
        lifecycle = requireText(lifecycle, "lifecycle");
        title = requireText(title, "title");
        version = requireText(version, "version");
        updatedAt = requireText(updatedAt, "updatedAt");
    }

    private static String requireText(String value, String name) {
        Objects.requireNonNull(value, name);
        if (value.isBlank()) {
            throw new IllegalArgumentException(name + " must not be blank");
        }
        return value;
    }
}
