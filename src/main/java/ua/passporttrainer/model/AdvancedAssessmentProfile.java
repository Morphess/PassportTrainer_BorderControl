package ua.passporttrainer.model;

import java.time.Duration;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/** Runtime content profiles over existing immutable publication policies, not new modes or persisted tags. */
public enum AdvancedAssessmentProfile {
    TRAINING_20(QuizMode.TRAINING, 20, Optional.empty()),
    EXAMINATION_30(QuizMode.EXAMINATION, 30, Optional.of(Duration.ofSeconds(1800)));

    private final QuizMode mode;
    private final int questionCount;
    private final Optional<Duration> duration;

    AdvancedAssessmentProfile(QuizMode mode, int questionCount, Optional<Duration> duration) {
        this.mode = mode;
        this.questionCount = questionCount;
        this.duration = duration;
    }

    public QuizMode mode() { return mode; }
    public int questionCount() { return questionCount; }
    public Optional<Duration> duration() { return duration; }

    public boolean accepts(AssessmentVersion version) {
        Objects.requireNonNull(version, "version");
        return version.source() == AssessmentSource.AUTHORED
                && version.questionCount() == questionCount && version.duration().equals(duration);
    }

    /** Approval is the ADMIN publication; these checks certify shape, never pedagogical difficulty or source evidence. */
    public void validate(AssessmentVersion version, List<QuestionVersion> questions) {
        Objects.requireNonNull(questions, "questions");
        if (!accepts(version) || questions.size() != version.questionCount()) {
            throw new IllegalArgumentException("Advanced profile requires its exact immutable publication membership and policies");
        }
        for (int index = 0; index < questions.size(); index++) {
            QuestionVersion question = questions.get(index);
            if (!question.versionId().equals(version.questionVersionIds().get(index))) {
                throw new IllegalArgumentException("Advanced profile requires its exact immutable publication membership and policies");
            }
            // QuestionVersion already guarantees exactly one correct key.
            if (question.options().size() != 4) {
                throw new IllegalArgumentException("Advanced questions require four options and exactly one correct answer");
            }
        }
    }
}
