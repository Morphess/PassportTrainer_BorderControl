package ua.passporttrainer.model;

import java.util.Objects;

public record GeneratedExecutionDefinition(
        QuizSessionConfiguration configuration,
        GeographicScope geographicScope,
        GeographicScopePolicy scopePolicy
)
        implements AssessmentExecutionDefinition {

    public GeneratedExecutionDefinition {
        configuration = Objects.requireNonNull(configuration, "configuration");
        geographicScope = Objects.requireNonNull(geographicScope, "geographicScope");
        scopePolicy = Objects.requireNonNull(scopePolicy, "scopePolicy");
        scopePolicy.validate(geographicScope);
    }

    @Override
    public AssessmentSource source() {
        return AssessmentSource.GENERATED;
    }
}
