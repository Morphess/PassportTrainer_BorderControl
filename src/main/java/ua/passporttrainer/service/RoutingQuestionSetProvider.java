package ua.passporttrainer.service;

import java.util.Objects;
import ua.passporttrainer.model.QuestionSet;
import ua.passporttrainer.model.QuestionSetRequest;

/** Explicit source dispatch without fallback or global source state. */
public final class RoutingQuestionSetProvider implements QuestionSetProvider {
    private final QuestionSetProvider generated;
    private final QuestionSetProvider authored;
    private final QuestionSetProvider hybrid;

    public RoutingQuestionSetProvider(QuestionSetProvider generated, QuestionSetProvider authored, QuestionSetProvider hybrid) {
        this.generated = Objects.requireNonNull(generated, "generated");
        this.authored = Objects.requireNonNull(authored, "authored");
        this.hybrid = Objects.requireNonNull(hybrid, "hybrid");
    }

    @Override
    public QuestionSet provide(QuestionSetRequest request) {
        Objects.requireNonNull(request, "request");
        return switch (request.executionDefinition().source()) {
            case GENERATED -> generated.provide(request);
            case AUTHORED -> authored.provide(request);
            case HYBRID -> hybrid.provide(request);
        };
    }
}
