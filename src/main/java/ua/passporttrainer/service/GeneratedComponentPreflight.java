package ua.passporttrainer.service;

import java.util.Objects;

import ua.passporttrainer.model.GeneratedComponentDefinition;
import ua.passporttrainer.model.GeneratedExecutionDefinition;
import ua.passporttrainer.model.QuestionSetRequest;
import ua.passporttrainer.model.QuizMode;

/** Publication checks the real current pool without creating a session or persisting generated content. */
@FunctionalInterface
public interface GeneratedComponentPreflight {
    void validate(GeneratedComponentDefinition component,
            ua.passporttrainer.model.GeographicScope scope,
            ua.passporttrainer.model.GeographicScopePolicy scopePolicy);

    static GeneratedComponentPreflight using(GeneratedQuestionSetProvider provider) {
        Objects.requireNonNull(provider, "provider");
        return (component, scope, scopePolicy) -> {
            try {
                provider.provide(new QuestionSetRequest(1L, 0L, QuizMode.EXAMINATION, 0L,
                        new GeneratedExecutionDefinition(component.configuration(QuizMode.EXAMINATION),
                                scope, scopePolicy)));
            } catch (QuizGenerationException failure) {
                throw new AssessmentPublicationException(
                        AssessmentPublicationException.Reason.GENERATED_COMPONENT_FAILED,
                        "The current generated pool cannot satisfy this component", failure);
            }
        };
    }

    /** Data-only contexts support authored work, but cannot certify a generated catalogue component. */
    static GeneratedComponentPreflight unavailable() {
        return (component, scope, scopePolicy) -> {
            throw new AssessmentPublicationException(
                    AssessmentPublicationException.Reason.GENERATED_COMPONENT_UNAVAILABLE,
                    "Generated publication requires a configured read-only catalogue boundary");
        };
    }
}
