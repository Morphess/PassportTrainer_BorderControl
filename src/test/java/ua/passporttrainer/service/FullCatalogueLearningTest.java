package ua.passporttrainer.service;

import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.ResourceBundle;
import java.util.Set;
import java.util.stream.Collectors;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import ua.passporttrainer.catalogue.CatalogueApplicationContext;
import ua.passporttrainer.database.SQLiteConnectionProvider;
import ua.passporttrainer.geography.GeographyRegistry;
import ua.passporttrainer.image.FileSystemPassportImageLocator;
import ua.passporttrainer.manifest.PassportManifestValidator;
import ua.passporttrainer.model.ContinentCode;
import ua.passporttrainer.model.GeographicScope;
import ua.passporttrainer.model.ReviewStatus;
import ua.passporttrainer.presentation.DocumentTerminologyPresentation;
import ua.passporttrainer.presentation.LearningCataloguePresentation;
import ua.passporttrainer.presentation.LearningDocumentPresentation;
import ua.passporttrainer.repository.sqlite.SQLitePassportRepository;
import ua.passporttrainer.terminology.TerminologyRegistry;

import static org.junit.jupiter.api.Assertions.*;

class FullCatalogueLearningTest {
    private static final Path CATALOGUE = Path.of("data/passport-catalogue/passport-catalogue.sqlite");
    private static final GeographicScope WORLD = GeographicScope.world();
    private static final ResourceBundle RESOURCES = ResourceBundle.getBundle("i18n.messages");
    private final GeographyRegistry geography = GeographyRegistry.defaultRegistry();
    private final LearningCataloguePresentation presentation = new LearningCataloguePresentation(RESOURCES,
            new DocumentTerminologyPresentation(TerminologyRegistry.defaultRegistry(), RESOURCES));
    @TempDir Path temporaryDirectory;

    @Test void worldContainsEveryRegisteredIdentityIncludingAllExactCopiesWithoutQuizLeakage() throws Exception {
        var repository = new SQLitePassportRepository(SQLiteConnectionProvider.readOnly(CATALOGUE));
        var learning = new LearningService(repository);
        var images = learning.findImages(WORLD);
        var identities = images.stream().map(LearningDocumentPresentation::imageId).collect(Collectors.toSet());
        assertEquals(521, images.size());
        assertEquals(521, identities.size());
        assertEquals(repository.findLearningImages().stream().map(image -> image.imageId()).collect(Collectors.toSet()), identities);
        assertEquals(90, images.stream().filter(LearningDocumentPresentation::copy).count());
        assertEquals(431, images.stream().filter(image -> !image.copy()).count());
        assertTrue(images.stream().anyMatch(image -> image.documentReviewStatus() == ReviewStatus.AUTO_CLASSIFIED));
        assertTrue(images.stream().anyMatch(image -> image.documentReviewStatus() == ReviewStatus.NEEDS_REVIEW));
        var canonicalIds = images.stream().filter(image -> !image.copy())
                .map(LearningDocumentPresentation::imageId).collect(Collectors.toSet());
        for (var image : images) assertTrue(canonicalIds.contains(image.canonicalImageId()));
        var before = repository.findQuizEligibleCandidates();
        assertEquals(23, before.size());
        assertTrue(before.stream().allMatch(candidate -> candidate.usable()));
        var eligible = before.stream().map(candidate -> candidate.imageId()).collect(Collectors.toSet());
        assertEquals(23, images.stream().filter(image -> eligible.contains(image.imageId())).count());
        for (var issuer : learning.findEntities(WORLD)) learning.findDocuments(issuer.entityId(), WORLD);
        assertEquals(before, repository.findQuizEligibleCandidates(), "Passive browsing cannot activate any image");
        assertTrue(images.stream().filter(LearningDocumentPresentation::copy).noneMatch(image -> eligible.contains(image.imageId())));
    }

    @Test void continentsUseOnlyPinnedMappedIssuerMembershipAndWorldRetainsUnresolvedRecords() throws Exception {
        var learning = CatalogueApplicationContext.openReadOnly(CATALOGUE).learningService();
        var world = learning.findImages(WORLD);
        Map<ContinentCode, Integer> expected = Map.of(ContinentCode.EUROPE, 152, ContinentCode.ASIA, 172,
                ContinentCode.AFRICA, 95, ContinentCode.NORTH_AMERICA, 25, ContinentCode.SOUTH_AMERICA, 21,
                ContinentCode.OCEANIA, 26);
        Set<String> scopedIds = new HashSet<>();
        for (var continent : ContinentCode.values()) {
            var images = learning.findImages(GeographicScope.continent(continent));
            assertEquals(expected.get(continent).intValue(), images.size());
            assertEquals(world.stream().filter(image -> geography.entityIds(continent).contains(image.entityId()))
                    .map(LearningDocumentPresentation::imageId).collect(Collectors.toSet()),
                    images.stream().map(LearningDocumentPresentation::imageId).collect(Collectors.toSet()));
            for (var image : images) assertTrue(scopedIds.add(image.imageId()), "No invented multiple-continent assignment");
        }
        assertEquals(491, scopedIds.size());
        var unresolved = world.stream().filter(image -> image.geographyStatusKey().endsWith("UNRESOLVED")).toList();
        var worldOnly = world.stream().filter(image -> image.geographyStatusKey().endsWith("WORLD_ONLY")).toList();
        assertEquals(29, unresolved.size());
        assertEquals(1, worldOnly.size());
        for (var image : world) {
            if (!scopedIds.contains(image.imageId())) assertTrue(unresolved.contains(image) || worldOnly.contains(image));
        }
        var cyprus = learning.findEntities(GeographicScope.continent(ContinentCode.ASIA)).stream()
                .filter(entity -> entity.displayName().equals("Кіпр")).findFirst().orElseThrow();
        assertFalse(learning.findDocuments(cyprus.entityId(), GeographicScope.continent(ContinentCode.ASIA)).isEmpty());
        assertTrue(learning.findDocuments(cyprus.entityId(), GeographicScope.continent(ContinentCode.EUROPE)).isEmpty());
    }

