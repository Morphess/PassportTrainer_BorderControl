package ua.passporttrainer.model;

import java.util.Objects;

/** Aggregate metadata paired with its retained draft definition. */
public record AssessmentDraftDefinition(
        AssessmentDefinition assessment,
        AssessmentDraft draft
) {
    public AssessmentDraftDefinition {
        assessment = Objects.requireNonNull(assessment, "assessment");
        draft = Objects.requireNonNull(draft, "draft");
        if (!assessment.assessmentId().equals(draft.assessmentId())) {
            throw new IllegalArgumentException("assessment and draft IDs must match");
        }
        if (assessment.state() != AssessmentState.DRAFT
                && assessment.state() != AssessmentState.ARCHIVED) {
            throw new IllegalArgumentException(
                    "assessment must be in DRAFT or ARCHIVED state"
            );
        }
    }
}
