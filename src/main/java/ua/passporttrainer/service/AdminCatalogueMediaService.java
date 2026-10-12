package ua.passporttrainer.service;

import java.net.URI;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.Set;

import ua.passporttrainer.geography.GeographyRegistry;
import ua.passporttrainer.image.ImageLocationException;
import ua.passporttrainer.image.PassportImageLocator;
import ua.passporttrainer.model.DocumentType;
import ua.passporttrainer.model.GeographicScope;
import ua.passporttrainer.model.MediaMetadata;
import ua.passporttrainer.model.PassportDocument;
import ua.passporttrainer.model.PassportImage;
import ua.passporttrainer.model.ReviewStatus;
import ua.passporttrainer.service.CatalogueMediaSelectionException.Reason;

/** Read-only catalogue browsing and authorized copying into the normal immutable managed-media pipeline. */
public final class AdminCatalogueMediaService {
    public record Issuer(String entityId, String displayName) { }
    public record Document(String documentId, DocumentType documentType,
                           int documentNumber, ReviewStatus reviewStatus) { }
    public record ImageCandidate(String documentId, String imageId, String issuerName,
                                 DocumentType documentType, int documentNumber, int imageNumber,
                                 ReviewStatus reviewStatus) { }

    private final AdminMediaService mediaService;
    private final CountryService countryService;
    private final PassportService passportService;
    private final GeographyRegistry geographyRegistry;
    private final PassportImageLocator imageLocator;

    public AdminCatalogueMediaService(AdminMediaService mediaService, CountryService countryService,
            PassportService passportService, GeographyRegistry geographyRegistry,
            PassportImageLocator imageLocator) {
        this.mediaService = Objects.requireNonNull(mediaService, "mediaService");
        this.countryService = Objects.requireNonNull(countryService, "countryService");
        this.passportService = Objects.requireNonNull(passportService, "passportService");
        this.geographyRegistry = Objects.requireNonNull(geographyRegistry, "geographyRegistry");
        this.imageLocator = Objects.requireNonNull(imageLocator, "imageLocator");
    }

    public void requireAdminAccess() { mediaService.requireAdminAccess(); }

    public List<Issuer> findIssuers(GeographicScope scope) {
        requireAdminAccess();
        Objects.requireNonNull(scope, "scope");
        boolean world = scope instanceof GeographicScope.World;
        Set<String> scopedIds = world ? Set.of()
                : geographyRegistry.entityIds(scope.continentCode().orElseThrow());
        return countryService.findAll().stream()
                .filter(country -> country.reviewStatus() != ReviewStatus.EXCLUDED && country.documentCount() > 0)
                .filter(country -> world || scopedIds.contains(country.id()))
                .map(country -> new Issuer(country.id(), country.displayName()))
                .sorted(Comparator.comparing(Issuer::displayName).thenComparing(Issuer::entityId))
                .toList();
    }

    public List<Document> findDocuments(String issuerId) {
        requireAdminAccess();
        requireIssuer(issuerId);
        List<PassportDocument> documents = selectableDocuments(issuerId);
        var result = new java.util.ArrayList<Document>(documents.size());
        for (int index = 0; index < documents.size(); index++) {
            PassportDocument document = documents.get(index);
            result.add(new Document(document.id(), document.documentType(), index + 1, document.reviewStatus()));
        }
        return List.copyOf(result);
    }

    public List<ImageCandidate> findImages(String issuerId, String documentId) {
        requireAdminAccess();
        var issuer = requireIssuer(issuerId);
        requireIdentity(documentId);
        List<PassportDocument> documents = selectableDocuments(issuerId);
        int selectedIndex = -1;
        for (int index = 0; index < documents.size(); index++) {
            if (documentId.equals(documents.get(index).id())) {
                selectedIndex = index;
                break;
            }
        }
        if (selectedIndex < 0) throw invalidReference();
        PassportDocument document = documents.get(selectedIndex);
        if (!document.countryId().equals(issuerId)) throw invalidReference();
        int documentNumber = selectedIndex + 1;
        List<PassportImage> images = passportService.findImages(documentId).stream()
                .sorted(Comparator.comparing(PassportImage::id)).toList();
        var result = new java.util.ArrayList<ImageCandidate>(images.size());
        for (int index = 0; index < images.size(); index++) {
            PassportImage image = images.get(index);
            if (!documentId.equals(image.passportDocumentId())) throw invalidReference();
            result.add(new ImageCandidate(documentId, image.id(), issuer.displayName(),
                    document.documentType(), documentNumber, index + 1, document.reviewStatus()));
        }
        return List.copyOf(result);
    }

    /** Resolves only an image belonging to the exact catalogue document; preview creates no managed files. */
    public URI previewImage(String documentId, String imageId) {
        requireAdminAccess();
        return resolveSource(requireImage(documentId, imageId));
    }

    public MediaMetadata importImage(String documentId, String imageId) {
        requireAdminAccess();
        PassportImage image = requireImage(documentId, imageId);
        URI source = resolveSource(image);
        return mediaService.importImage(Path.of(source), image.sha256());
    }

    private ua.passporttrainer.model.Country requireIssuer(String issuerId) {
        requireIdentity(issuerId);
        return countryService.findById(issuerId)
                .filter(country -> country.reviewStatus() != ReviewStatus.EXCLUDED)
                .orElseThrow(AdminCatalogueMediaService::invalidReference);
    }

    private List<PassportDocument> selectableDocuments(String issuerId) {
        return passportService.findByCountryId(issuerId).stream()
                .filter(document -> document.reviewStatus() != ReviewStatus.EXCLUDED && document.imageCount() > 0)
                .sorted(Comparator.comparing(PassportDocument::id)).toList();
    }

    private PassportDocument requireDocument(String documentId) {
        requireIdentity(documentId);
        PassportDocument document = passportService.findById(documentId)
                .filter(value -> value.reviewStatus() != ReviewStatus.EXCLUDED && value.imageCount() > 0)
                .orElseThrow(AdminCatalogueMediaService::invalidReference);
        requireIssuer(document.countryId());
        return document;
    }

    private PassportImage requireImage(String documentId, String imageId) {
        requireDocument(documentId);
        requireIdentity(imageId);
        return passportService.findImages(documentId).stream()
                .filter(image -> imageId.equals(image.id()) && documentId.equals(image.passportDocumentId()))
                .findFirst().orElseThrow(AdminCatalogueMediaService::invalidReference);
    }

    private URI resolveSource(PassportImage image) {
        try {
            URI location = imageLocator.locate(image.relativePath());
            if (location == null || !"file".equalsIgnoreCase(location.getScheme())) {
                throw new ImageLocationException("Catalogue locator did not return a local source");
            }
            return location;
        } catch (ImageLocationException | IllegalArgumentException exception) {
            throw new CatalogueMediaSelectionException(Reason.SOURCE_UNAVAILABLE,
                    "Catalogue image source is unavailable", exception);
        }
    }

    private static void requireIdentity(String identity) {
        if (identity == null || identity.isBlank()) throw invalidReference();
    }

    private static CatalogueMediaSelectionException invalidReference() {
        return new CatalogueMediaSelectionException(Reason.INVALID_REFERENCE,
                "Unknown or incompatible catalogue image reference");
    }
}
