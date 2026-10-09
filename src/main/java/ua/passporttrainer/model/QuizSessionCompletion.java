package ua.passporttrainer.model;

import java.time.Instant;
import java.util.Objects;
import java.util.Optional;

/** Transient completion evidence; neither reason nor derived policies require a result schema change. */
public record QuizSessionCompletion(
        QuizSession session, QuizCompletionReason reason, Optional<Instant> deadline
) {
    public QuizSessionCompletion {
        session = Objects.requireNonNull(session, "session");
        reason = Objects.requireNonNull(reason, "reason");
        deadline = Objects.requireNonNull(deadline, "deadline");
        if (!session.completed()) {
            throw new IllegalStateException("Completion requires a completed session");
        }
        if (reason == QuizCompletionReason.ANSWERED
                && session.answers().size() != session.questions().size()) {
            throw new IllegalStateException("Normal completion requires every answer");
        }
        if (deadline.isPresent() && !deadline.orElseThrow().isAfter(session.startedAt())) {
            throw new IllegalArgumentException("Deadline must follow session start");
        }
        if (reason == QuizCompletionReason.TIMED_OUT
                && (session.mode() != QuizMode.EXAMINATION || deadline.isEmpty()
                || !session.completedAt().equals(deadline.orElseThrow()))) {
            throw new IllegalArgumentException("Timeout completion requires the exact Examination deadline");
        }
        if (deadline.isPresent()) {
            for (QuizAnswer answer : session.answers()) {
                if (answer.answeredAt().isBefore(session.startedAt())
                        || answer.answeredAt().isAfter(session.completedAt())
                        || !answer.answeredAt().isBefore(deadline.orElseThrow())) {
                    throw new IllegalArgumentException("Answer lies outside the timed execution interval");
                }
            }
        }
    }

    public static QuizSessionCompletion answered(QuizSession session) {
        return new QuizSessionCompletion(session, QuizCompletionReason.ANSWERED, Optional.empty());
    }
}
