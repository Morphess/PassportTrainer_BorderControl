package ua.passporttrainer.service;

/** An attempted action was rejected after authoritative timeout completion. */
public final class QuizSessionTimedOutException extends IllegalStateException {
    public QuizSessionTimedOutException() {
        super("Examination deadline has expired");
    }
}
