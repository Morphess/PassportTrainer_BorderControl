package ua.passporttrainer.service;

import java.util.Objects;

/** Immediate, authoritative feedback for one accepted border-control answer. */
public record BorderControlAnswerResult(
        String selectedOptionId,
        String correctOptionId,
        boolean correct,
        String explanation,
        String legalBasis,
        boolean lastQuestion
) {

    public BorderControlAnswerResult {
        Objects.requireNonNull(selectedOptionId, "selectedOptionId");
        Objects.requireNonNull(correctOptionId, "correctOptionId");
        Objects.requireNonNull(explanation, "explanation");
        Objects.requireNonNull(legalBasis, "legalBasis");
    }
}
