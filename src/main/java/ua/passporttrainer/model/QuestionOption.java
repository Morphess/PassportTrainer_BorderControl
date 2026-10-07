package ua.passporttrainer.model;

import java.util.Objects;
import java.util.Optional;

/** Immutable option belonging to one authored question version. */
public record QuestionOption(
        String optionId,
        int displayOrder,
        String text,
        boolean correct,
        Optional<String> mediaId
) {
    public QuestionOption {
        optionId = requireText(optionId, "optionId");
        if (displayOrder < 0) {
            throw new IllegalArgumentException("displayOrder must not be negative");
        }
        text = requireText(text, "text");
        mediaId = requireOptionalText(mediaId, "mediaId");
    }

    private static Optional<String> requireOptionalText(
            Optional<String> value,
            String name
    ) {
        Objects.requireNonNull(value, name);
        value.ifPresent(text -> requireText(text, name));
        return value;
    }

    private static String requireText(String value, String name) {
        Objects.requireNonNull(value, name);
        if (value.isBlank()) {
            throw new IllegalArgumentException(name + " must not be blank");
        }
        return value;
    }
}
