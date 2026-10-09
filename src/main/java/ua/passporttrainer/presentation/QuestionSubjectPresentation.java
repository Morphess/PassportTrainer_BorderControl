package ua.passporttrainer.presentation;

import java.net.URI;
import java.util.Objects;
import java.util.Optional;

/** Answer-safe subject; generated paths and preflight-resolved authored media stay separate. */
public record QuestionSubjectPresentation(
        String text,
        String imageRelativePath,
        Optional<URI> mediaLocation
) {

    public QuestionSubjectPresentation {
        text = normalize(text);
        imageRelativePath = normalize(imageRelativePath);
        mediaLocation = Objects.requireNonNull(mediaLocation, "mediaLocation");
        if (mediaLocation.isPresent() && !imageRelativePath.isBlank()) {
            throw new IllegalArgumentException("Media origins must not be mixed");
        }
        if (mediaLocation.isEmpty() && text.isBlank() == imageRelativePath.isBlank()) {
            throw new IllegalArgumentException("exactly one generated subject representation is required");
        }
    }

    public static QuestionSubjectPresentation text(String text) {
        return new QuestionSubjectPresentation(requireText(text, "text"), "", Optional.empty());
    }

    public static QuestionSubjectPresentation image(String imageRelativePath) {
        return new QuestionSubjectPresentation("", requireText(imageRelativePath, "imageRelativePath"),
                Optional.empty());
    }

    public static QuestionSubjectPresentation authored(String text, Optional<URI> mediaLocation) {
        return new QuestionSubjectPresentation(requireText(text, "text"), "", mediaLocation);
    }

    public boolean imageSubject() {
        return !imageRelativePath.isBlank() || mediaLocation.isPresent();
    }

    private static String normalize(String value) {
        return value == null ? "" : value.strip();
    }

    private static String requireText(String value, String name) {
        Objects.requireNonNull(value, name);
        if (value.isBlank()) {
            throw new IllegalArgumentException(name + " must not be blank");
        }
        return value;
    }
}
