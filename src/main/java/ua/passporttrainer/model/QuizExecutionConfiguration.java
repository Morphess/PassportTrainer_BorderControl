package ua.passporttrainer.model;

import java.util.Objects;

/** Accepted runtime mode and source; identities/seed are captured only at start. */
public record QuizExecutionConfiguration(
        QuizMode mode, AssessmentExecutionDefinition executionDefinition
) {
    public QuizExecutionConfiguration {
        mode = Objects.requireNonNull(mode, "mode");
        executionDefinition = Objects.requireNonNull(executionDefinition, "executionDefinition");
        if (executionDefinition instanceof GeneratedExecutionDefinition generated
                && generated.configuration().mode() != mode) {
            throw new IllegalArgumentException("Generated mode must match execution mode");
        }
    }

    public static QuizExecutionConfiguration generated(QuizSessionConfiguration configuration) {
        return generated(configuration, GeographicScope.world(), GeographicScopePolicy.LEGACY_WORLD_V1);
    }

    public static QuizExecutionConfiguration generated(
            QuizSessionConfiguration configuration, GeographicScope scope, GeographicScopePolicy policy
    ) {
        return new QuizExecutionConfiguration(
                configuration.mode(), new GeneratedExecutionDefinition(configuration, scope, policy)
        );
    }
}
