package ua.passporttrainer.service;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

import ua.passporttrainer.model.BorderControlQuestion;

/**
 * One in-memory border-control test run: fixed shuffled questions, one answer per question,
 * strictly sequential progression. Not persisted.
 */
public final class BorderControlTestSession {

    private final Optional<String> continentScope;
    private final List<BorderControlQuestion> questions;
    private final List<Boolean> answers = new ArrayList<>();
    private int currentIndex;

    BorderControlTestSession(Optional<String> continentScope, List<BorderControlQuestion> questions) {
        this.continentScope = Objects.requireNonNull(continentScope, "continentScope");
        this.questions = List.copyOf(Objects.requireNonNull(questions, "questions"));
        if (this.questions.isEmpty()) {
            throw new IllegalArgumentException("A border-control test needs at least one question");
        }
    }

    public Optional<String> continentScope() {
        return continentScope;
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
        return (int) answers.stream().filter(Boolean::booleanValue).count();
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
        answers.add(correct);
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
