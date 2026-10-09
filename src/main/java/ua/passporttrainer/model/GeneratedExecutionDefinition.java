package ua.passporttrainer.model;

import java.util.Objects;

public record GeneratedExecutionDefinition(QuizSessionConfiguration configuration)
        implements AssessmentExecutionDefinition {

    public GeneratedExecutionDefinition {
        configuration = Objects.requireNonNull(configuration, "configuration");
    }

    @Override
    public AssessmentSource source() {
        return AssessmentSource.GENERATED;
    }
}
