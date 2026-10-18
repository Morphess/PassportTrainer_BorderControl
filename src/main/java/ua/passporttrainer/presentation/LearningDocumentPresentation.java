package ua.passporttrainer.presentation;

import java.util.Objects;
import ua.passporttrainer.model.ReviewStatus;

/** Image-level passive Learning metadata. Source-derived titles/classifiers are not official names. */
public record LearningDocumentPresentation(
        String entityId,
        String entityDisplayName,
        String documentId,
        String imageId,
        String imageRelativePath,
        String documentTypeLabelKey,
        String title,
        String variant,
        String canonicalDocumentId,
        String canonicalImageId,
        ReviewStatus entityReviewStatus,
        ReviewStatus documentReviewStatus,
        ReviewStatus imageReviewStatus,
        boolean quizEnabled,
        String geographyStatusKey
) {

    public LearningDocumentPresentation {
        entityId = requireText(entityId, "entityId");
        entityDisplayName = requireText(entityDisplayName, "entityDisplayName");
        documentId = requireText(documentId, "documentId");
        imageId = requireText(imageId, "imageId");
        imageRelativePath = requireText(imageRelativePath, "imageRelativePath");
        documentTypeLabelKey = requireText(documentTypeLabelKey, "documentTypeLabelKey");
        title = requireText(title, "title");
        variant = variant == null ? "" : variant.strip();
        canonicalDocumentId = requireText(canonicalDocumentId, "canonicalDocumentId");
        canonicalImageId = requireText(canonicalImageId, "canonicalImageId");
        Objects.requireNonNull(entityReviewStatus, "entityReviewStatus");
        Objects.requireNonNull(documentReviewStatus, "documentReviewStatus");
        Objects.requireNonNull(imageReviewStatus, "imageReviewStatus");
        geographyStatusKey = requireText(geographyStatusKey, "geographyStatusKey");
    }

    public boolean hasMeaningfulVariant() {
        return !variant.isBlank();
    }

    public boolean copy() {
        return !documentId.equals(canonicalDocumentId) || !imageId.equals(canonicalImageId);
    }

    public boolean verified() {
        return entityReviewStatus == ReviewStatus.VERIFIED && documentReviewStatus == ReviewStatus.VERIFIED
                && imageReviewStatus == ReviewStatus.VERIFIED;
    }

    private static String requireText(String value, String name) {
        Objects.requireNonNull(value, name);
        if (value.isBlank()) {
            throw new IllegalArgumentException(name + " must not be blank");
        }
        return value;
    }
}
