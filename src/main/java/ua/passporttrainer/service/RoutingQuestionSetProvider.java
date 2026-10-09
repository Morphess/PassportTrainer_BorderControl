package ua.passporttrainer.service;

import java.util.Objects;
import ua.passporttrainer.model.QuestionSet;
import ua.passporttrainer.model.QuestionSetRequest;

/** Explicit source dispatch without fallback or global source state. */
public final class RoutingQuestionSetProvider implements QuestionSetProvider {
    private final QuestionSetProvider generated;
    private final QuestionSetProvider authored;

    public RoutingQuestionSetProvider(QuestionSetProvider generated, QuestionSetProvider authored) {
        this.generated = Objects.requireNonNull(generated, "generated");
        this.authored = Objects.requireNonNull(authored, "authored");
    }

    @Override
    public QuestionSet provide(QuestionSetRequest request) {
        Objects.requireNonNull(request, "request");
        return switch (request.executionDefinition().source()) {
            case GENERATED -> generated.provide(request);
            case AUTHORED -> authored.provide(request);
            case HYBRID -> throw new QuestionSetProvisionException(
                    QuestionSetProvisionException.Reason.UNSUPPORTED_SOURCE,
                    "Hybrid execution is not supported"
            );
        };
    }
}
