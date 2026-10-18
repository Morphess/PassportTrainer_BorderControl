package ua.passporttrainer.presentation;

import java.text.MessageFormat;
import java.text.Normalizer;
import java.util.List;
import java.util.Locale;
import java.util.ResourceBundle;

import ua.passporttrainer.model.ReviewStatus;

/** Read-only catalogue evidence, never an eligibility decision or an official name inferred from a filename. */
public final class LearningCataloguePresentation {
    private final ResourceBundle resources;
    private final DocumentTerminologyPresentation terminology;

    public LearningCataloguePresentation(ResourceBundle resources, DocumentTerminologyPresentation terminology) {
        this.resources = resources;
        this.terminology = terminology;
    }

    public DocumentTerminologyPresentation.DocumentLabel label(LearningDocumentPresentation image) {
        return terminology.document(image.canonicalDocumentId());
    }

    public String status(LearningDocumentPresentation image) {
        String state;
        if (image.entityReviewStatus() == ReviewStatus.NEEDS_REVIEW
                || image.documentReviewStatus() == ReviewStatus.NEEDS_REVIEW
                || image.imageReviewStatus() == ReviewStatus.NEEDS_REVIEW) {
            state = resources.getString("learning.full.needsReview");
        } else if (image.verified()) {
            state = resources.getString(image.quizEnabled()
                    ? "learning.full.verifiedEnabled" : "learning.full.reviewedDisabled");
        } else if (image.entityReviewStatus() == ReviewStatus.EXCLUDED
                || image.documentReviewStatus() == ReviewStatus.EXCLUDED
                || image.imageReviewStatus() == ReviewStatus.EXCLUDED) {
            state = resources.getString("learning.full.excluded");
        } else {
            state = resources.getString("learning.full.pending");
        }
        if (image.copy()) state = resources.getString("learning.full.copy") + " · " + state;
        var name = label(image);
        if (name.historical()) state += " · " + resources.getString("terminology.historical");
        if (name.classificationConflict()) state += " · " + resources.getString("learning.full.classificationConflict");
        return state;
    }

    public String identity(LearningDocumentPresentation image) {
        String identity = MessageFormat.format(resources.getString("learning.full.identity"),
                image.imageId(), image.imageRelativePath());
        if (image.copy()) identity += "\n" + MessageFormat.format(resources.getString("learning.full.canonical"),
                image.canonicalImageId(), image.canonicalDocumentId());
        return identity;
    }

    public String variant(LearningDocumentPresentation image) {
        return image.hasMeaningfulVariant()
                ? MessageFormat.format(resources.getString("learning.full.sourceVariant"), image.variant()) : "";
    }

    public String galleryText(LearningDocumentPresentation image) {
        String path = image.imageRelativePath();
        return label(image).name() + "\n" + status(image) + "\n"
                + MessageFormat.format(resources.getString("learning.full.sourceFile"), path.substring(path.lastIndexOf('/') + 1));
    }

    public List<LearningDocumentPresentation> filterImages(List<LearningDocumentPresentation> images, String query) {
        String key = searchKey(query);
        return images.stream().filter(image -> searchKey(label(image).name() + " " + image.variant() + " "
                + image.imageId() + " " + image.documentId() + " " + image.imageRelativePath() + " " + status(image))
                .contains(key)).toList();
    }

    public static List<LearningEntityPresentation> filterEntities(List<LearningEntityPresentation> entities, String query) {
        String key = searchKey(query);
        return entities.stream().filter(entity -> searchKey(entity.displayName() + " " + entity.entityId()).contains(key)).toList();
    }

    private static String searchKey(String value) {
        return Normalizer.normalize(value == null ? "" : value, Normalizer.Form.NFC).strip().toLowerCase(Locale.ROOT);
    }
}
