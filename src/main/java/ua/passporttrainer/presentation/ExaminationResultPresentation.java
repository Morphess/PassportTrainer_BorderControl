package ua.passporttrainer.presentation;

import java.time.Duration;
import java.util.Objects;
import java.util.Optional;

import ua.passporttrainer.model.QuizMode;
import ua.passporttrainer.model.QuizSession;
import ua.passporttrainer.model.AssessmentPassResult;
import ua.passporttrainer.model.PublishedAssessmentDetails;
import ua.passporttrainer.model.QuestionSetExecutionDescriptor;
import ua.passporttrainer.model.QuizCompletionReason;
import ua.passporttrainer.model.QuizSessionCompletion;

/** Derived, non-persisted result for one completed Examination session. */
public record ExaminationResultPresentation(
        int correctCount,
        int incorrectCount,
        int totalCount,
        int percentage,
        long durationSeconds,
        Optional<PublishedAssessmentDetails> publishedAssessmentDetails,
        Optional<AssessmentPassResult> passResult,
        boolean timedOut
) {

    public ExaminationResultPresentation {
        publishedAssessmentDetails = Objects.requireNonNull(
                publishedAssessmentDetails, "publishedAssessmentDetails");
        passResult = Objects.requireNonNull(passResult, "passResult");
        if (totalCount <= 0) {
            throw new IllegalArgumentException("totalCount must be positive");
        }
        if (correctCount < 0 || correctCount > totalCount) {
            throw new IllegalArgumentException("correctCount is outside the result");
        }
        if (incorrectCount != totalCount - correctCount) {
            throw new IllegalArgumentException("incorrectCount does not match the total");
        }
        int expectedPercentage = (int) Math.round(correctCount * 100.0 / totalCount);
        if (percentage != expectedPercentage) {
            throw new IllegalArgumentException("percentage does not match the counts");
        }
        if (durationSeconds < 0) {
            throw new IllegalArgumentException("durationSeconds must not be negative");
        }
    }

    public static ExaminationResultPresentation fromCompletion(
            QuizSessionCompletion completion, QuestionSetExecutionDescriptor executionDescriptor
    ) {
        Objects.requireNonNull(completion, "completion");
        Objects.requireNonNull(executionDescriptor, "executionDescriptor");
        QuizSession session = completion.session();
        if (session.mode() != QuizMode.EXAMINATION) {
            throw new IllegalArgumentException("Session is not an examination");
        }
        int correctCount = 0;
        for (var answer : session.answers()) {
            if (answer.correct()) {
                correctCount++;
            }
        }
        int totalCount = session.questions().size();
        long durationSeconds = Math.max(
                0L,
                Duration.between(session.startedAt(), session.completedAt()).toSeconds()
        );
        return new ExaminationResultPresentation(
                correctCount,
                totalCount - correctCount,
                totalCount,
                (int) Math.round(correctCount * 100.0 / totalCount),
                durationSeconds,
                executionDescriptor.publishedAssessmentDetails(),
                AssessmentPassResult.evaluate(correctCount, totalCount,
                        executionDescriptor.policies().passThresholdPercent()),
                completion.reason() == QuizCompletionReason.TIMED_OUT
        );
    }

    public double exactPercentage() {
        return correctCount * 100.0 / totalCount;
    }
}
