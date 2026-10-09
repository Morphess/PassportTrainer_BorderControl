package ua.passporttrainer.model;

import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

/** Ordered questions supplied by one source with authoritative immutable execution metadata. */
public record QuestionSet(
        List<QuizQuestion> questions,
        QuestionSetExecutionDescriptor executionDescriptor
) {

    public QuestionSet {
        questions = List.copyOf(Objects.requireNonNull(questions, "questions"));
        executionDescriptor = Objects.requireNonNull(executionDescriptor, "executionDescriptor");
        if (questions.isEmpty()) {
            throw new IllegalArgumentException("questions must not be empty");
        }
        Set<Long> questionIds = new HashSet<>();
        for (QuizQuestion question : questions) {
            Objects.requireNonNull(question, "question");
            if (!questionIds.add(question.id())) {
                throw new IllegalArgumentException("Question IDs must be unique");
            }
        }
        if (!questionIds.containsAll(executionDescriptor.questionVersionMapping().keySet())) {
            throw new IllegalArgumentException("Question origins must reference runtime questions");
        }
        if (executionDescriptor.source() == AssessmentSource.AUTHORED
                && !questionIds.equals(executionDescriptor.questionVersionMapping().keySet())) {
            throw new IllegalArgumentException("Authored origins must cover every runtime question");
        }
    }

    public static QuestionSet generated(List<QuizQuestion> questions) {
        return new QuestionSet(questions, QuestionSetExecutionDescriptor.generated());
    }
}
