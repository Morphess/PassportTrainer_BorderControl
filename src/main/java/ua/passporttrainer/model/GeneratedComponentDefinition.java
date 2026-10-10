package ua.passporttrainer.model;

import java.util.Objects;
import java.util.Set;

/** GLOBAL_V1 freezes global scope, four historical strategies and four options; questions stay transient. */
public record GeneratedComponentDefinition(int questionCount, String generationPolicyId) {
    public static final String GLOBAL_V1 = "GLOBAL_V1";
    private static final Set<QuizQuestionType> V1_TYPES = Set.of(
            QuizQuestionType.PASSPORT_TO_COUNTRY, QuizQuestionType.COUNTRY_TO_PASSPORT,
            QuizQuestionType.DOCUMENT_TYPE, QuizQuestionType.FIND_ORDINARY_PASSPORT);

    public GeneratedComponentDefinition {
        if (questionCount <= 0) {
            throw new IllegalArgumentException("Generated question count must be positive");
        }
        Objects.requireNonNull(generationPolicyId, "generationPolicyId");
        if (!GLOBAL_V1.equals(generationPolicyId)) {
            throw new IllegalArgumentException("Unsupported generation policy: " + generationPolicyId);
        }
    }

    public static GeneratedComponentDefinition global(int questionCount) {
        return new GeneratedComponentDefinition(questionCount, GLOBAL_V1);
    }

    public QuizSessionConfiguration configuration(QuizMode mode) {
        return new QuizSessionConfiguration(mode, questionCount, 4, V1_TYPES,
                Set.of(), Set.of(), Set.of());
    }
}
