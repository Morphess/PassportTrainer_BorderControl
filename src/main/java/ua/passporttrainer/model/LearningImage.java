package ua.passporttrainer.model;

import java.util.Objects;

/** One registered image identity, including copies and unreviewed/disabled records. No quiz eligibility inference. */
public record LearningImage(String entityId, String entityDisplayName, String documentId, String imageId,
                            String imageRelativePath, DocumentType documentType, String title, String variant,
                            ReviewStatus entityReviewStatus, ReviewStatus documentReviewStatus,
                            ReviewStatus imageReviewStatus, boolean quizEnabled,
                            String canonicalDocumentId, String canonicalImageId) {
    public LearningImage {
        requireText(entityId);
        requireText(entityDisplayName);
        requireText(documentId);
        requireText(imageId);
        requireText(imageRelativePath);
        requireText(title);
        requireText(canonicalDocumentId);
        requireText(canonicalImageId);
        Objects.requireNonNull(documentType, "documentType");
        Objects.requireNonNull(entityReviewStatus, "entityReviewStatus");
        Objects.requireNonNull(documentReviewStatus, "documentReviewStatus");
        Objects.requireNonNull(imageReviewStatus, "imageReviewStatus");
        variant = variant == null ? "" : variant;
    }

    private static void requireText(String value) {
        if (Objects.requireNonNull(value, "image metadata").isBlank())
            throw new IllegalArgumentException("Image identity and metadata cannot be blank");
    }
}
