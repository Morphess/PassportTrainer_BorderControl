package ua.passporttrainer.presentation;

import java.util.Locale;
import java.util.ResourceBundle;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import ua.passporttrainer.model.DocumentType;
import ua.passporttrainer.model.ReviewStatus;
import ua.passporttrainer.service.AdminCatalogueMediaService.Document;
import ua.passporttrainer.service.AdminCatalogueMediaService.ImageCandidate;
import ua.passporttrainer.terminology.TerminologyRegistry;

import static org.junit.jupiter.api.Assertions.*;

class CatalogueMediaPresentationMapperTest {
    private final CatalogueMediaPresentationMapper mapper = new CatalogueMediaPresentationMapper(
            ResourceBundle.getBundle("i18n.messages"), new DocumentTerminologyPresentation(
                    TerminologyRegistry.defaultRegistry(), ResourceBundle.getBundle("i18n.messages")));

    @ParameterizedTest @EnumSource(DocumentType.class)
    void labelsIdentifyIssuerAndVariantWithoutLeakingLegacyCodesOrSourceIdentities(DocumentType type) {
        var candidate = new ImageCandidate("document:/home/private/source.jpg", "image:C:\\private\\source.jpg",
                "Україна", type, 3, 2, ReviewStatus.VERIFIED);
        String label = mapper.candidateLabel(candidate);
        assertTrue(label.contains(candidate.issuerName()));
        assertTrue(label.contains("3") && label.contains("2"));
        assertFalse(label.contains(candidate.documentId()));
        assertFalse(label.contains(candidate.imageId()));
        assertFalse(label.contains("/home/") || label.contains("C:\\"));
        assertFalse(label.contains(type.name()));
        assertFalse(label.toLowerCase(Locale.ROOT).contains("звичайний паспорт"));
        String documentLabel = mapper.documentLabel(new Document(candidate.documentId(), type, 3, candidate.reviewStatus()));
        assertFalse(documentLabel.contains(type.name()));
        assertFalse(documentLabel.toLowerCase(Locale.ROOT).contains("звичайний паспорт"));
    }
}
