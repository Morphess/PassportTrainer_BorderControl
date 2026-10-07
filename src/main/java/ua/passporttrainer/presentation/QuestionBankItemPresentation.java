package ua.passporttrainer.presentation;

import java.util.Objects;

import ua.passporttrainer.model.QuestionLifecycleState;

/** Localized Question Bank row with its internal aggregate identity kept out of visible columns. */
public record QuestionBankItemPresentation(
        String questionId,
        QuestionLifecycleState lifecycleState,
        String lifecycle,
        String prompt,
        String questionType,
        String version,
        String updatedAt
) {
    public QuestionBankItemPresentation {
        questionId = Objects.requireNonNull(questionId, "questionId");
        lifecycleState = Objects.requireNonNull(lifecycleState, "lifecycleState");
        lifecycle = Objects.requireNonNull(lifecycle, "lifecycle");
        prompt = Objects.requireNonNull(prompt, "prompt");
        questionType = Objects.requireNonNull(questionType, "questionType");
        version = Objects.requireNonNull(version, "version");
        updatedAt = Objects.requireNonNull(updatedAt, "updatedAt");
    }
}
