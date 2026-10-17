package ua.passporttrainer.presentation;

import java.text.MessageFormat;
import java.util.Objects;
import java.util.ResourceBundle;

import ua.passporttrainer.model.ReviewStatus;
import ua.passporttrainer.service.AdminCatalogueMediaService.Document;
import ua.passporttrainer.service.AdminCatalogueMediaService.ImageCandidate;

/** Catalogue media use the same source-backed terminology as passive learner views. */
public final class CatalogueMediaPresentationMapper {
    private final ResourceBundle resources;
    private final DocumentTerminologyPresentation terminology;

    public CatalogueMediaPresentationMapper(ResourceBundle resources, DocumentTerminologyPresentation terminology) {
        this.resources = Objects.requireNonNull(resources, "resources");
        this.terminology = Objects.requireNonNull(terminology, "terminology");
    }

    public String documentLabel(Document document) {
        return documentLabel(document.documentNumber(), document.documentId());
    }

    public String candidateLabel(ImageCandidate image) {
        return image.issuerName() + "\n" + documentLabel(image.documentNumber(), image.documentId())
                + "\n" + MessageFormat.format(resources.getString("catalogueMedia.imageLabel"), image.imageNumber());
    }

    public String sourceReference(ImageCandidate image) {
        return terminology.document(image.documentId()).sourceReference();
    }

    public String candidateDetails(ImageCandidate image) {
        return terminology.document(image.documentId()).detail();
    }

    public String reviewLabel(ReviewStatus status) {
        String review = resources.getString("reviewStatus." + Objects.requireNonNull(status, "status").name());
        return status == ReviewStatus.VERIFIED ? review
                : review + "\n" + resources.getString("catalogueMedia.unreviewedNotice");
    }

    private String documentLabel(int number, String documentId) {
        var label = terminology.document(documentId);
        return MessageFormat.format(resources.getString("catalogueMedia.documentLabel"), number, label.name());
    }
}
