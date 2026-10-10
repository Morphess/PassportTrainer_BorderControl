package ua.passporttrainer.service;

import java.util.Objects;
import java.util.Optional;
import java.util.Set;

import ua.passporttrainer.model.QuizMode;
import ua.passporttrainer.model.QuizQuestionType;
import ua.passporttrainer.model.QuizSessionConfiguration;

/** Converts accepted Training controls to the immutable coordinator configuration. */
public final class TrainingConfigurationFactory {

    public static final int DEFAULT_QUESTION_COUNT = 5;
    public static final int OPTION_COUNT = 4;

    private final ua.passporttrainer.geography.GeographyRegistry geographyRegistry;

    public TrainingConfigurationFactory() {
        this(ua.passporttrainer.geography.GeographyRegistry.defaultRegistry());
    }

    public TrainingConfigurationFactory(ua.passporttrainer.geography.GeographyRegistry geographyRegistry) {
        this.geographyRegistry = Objects.requireNonNull(geographyRegistry, "geographyRegistry");
    }

    public ua.passporttrainer.model.QuizExecutionConfiguration defaultConfiguration(
            ua.passporttrainer.model.GeographicScope scope) {
        return create(DEFAULT_QUESTION_COUNT, QuizQuestionType.generatedTypes(), Optional.empty(), scope);
    }

    public ua.passporttrainer.model.QuizExecutionConfiguration create(
            int questionCount, Set<QuizQuestionType> questionTypes, Optional<String> entityId,
            ua.passporttrainer.model.GeographicScope scope) {
        Objects.requireNonNull(scope, "scope");
        QuizSessionConfiguration configuration = create(questionCount, questionTypes, entityId);
        var policy = ua.passporttrainer.model.GeographicScopePolicy.forScope(scope);
        if (scope.continentCode().isPresent()) {
            if (!policy.registryRevision().filter(geographyRegistry.revision()::equals).isPresent()) {
                throw new QuestionSetProvisionException(QuestionSetProvisionException.Reason.GEOGRAPHIC_SCOPE_FAILURE,
                        "Unsupported geography registry revision: " + geographyRegistry.revision());
            }
            entityId.ifPresent(id -> {
                if (!geographyRegistry.entityIds(scope.continentCode().orElseThrow()).contains(id)) {
                    throw new QuestionSetProvisionException(QuestionSetProvisionException.Reason.GEOGRAPHIC_SCOPE_FAILURE,
                            "Training entity is outside the selected geographic scope: " + id);
                }
            });
        }
        return ua.passporttrainer.model.QuizExecutionConfiguration.generated(configuration, scope, policy);
    }

    public QuizSessionConfiguration defaultConfiguration() {
        return create(
                DEFAULT_QUESTION_COUNT,
                QuizQuestionType.generatedTypes(),
                Optional.empty()
        );
    }

    public QuizSessionConfiguration create(
            int questionCount,
            Set<QuizQuestionType> questionTypes,
            Optional<String> entityId
    ) {
        Objects.requireNonNull(questionTypes, "questionTypes");
        Objects.requireNonNull(entityId, "entityId");
        if (questionCount <= 0) {
            throw new IllegalArgumentException("questionCount must be positive");
        }
        if (questionTypes.isEmpty()) {
            throw new IllegalArgumentException("questionTypes must not be empty");
        }
        if (questionTypes.contains(QuizQuestionType.AUTHORED_MULTIPLE_CHOICE)) {
            throw new IllegalArgumentException("Authored questions are not generated Training types");
        }
        entityId.ifPresent(id -> {
            if (id.isBlank()) {
                throw new IllegalArgumentException("entityId must not be blank");
            }
        });
        return new QuizSessionConfiguration(
                QuizMode.TRAINING,
                questionCount,
                OPTION_COUNT,
                questionTypes,
                Set.of(),
                entityId.map(Set::of).orElseGet(Set::of),
                Set.of()
        );
    }
}
