package ua.passporttrainer.model;

import java.util.Objects;

/** References an exact immutable publication, never an editable draft. */
public record PublishedAssessmentExecutionDefinition(String assessmentId, String versionId)
        implements AssessmentExecutionDefinition {

    public PublishedAssessmentExecutionDefinition {
        assessmentId = requireText(assessmentId, "assessmentId");
        versionId = requireText(versionId, "versionId");
    }

    @Override
    public AssessmentSource source() {
        return AssessmentSource.AUTHORED;
    }

    private static String requireText(String value, String name) {
        Objects.requireNonNull(value, name);
        if (value.isBlank()) {
            throw new IllegalArgumentException(name + " must not be blank");
        }
        return value;
    }
}
