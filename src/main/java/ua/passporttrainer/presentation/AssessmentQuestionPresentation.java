package ua.passporttrainer.presentation;

import java.util.Objects;

/** Builder row for one exact immutable QuestionVersion reference. */
public record AssessmentQuestionPresentation(
        String versionId,
        String questionId,
        int versionNumber,
        String prompt,
        String questionType,
        String displayText
) {
    public AssessmentQuestionPresentation {
        versionId = requireText(versionId, "versionId");
        questionId = requireText(questionId, "questionId");
        if (versionNumber <= 0) {
            throw new IllegalArgumentException("versionNumber must be positive");
        }
        prompt = requireText(prompt, "prompt");
        questionType = requireText(questionType, "questionType");
        displayText = requireText(displayText, "displayText");
    }

    @Override
    public String toString() {
        return displayText;
    }

    private static String requireText(String value, String name) {
        Objects.requireNonNull(value, name);
        if (value.isBlank()) {
            throw new IllegalArgumentException(name + " must not be blank");
        }
        return value;
    }
}
