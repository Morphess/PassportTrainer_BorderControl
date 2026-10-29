package ua.passporttrainer.model;

import java.util.Objects;
import java.util.Optional;

/** Launch-time constraints on an existing exact publication; nothing is persisted or inferred from its title. */
public record ScopedPublishedAssessmentExecutionDefinition(
        PublishedAssessmentExecutionDefinition publication,
        GeographicScope selectedScope,
        Optional<AdvancedAssessmentProfile> profile
) implements AssessmentExecutionDefinition {
    public ScopedPublishedAssessmentExecutionDefinition {
        publication = Objects.requireNonNull(publication, "publication");
        selectedScope = Objects.requireNonNull(selectedScope, "selectedScope");
        profile = Objects.requireNonNull(profile, "profile");
    }

    @Override
    public AssessmentSource source() { return AssessmentSource.AUTHORED; }
}
