package ua.passporttrainer.service;

import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

import ua.passporttrainer.model.AuthoredQuestionType;
import ua.passporttrainer.model.Question;
import ua.passporttrainer.model.QuestionLifecycleState;
import ua.passporttrainer.model.QuestionOption;
import ua.passporttrainer.model.QuestionVersion;

/** Pure validation for Question Bank content, version history, and lifecycle changes. */
public final class QuestionValidationService {

    private static final Set<AuthoredQuestionType> SUPPORTED_TYPES = Set.of(
            AuthoredQuestionType.PASSPORT_LINKED,
            AuthoredQuestionType.THEORETICAL,
            AuthoredQuestionType.IMAGE_BASED
    );

    public void validateVersionInput(QuestionVersionInput input) {
        Objects.requireNonNull(input, "input");
        Objects.requireNonNull(input.applicability(), "applicability");
        if (!SUPPORTED_TYPES.contains(input.questionType())) {
            throw new IllegalArgumentException("Unsupported authored question type");
        }
        requireText(input.prompt(), "prompt");
        input.instructions().ifPresent(value -> requireText(value, "instructions"));
        input.explanation().ifPresent(value -> requireText(value, "explanation"));
        input.difficulty().ifPresent(value -> requireText(value, "difficulty"));
        input.mediaId().ifPresent(value -> requireText(value, "mediaId"));
        validateOptions(input.options());
    }

    public void validateInitialVersion(Question question, QuestionVersion version) {
        Objects.requireNonNull(question, "question");
        Objects.requireNonNull(version, "version");
        if (question.lifecycleState() != QuestionLifecycleState.DRAFT) {
            throw new IllegalArgumentException("A new authored question must start as DRAFT");
        }
        if (!question.questionId().equals(version.questionId()) || version.versionNumber() != 1) {
            throw new IllegalArgumentException(
                    "Initial version must belong to the question and have version number 1"
            );
        }
    }

    public int nextVersionNumber(Question question, List<QuestionVersion> versions) {
        Objects.requireNonNull(question, "question");
        Objects.requireNonNull(versions, "versions");
        if (question.lifecycleState() == QuestionLifecycleState.ARCHIVED) {
            throw new IllegalStateException(
                    "Archived questions cannot receive new versions: " + question.questionId()
            );
        }
        if (versions.isEmpty()) {
            throw new IllegalStateException(
                    "Authored question has no initial version: " + question.questionId()
            );
        }
        int expectedVersion = 1;
        for (QuestionVersion version : versions) {
            Objects.requireNonNull(version, "version");
            if (!question.questionId().equals(version.questionId())
                    || version.versionNumber() != expectedVersion) {
                throw new IllegalStateException(
                        "Authored question version history is inconsistent: "
                                + question.questionId()
                );
            }
            expectedVersion++;
        }
        return expectedVersion;
    }

    public void requireTransition(
            QuestionLifecycleState current,
            QuestionLifecycleState target
    ) {
        Objects.requireNonNull(current, "current");
        Objects.requireNonNull(target, "target");
        boolean valid = switch (current) {
            case DRAFT -> target == QuestionLifecycleState.ACTIVE
                    || target == QuestionLifecycleState.ARCHIVED;
            case ACTIVE -> target == QuestionLifecycleState.ARCHIVED;
            case ARCHIVED -> false;
        };
        if (!valid) {
            throw new IllegalStateException(
                    "Invalid authored question lifecycle transition: " + current + " -> " + target
            );
        }
    }

    private static void validateOptions(List<QuestionOption> options) {
        if (options.size() < 2) {
            throw new IllegalArgumentException("options must contain at least two values");
        }
        Set<String> optionIds = new HashSet<>();
        int correctCount = 0;
        for (int index = 0; index < options.size(); index++) {
            QuestionOption option = Objects.requireNonNull(options.get(index), "option");
            requireText(option.optionId(), "optionId");
            requireText(option.text(), "option text");
            option.mediaId().ifPresent(value -> requireText(value, "option mediaId"));
            if (!optionIds.add(option.optionId())) {
                throw new IllegalArgumentException("option IDs must be unique");
            }
            if (option.displayOrder() != index) {
                throw new IllegalArgumentException(
                        "option displayOrder must be contiguous and match list order"
                );
            }
            if (option.correct()) {
                correctCount++;
            }
        }
        if (correctCount != 1) {
            throw new IllegalArgumentException("options must contain exactly one correct value");
        }
    }

    private static void requireText(String value, String name) {
        Objects.requireNonNull(value, name);
        if (value.isBlank()) {
            throw new IllegalArgumentException(name + " must not be blank");
        }
    }
}
