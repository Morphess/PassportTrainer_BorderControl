package ua.passporttrainer.model;

import java.util.Objects;

/** Coordinator-owned runtime facts plus an explicit immutable source definition. */
public record QuestionSetRequest(
        long sessionId,
        long userId,
        QuizMode mode,
        long randomSeed,
        AssessmentExecutionDefinition executionDefinition
) {
    public QuestionSetRequest {
        if (sessionId <= 0 || userId < 0) {
            throw new IllegalArgumentException("Session ID must be positive and user ID nonnegative");
        }
        mode = Objects.requireNonNull(mode, "mode");
        executionDefinition = Objects.requireNonNull(executionDefinition, "executionDefinition");
        if (executionDefinition instanceof GeneratedExecutionDefinition generated
                && generated.configuration().mode() != mode) {
            throw new IllegalArgumentException("Generated mode must match request mode");
        }
    }
}
