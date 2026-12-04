package ua.passporttrainer.model;

import java.util.Objects;

/** One answer option of a border-control question, identified independently of display order. */
public record BorderControlOption(String id, String text) {

    public BorderControlOption {
        id = requireText(id, "id");
        text = requireText(text, "text");
    }

    private static String requireText(String value, String name) {
        Objects.requireNonNull(value, name);
        if (value.isBlank()) {
            throw new IllegalArgumentException(name + " must not be blank");
        }
        return value;
    }
}