    @Test void presentationDisclosesEffectiveReviewCopyHistoryConflictAndNeutralFallback() throws Exception {
        var images = CatalogueApplicationContext.openReadOnly(CATALOGUE).learningService().findImages(WORLD);
        var eligible = images.stream().filter(image -> image.verified() && image.quizEnabled()).findFirst().orElseThrow();
        assertEquals(RESOURCES.getString("learning.full.verifiedEnabled"), presentation.status(eligible));
        var pending = images.stream().filter(image -> image.documentReviewStatus() == ReviewStatus.AUTO_CLASSIFIED
                && !image.copy()).findFirst().orElseThrow();
        assertTrue(presentation.status(pending).contains(RESOURCES.getString("learning.full.pending")));
        var needsReview = images.stream().filter(image -> image.documentReviewStatus() == ReviewStatus.NEEDS_REVIEW
                && !image.copy()).findFirst().orElseThrow();
        assertTrue(presentation.status(needsReview).contains(RESOURCES.getString("learning.full.needsReview")));
        var copy = images.stream().filter(LearningDocumentPresentation::copy).findFirst().orElseThrow();
        assertTrue(presentation.status(copy).contains(RESOURCES.getString("learning.full.copy")));
        assertTrue(presentation.identity(copy).contains(copy.canonicalImageId()));
        var unknown = images.stream().filter(image -> TerminologyRegistry.defaultRegistry()
                .entry(image.canonicalDocumentId()).isEmpty()).findFirst().orElseThrow();
        assertEquals(RESOURCES.getString("terminology.unknownName"), presentation.label(unknown).name());
        assertTrue(presentation.label(unknown).detail().contains(RESOURCES.getString("terminology.unverified")));
        var historical = images.stream().filter(image -> presentation.label(image).historical()).findFirst().orElseThrow();
        assertFalse(historical.quizEnabled());
        assertTrue(presentation.status(historical).contains(RESOURCES.getString("terminology.historical")));
        assertTrue(presentation.label(historical).detail().contains(RESOURCES.getString("terminology.individualValidityUnknown")));
        var conflict = images.stream().filter(image -> presentation.label(image).classificationConflict()).findFirst().orElseThrow();
        assertFalse(conflict.quizEnabled());
        assertTrue(presentation.status(conflict).contains(RESOURCES.getString("learning.full.classificationConflict")));
        var reviewedDisabled = withState(eligible, ReviewStatus.VERIFIED, false);
        assertEquals(RESOURCES.getString("learning.full.reviewedDisabled"), presentation.status(reviewedDisabled));
        assertEquals(RESOURCES.getString("learning.full.excluded"), presentation.status(withState(eligible, ReviewStatus.EXCLUDED, false)));
    }

    @Test void fullLearningReadsLeaveSourceAssetsAndCatalogueIntactAndMissingSourcesDoNotChangeCoverage() throws Exception {
        byte[] catalogueHash = MessageDigest.getInstance("SHA-256").digest(Files.readAllBytes(CATALOGUE));
        PassportManifestValidator.validate(Path.of("Зразки паспортних документів"), Path.of("data/passport-manifest"));
        var learning = CatalogueApplicationContext.openReadOnly(CATALOGUE).learningService();
        var locator = new FileSystemPassportImageLocator(temporaryDirectory);
        var images = learning.findImages(WORLD);
        assertThrows(RuntimeException.class, () -> locator.locate(images.getFirst().imageRelativePath()));
        assertEquals(521, learning.findImages(WORLD).size());
        for (var image : images) new FileSystemPassportImageLocator(Path.of("Зразки паспортних документів"))
                .locate(image.imageRelativePath());
        assertArrayEquals(catalogueHash, MessageDigest.getInstance("SHA-256").digest(Files.readAllBytes(CATALOGUE)));
        PassportManifestValidator.validate(Path.of("Зразки паспортних документів"), Path.of("data/passport-manifest"));
    }

    private static LearningDocumentPresentation withState(LearningDocumentPresentation image, ReviewStatus state, boolean enabled) {
        return new LearningDocumentPresentation(image.entityId(), image.entityDisplayName(), image.documentId(),
                image.imageId(), image.imageRelativePath(), image.documentTypeLabelKey(), image.title(), image.variant(),
                image.documentId(), image.imageId(), state, state, state, enabled, image.geographyStatusKey());
    }
}
