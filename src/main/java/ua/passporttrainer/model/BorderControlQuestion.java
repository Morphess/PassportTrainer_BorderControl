package ua.passporttrainer.model;

import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

/**
 * Authored multiple-choice border-control question about one catalogue passport image.
 *
 * <p>The image is referenced by its exact source-relative catalogue path and SHA-256 so that a
 * changed or replaced source image is detected instead of silently changing the question meaning.
 */
public record BorderControlQuestion(
        String id,
        String continentId,
        BorderControlTopic topic,
        String imageRelativePath,
        String imageSha256,
        String prompt,
        List<BorderControlOption> options,
        String correctOptionId,
        String explanation,
        String legalBasis
) {

    public BorderControlQuestion {
        id = requireText(id, "id");
        continentId = requireText(continentId, "continentId");
        if (!continentId.startsWith("continent:")) {
            throw new IllegalArgumentException("continentId must be a canonical continent ID");
        }
        topic = Objects.requireNonNull(topic, "topic");
        imageRelativePath = requireText(imageRelativePath, "imageRelativePath");
        imageSha256 = requireSha256(imageSha256);
        prompt = requireText(prompt, "prompt");
        options = List.copyOf(Objects.requireNonNull(options, "options"));
        correctOptionId = requireText(correctOptionId, "correctOptionId");
        explanation = requireText(explanation, "explanation");
        legalBasis = requireText(legalBasis, "legalBasis");
        if (options.size() < 2) {
            throw new IllegalArgumentException("options must contain at least two values");
        }
        Set<String> optionIds = new HashSet<>();
        Set<String> optionTexts = new HashSet<>();
        for (BorderControlOption option : options) {
            Objects.requireNonNull(option, "option");
            if (!optionIds.add(option.id())) {
                throw new IllegalArgumentException("option IDs must be unique: " + option.id());
            }
            if (!optionTexts.add(option.text())) {
                throw new IllegalArgumentException("option texts must be unique in question " + id);
            }
        }
        if (!optionIds.contains(correctOptionId)) {
            throw new IllegalArgumentException("correctOptionId must identify one option");
        }
    }

    public boolean hasOption(String optionId) {
        Objects.requireNonNull(optionId, "optionId");
        return options.stream().anyMatch(option -> option.id().equals(optionId));
    }

    /** Returns the same question with options in the supplied order. */
    public BorderControlQuestion withOptions(List<BorderControlOption> reorderedOptions) {
        List<BorderControlOption> copy = List.copyOf(
                Objects.requireNonNull(reorderedOptions, "reorderedOptions")
        );
        if (copy.size() != options.size() || !Set.copyOf(copy).equals(Set.copyOf(options))) {
            throw new IllegalArgumentException("reordered options must contain exactly the same options");
        }
        return new BorderControlQuestion(
                id, continentId, topic, imageRelativePath, imageSha256, prompt,
                copy, correctOptionId, explanation, legalBasis
        );
    }

    private static String requireSha256(String value) {
        requireText(value, "imageSha256");
        if (!value.matches("[0-9a-f]{64}")) {
            throw new IllegalArgumentException(
                    "imageSha256 must contain 64 lowercase hexadecimal characters"
            );
        }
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
