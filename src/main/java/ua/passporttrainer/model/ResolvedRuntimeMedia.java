package ua.passporttrainer.model;

import java.net.URI;
import java.util.Objects;
import java.util.OptionalInt;

/** Preflight-resolved local media; no JavaFX types or presentation-time hashing. */
public record ResolvedRuntimeMedia(
        MediaReferenceType origin, String mediaId, String mimeType,
        OptionalInt widthPixels, OptionalInt heightPixels, URI location
) {
    public ResolvedRuntimeMedia {
        origin = Objects.requireNonNull(origin, "origin");
        mediaId = requireText(mediaId, "mediaId");
        mimeType = requireText(mimeType, "mimeType");
        widthPixels = Objects.requireNonNull(widthPixels, "widthPixels");
        heightPixels = Objects.requireNonNull(heightPixels, "heightPixels");
        if (widthPixels.isPresent() != heightPixels.isPresent()
                || (widthPixels.isPresent() && (widthPixels.getAsInt() <= 0 || heightPixels.getAsInt() <= 0))) {
            throw new IllegalArgumentException("Media dimensions must be paired and positive");
        }
        location = Objects.requireNonNull(location, "location");
        if (!location.isAbsolute() || !"file".equalsIgnoreCase(location.getScheme())) {
            throw new IllegalArgumentException("Runtime media requires a resolved local file URI");
        }
    }

    private static String requireText(String value, String name) {
        Objects.requireNonNull(value, name);
        if (value.isBlank()) {
            throw new IllegalArgumentException(name + " must not be blank");
        }
        return value;
    }
}
