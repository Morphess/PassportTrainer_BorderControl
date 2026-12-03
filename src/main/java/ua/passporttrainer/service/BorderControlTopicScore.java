package ua.passporttrainer.service;

import java.util.Objects;

import ua.passporttrainer.model.BorderControlTopic;

/** Correct and total answers for one border-control topic within a completed run. */
public record BorderControlTopicScore(BorderControlTopic topic, int correct, int total) {

    public BorderControlTopicScore {
        Objects.requireNonNull(topic, "topic");
        if (total <= 0 || correct < 0 || correct > total) {
            throw new IllegalArgumentException("Invalid topic score");
        }
    }

    public double ratio() {
        return (double) correct / total;
    }
}
