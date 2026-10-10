package ua.passporttrainer.service;

import java.util.Objects;

import ua.passporttrainer.model.QuestionSet;
import ua.passporttrainer.model.GeneratedExecutionDefinition;
import ua.passporttrainer.model.QuestionSetRequest;
import ua.passporttrainer.model.QuizSessionConfiguration;
import ua.passporttrainer.model.QuizGenerationRequest;

/** Supplies generated questions through the existing canonical generation rules. */
public final class GeneratedQuestionSetProvider implements QuestionSetProvider {

    private final QuizGenerationService generationService;

    public GeneratedQuestionSetProvider(QuizGenerationService generationService) {
        this.generationService = Objects.requireNonNull(generationService, "generationService");
    }

    @Override
    public QuestionSet provide(QuestionSetRequest request) {
        Objects.requireNonNull(request, "request");
        if (!(request.executionDefinition() instanceof GeneratedExecutionDefinition generated)) {
            throw new QuestionSetProvisionException(
                    QuestionSetProvisionException.Reason.UNSUPPORTED_SOURCE,
                    "Generated provider requires a generated execution definition"
            );
        }
        QuizSessionConfiguration configuration = generated.configuration();
        return generationService.generateQuestionSet(new QuizGenerationRequest(
                request.sessionId(), request.userId(), request.mode(),
                configuration.questionCount(), configuration.optionCount(),
                configuration.allowedQuestionTypes(), configuration.continentIds(),
                configuration.entityIds(), configuration.documentTypes(), request.randomSeed(),
                generated.geographicScope(), generated.scopePolicy()
        ));
    }
}
