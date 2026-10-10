package ua.passporttrainer.model;

import java.util.Objects;

/** Identifies an exact immutable HYBRID publication; generator configuration is never controller supplied. */
public record HybridAssessmentExecutionDefinition(String assessmentId, String versionId)
        implements AssessmentExecutionDefinition {
    public HybridAssessmentExecutionDefinition {
        Objects.requireNonNull(assessmentId, "assessmentId");
        Objects.requireNonNull(versionId, "versionId");
        if (assessmentId.isBlank() || versionId.isBlank()) {
            throw new IllegalArgumentException("Published assessment identities must not be blank");
        }
    }

    @Override
    public AssessmentSource source() {
        return AssessmentSource.HYBRID;
    }
}
