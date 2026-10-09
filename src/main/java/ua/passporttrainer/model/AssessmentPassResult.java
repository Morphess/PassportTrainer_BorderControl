package ua.passporttrainer.model;

import java.util.Objects;
import java.util.Optional;
import java.util.OptionalInt;

/** Derived after completion: exact (unrounded) correct/total percentage >= configured threshold. */
public record AssessmentPassResult(int thresholdPercent, boolean passed) {
    public AssessmentPassResult {
        if (thresholdPercent < 0 || thresholdPercent > 100) {
            throw new IllegalArgumentException("Threshold must be between 0 and 100");
        }
    }

    public static Optional<AssessmentPassResult> evaluate(
            int correctCount, int totalCount, OptionalInt threshold
    ) {
        Objects.requireNonNull(threshold, "threshold");
        if (totalCount <= 0 || correctCount < 0 || correctCount > totalCount) {
            throw new IllegalArgumentException("Invalid completed assessment counts");
        }
        if (threshold.isEmpty()) {
            return Optional.empty();
        }
        int percent = threshold.getAsInt();
        // Integer cross multiplication avoids rounding and floating-point boundary errors.
        return Optional.of(new AssessmentPassResult(percent, correctCount * 100L >= percent * (long) totalCount));
    }
}
