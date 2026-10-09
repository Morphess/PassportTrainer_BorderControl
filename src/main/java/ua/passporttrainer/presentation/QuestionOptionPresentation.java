package ua.passporttrainer.presentation;

import java.net.URI;
import java.util.Objects;
import java.util.Optional;

/** One answer option with an internal stable identity and safe visible label. */
public record QuestionOptionPresentation(
        String optionId,
        String label,
        String imageRelativePath,
        Optional<URI> mediaLocation
) {

    public QuestionOptionPresentation {
        optionId = requireText(optionId, "optionId");
        label = requireText(label, "label");
        imageRelativePath = imageRelativePath == null ? "" : imageRelativePath.strip();
        mediaLocation = Objects.requireNonNull(mediaLocation, "mediaLocation");
        if (mediaLocation.isPresent() && !imageRelativePath.isBlank()) {
            throw new IllegalArgumentException("Media origins must not be mixed");
        }
    }

    public static QuestionOptionPresentation text(String optionId, String label) {
        return new QuestionOptionPresentation(optionId, label, "", Optional.empty());
    }

    public static QuestionOptionPresentation image(
            String optionId,
            String neutralLabel,
            String imageRelativePath
    ) {
        return new QuestionOptionPresentation(
                optionId,
                neutralLabel,
                requireText(imageRelativePath, "imageRelativePath"), Optional.empty()
        );
    }

    public static QuestionOptionPresentation authored(String optionId, String label, Optional<URI> mediaLocation) {
        return new QuestionOptionPresentation(optionId, label, "", mediaLocation);
    }

    public boolean imageOption() {
        return !imageRelativePath.isBlank() || mediaLocation.isPresent();
    }

    private static String requireText(String value, String name) {
        Objects.requireNonNull(value, name);
        if (value.isBlank()) {
            throw new IllegalArgumentException(name + " must not be blank");
        }
        return value;
    }
}
