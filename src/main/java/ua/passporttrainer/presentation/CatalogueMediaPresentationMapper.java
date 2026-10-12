package ua.passporttrainer.presentation;

import java.text.MessageFormat;
import java.util.Objects;
import java.util.ResourceBundle;

import ua.passporttrainer.model.DocumentType;
import ua.passporttrainer.model.ReviewStatus;
import ua.passporttrainer.service.AdminCatalogueMediaService.Document;
import ua.passporttrainer.service.AdminCatalogueMediaService.ImageCandidate;

/** Picker labels are independent of source filenames, enum names and pending normative terminology. */
public final class CatalogueMediaPresentationMapper {
    private final ResourceBundle resources;

    public CatalogueMediaPresentationMapper(ResourceBundle resources) {
        this.resources = Objects.requireNonNull(resources, "resources");
    }

    public String documentLabel(Document document) {
        return documentLabel(document.documentNumber(), document.documentType());
    }

    public String candidateLabel(ImageCandidate image) {
        return image.issuerName() + "\n" + documentLabel(image.documentNumber(), image.documentType())
                + "\n" + MessageFormat.format(resources.getString("catalogueMedia.imageLabel"), image.imageNumber());
    }

    public String reviewLabel(ReviewStatus status) {
        String review = resources.getString("reviewStatus." + Objects.requireNonNull(status, "status").name());
        return status == ReviewStatus.VERIFIED ? review
                : review + "\n" + resources.getString("catalogueMedia.unreviewedNotice");
    }

    private String documentLabel(int number, DocumentType type) {
        String labelKey = switch (Objects.requireNonNull(type, "type")) {
            case DIPLOMATIC_PASSPORT -> "documentType.DIPLOMATIC_PASSPORT";
            case SERVICE_PASSPORT -> "documentType.SERVICE_PASSPORT";
            case NATIONAL_ID -> "documentType.NATIONAL_ID";
            default -> "catalogueMedia.documentSample";
        };
        return MessageFormat.format(resources.getString("catalogueMedia.documentLabel"),
                number, resources.getString(labelKey));
    }
}
