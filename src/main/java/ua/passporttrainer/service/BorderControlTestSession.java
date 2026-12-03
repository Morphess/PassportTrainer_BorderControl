package ua.passporttrainer.service;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

import ua.passporttrainer.model.BorderControlQuestion;
import ua.passporttrainer.model.BorderControlTopic;

/**
 * One in-memory border-control test run: fixed shuffled questions, one answer per question,
 * strictly sequential progression. Not persisted.
 */
public final class BorderControlTestSession {

    /** One accepted answer. */
    public record Answer(BorderControlQuestion question, String selectedOptionId, boolean correct) {

        public Answer {
            Objects.requireNonNull(question, "question");
            Objects.requireNonNull(selectedOptionId, "selectedOptionId");
        }
    }

    private final Optional<String> continentScope;
    private final boolean mistakesReview;
    private final List<BorderControlQuestion> questions;
    private final List<Answer> answers = new ArrayList<>();
    private final Clock clock;
    private final Instant startedAt;
    private Instant completedAt;
    private int currentIndex;
    private int currentStreak;
    private int bestStreak;

    BorderControlTestSession(
            Optional<String> continentScope,
            boolean mistakesReview,
            List<BorderControlQuestion> questions,
            Clock clock
    ) {
        this.continentScope = Objects.requireNonNull(continentScope, "continentScope");
        this.mistakesReview = mistakesReview;
        this.questions = List.copyOf(Objects.requireNonNull(questions, "questions"));
        this.clock = Objects.requireNonNull(clock, "clock");
        if (this.questions.isEmpty()) {
            throw new IllegalArgumentException("A border-control test needs at least one question");
        }
        this.startedAt = clock.instant();
    }

    public Optional<String> continentScope() {
        return continentScope;
    }

    /** True when this run repeats only the questions answered incorrectly in a previous run. */
    public boolean mistakesReview() {
        return mistakesReview;
    }

    public List<BorderControlQuestion> questions() {
        return questions;
    }

    public BorderControlQuestion currentQuestion() {
        return questions.get(currentIndex);
    }

    /** One-based number of the current question. */
    public int currentNumber() {
        return currentIndex + 1;
    }

    public int totalQuestions() {
        return questions.size();
    }

    public boolean currentAnswered() {
        return answers.size() > currentIndex;
    }

    public boolean completed() {
        return answers.size() == questions.size();
    }

    public int answeredCount() {
        return answers.size();
    }

    public int correctCount() {
        return (int) answers.stream().filter(Answer::correct).count();
    }

    public int incorrectCount() {
        return answers.size() - correctCount();
    }

    /** Consecutive correct answers ending with the latest answer. */
    public int currentStreak() {
        return currentStreak;
    }

    public int bestStreak() {
        return bestStreak;
    }

    public List<Answer> answers() {
        return List.copyOf(answers);
    }

    /** Answers given incorrectly, in answering order. */
    public List<Answer> mistakes() {
        return answers.stream().filter(answer -> !answer.correct()).toList();
    }

    /** Per-topic score over answered questions, in topic declaration order. */
    public List<BorderControlTopicScore> topicScores() {
        Map<BorderControlTopic, int[]> totals = new EnumMap<>(BorderControlTopic.class);
        for (Answer answer : answers) {
            int[] counts = totals.computeIfAbsent(answer.question().topic(), ignored -> new int[2]);
            counts[1]++;
            if (answer.correct()) {
                counts[0]++;
            }
        }
        return totals.entrySet().stream()
                .map(entry -> new BorderControlTopicScore(entry.getKey(), entry.getValue()[0], entry.getValue()[1]))
                .toList();
    }

    /** Time from start until the last answer, or until now while the run is in progress. */
    public Duration elapsed() {
        return Duration.between(startedAt, completedAt == null ? clock.instant() : completedAt);
    }

    BorderControlAnswerResult submit(String optionId) {
        Objects.requireNonNull(optionId, "optionId");
        if (currentAnswered()) {
            throw new IllegalStateException("The current question has already been answered");
        }
        BorderControlQuestion question = currentQuestion();
        if (!question.hasOption(optionId)) {
            throw new IllegalArgumentException("Unknown option for question " + question.id());
        }
        boolean correct = question.correctOptionId().equals(optionId);
        answers.add(new Answer(question, optionId, correct));
        currentStreak = correct ? currentStreak + 1 : 0;
        bestStreak = Math.max(bestStreak, currentStreak);
        if (completed()) {
            completedAt = clock.instant();
        }
        return new BorderControlAnswerResult(
                optionId,
                question.correctOptionId(),
                correct,
                question.explanation(),
                question.legalBasis(),
                completed()
        );
    }

    BorderControlQuestion advance() {
        if (!currentAnswered()) {
            throw new IllegalStateException("The current question must be answered before advancing");
        }
        if (currentIndex + 1 >= questions.size()) {
            throw new IllegalStateException("The test has no next question");
        }
        currentIndex++;
        return currentQuestion();
    }
}
