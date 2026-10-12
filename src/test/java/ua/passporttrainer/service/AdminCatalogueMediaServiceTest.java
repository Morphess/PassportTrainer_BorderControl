package ua.passporttrainer.service;

import java.awt.image.BufferedImage;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.time.Instant;
import java.util.HexFormat;
import java.util.List;
import java.util.Optional;
import javax.imageio.ImageIO;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import ua.passporttrainer.CatalogueTestSupport;
import ua.passporttrainer.catalogue.CatalogueApplicationContext;
import ua.passporttrainer.database.ApplicationDatabaseContext;
import ua.passporttrainer.database.SQLiteConnectionProvider;
import ua.passporttrainer.geography.GeographyRegistry;
import ua.passporttrainer.image.FileSystemPassportImageLocator;
import ua.passporttrainer.media.InvalidManagedMediaException;
import ua.passporttrainer.media.ManagedMediaResolver.ChecksumPolicy;
import ua.passporttrainer.media.ManagedMediaStorageException;
import ua.passporttrainer.model.*;
import ua.passporttrainer.repository.RepositoryAccessException;
import ua.passporttrainer.security.AuthenticatedUser;

import static org.junit.jupiter.api.Assertions.*;

class AdminCatalogueMediaServiceTest {
    @TempDir Path directory;
    private ApplicationDatabaseContext application;
    private CatalogueApplicationContext catalogue;
    private AdminCatalogueMediaService service;
    private Path catalogueDatabase;
    private Path assets;
    private Path source;
    private PassportDocument document;
    private PassportImage image;

    @BeforeEach void createFixture() throws Exception {
        catalogueDatabase = directory.resolve("catalogue.sqlite");
        CatalogueTestSupport.importCatalogue(catalogueDatabase);
        catalogue = CatalogueApplicationContext.openReadOnly(catalogueDatabase);
        application = AuthoredRuntimeTestSupport.open(directory.resolve("application"));
        String issuerId = catalogue.learningService().findEligibleEntities().getFirst().entityId();
        document = catalogue.passportService().findByCountryId(issuerId).stream()
                .filter(value -> value.reviewStatus() == ReviewStatus.VERIFIED && value.imageCount() > 0)
                .findFirst().orElseThrow();
        image = catalogue.passportService().findImages(document.id()).getFirst();
        assets = directory.resolve("assets");
        source = assets.resolve(image.relativePath());
        Files.createDirectories(source.getParent());
        Files.copy(Path.of("Зразки паспортних документів").resolve(image.relativePath()), source);
        service = new AdminCatalogueMediaService(application.adminMediaService(), catalogue.countryService(),
                catalogue.passportService(), GeographyRegistry.defaultRegistry(), new FileSystemPassportImageLocator(assets));
    }

    @Test void canonicalScopeAndExactIssuerDocumentSelectionUseMetadataWithoutImporting() {
        var registry = GeographyRegistry.defaultRegistry();
        var world = service.findIssuers(GeographicScope.world());
        for (ContinentCode code : ContinentCode.values()) {
            var expected = world.stream().filter(value -> registry.entityIds(code).contains(value.entityId())).toList();
            assertEquals(expected, service.findIssuers(GeographicScope.continent(code)));
        }
        var issuer = world.stream().filter(value -> value.entityId().equals(document.countryId())).findFirst().orElseThrow();
        var selected = service.findDocuments(issuer.entityId()).stream()
                .filter(value -> value.documentId().equals(document.id())).findFirst().orElseThrow();
        var candidate = service.findImages(issuer.entityId(), selected.documentId()).getFirst();
        assertEquals(image.id(), candidate.imageId());
        assertEquals(issuer.displayName(), candidate.issuerName());
        assertEquals(ReviewStatus.VERIFIED, candidate.reviewStatus());
        assertTrue(application.mediaRepository().findAll().isEmpty());
        assertEquals(source.toUri(), service.previewImage(document.id(), image.id()));
        assertTrue(application.mediaRepository().findAll().isEmpty());
    }

    @Test void emptyDocumentAndContinentQueriesStayEmpty() throws Exception {
        updateCatalogue("UPDATE documents SET review_status = 'EXCLUDED', quiz_eligible = 0");
        assertEquals(List.of(), service.findDocuments(document.countryId()));
        updateCatalogue("UPDATE entities SET review_status = 'EXCLUDED'");
        assertEquals(List.of(), service.findIssuers(GeographicScope.world()));
        assertEquals(List.of(), service.findIssuers(GeographicScope.continent(ContinentCode.EUROPE)));
    }

    @Test void importsIdenticalBytesIntoIndependentManagedFilesWithoutChangingSource() throws Exception {
        byte[] original = Files.readAllBytes(source);
        var first = service.importImage(document.id(), image.id());
        var second = service.importImage(document.id(), image.id());
        Path firstFile = application.managedMediaResolver().resolve(first, ChecksumPolicy.VERIFY_SHA256);
        assertAll(
                () -> assertArrayEquals(original, Files.readAllBytes(source)),
                () -> assertEquals(-1L, Files.mismatch(source, firstFile)),
                () -> assertEquals(Optional.of(image.sha256()), first.sha256()),
                () -> assertEquals(Optional.of(HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(original))), first.sha256()),
                () -> assertEquals(image.width(), first.widthPixels().orElseThrow()),
                () -> assertEquals(image.height(), first.heightPixels().orElseThrow()),
                () -> assertTrue(firstFile.startsWith(directory.resolve("application/media").toRealPath())),
                () -> assertFalse(Path.of(first.reference()).isAbsolute()),
                () -> assertFalse(first.reference().contains("..")),
                () -> assertEquals(MediaReferenceType.UPLOADED_FILE, first.referenceType()),
                () -> assertEquals(first, application.mediaRepository().findById(first.mediaId()).orElseThrow()),
                () -> assertNotEquals(first.mediaId(), second.mediaId()),
                () -> assertNotEquals(first.reference(), second.reference()),
                () -> assertEquals(first.sha256(), second.sha256())
        );
    }

    @Test void promptAndFourOptionCopiesSurviveSourceLossVersioningAndArchive() throws Exception {
        var prompt = service.importImage(document.id(), image.id());
        var options = new java.util.ArrayList<QuestionOption>();
        for (int index = 0; index < 4; index++) {
            var media = service.importImage(document.id(), image.id());
            options.add(new QuestionOption("choice-" + index, index, "Option " + index,
                    index == 2, Optional.of(media.mediaId())));
        }
        var question = application.adminQuestionService().createDraftQuestion(new QuestionVersionInput(
                AuthoredQuestionType.IMAGE_BASED, "Select the matching document", Optional.empty(), Optional.empty(),
                Optional.empty(), options, Optional.of(prompt.mediaId()), QuestionApplicability.globalNeutral()));
        application.adminQuestionService().activateQuestion(question.questionId());
        var first = application.adminQuestionService().listQuestionVersions(question.questionId()).getFirst();
        var publication = AuthoredRuntimeTestSupport.publish(application, List.of(first));
        var replacement = service.importImage(document.id(), image.id());
        var second = application.adminQuestionService().createNextVersion(question.questionId(), new QuestionVersionInput(
                first.questionType(), "A later immutable version", first.instructions(), first.explanation(), first.difficulty(),
                first.options(), Optional.of(replacement.mediaId()), first.applicability()));
        assertEquals(2, second.versionNumber());
        assertEquals(first, application.adminQuestionService().listQuestionVersions(question.questionId()).getFirst());
        application.adminMediaService().archiveMetadata(prompt.mediaId());
        application.adminQuestionService().archiveQuestion(question.questionId());
        Files.delete(source); // Only the temporary source copy, never the protected original.
        Files.delete(catalogueDatabase);
        var provider = new AuthoredQuestionSetProvider(application.publishedAssessmentQueryService(),
                application.mediaRepository(), application.managedMediaResolver(), new FileSystemPassportImageLocator(assets));
        var set = provider.provide(new QuestionSetRequest(91, 0, QuizMode.EXAMINATION, 27,
                new PublishedAssessmentExecutionDefinition(publication.assessmentId(), publication.versionId())));
        var runtime = set.questions().getFirst();
        var runtimePrompt = ((QuizContent.AuthoredPrompt) runtime.subject()).media().orElseThrow();
        assertEquals(MediaReferenceType.UPLOADED_FILE, runtimePrompt.origin());
        assertTrue(Files.isReadable(Path.of(runtimePrompt.location())));
        assertEquals(first.versionId(), set.executionDescriptor().questionVersionMapping().get(runtime.id()));
        for (var option : runtime.options()) {
            var managed = ((QuizContent.AuthoredOption) option).media().orElseThrow();
            assertEquals(MediaReferenceType.UPLOADED_FILE, managed.origin());
            assertTrue(Files.isReadable(Path.of(managed.location())));
        }
    }

    @Test void malformedAndMismatchedIdentitiesCannotBecomeFilesystemPaths() {
        for (String malformed : List.of("", "../outside.jpg", "/tmp/outside.jpg", "C:\\outside.jpg")) {
            assertEquals(CatalogueMediaSelectionException.Reason.INVALID_REFERENCE,
                    assertThrows(CatalogueMediaSelectionException.class,
                            () -> service.importImage(malformed, image.id())).reason());
            assertThrows(CatalogueMediaSelectionException.class, () -> service.importImage(document.id(), malformed));
        }
        var other = catalogue.countryService().findAll().stream()
                .filter(value -> !value.id().equals(document.countryId())).findFirst().orElseThrow();
        assertThrows(CatalogueMediaSelectionException.class, () -> service.findImages(other.id(), document.id()));
        assertTrue(application.mediaRepository().findAll().isEmpty());
    }

    @ParameterizedTest @ValueSource(strings = {"../outside.jpg", "C:/outside.jpg"})
    void canonicalLocatorRejectsUnsafeCataloguePaths(String relativePath) throws Exception {
        setSourcePath(relativePath);
        assertEquals(CatalogueMediaSelectionException.Reason.SOURCE_UNAVAILABLE,
                assertThrows(CatalogueMediaSelectionException.class,
                        () -> service.importImage(document.id(), image.id())).reason());
        assertNoImport();
    }

    @Test void missingAndSymlinkEscapingSourcesAreRejected() throws Exception {
        Files.delete(source);
        assertThrows(CatalogueMediaSelectionException.class, () -> service.previewImage(document.id(), image.id()));
        Path outside = directory.resolve("outside.jpg");
        Files.copy(Path.of("Зразки паспортних документів").resolve(image.relativePath()), outside);
        Files.createSymbolicLink(assets.resolve("escape.jpg"), outside);
        setSourcePath("escape.jpg");
        assertThrows(CatalogueMediaSelectionException.class, () -> service.importImage(document.id(), image.id()));
        assertNoImport();
    }

    @ParameterizedTest @ValueSource(strings = {"corrupt", "gif", "tampered"})
    void invalidUnsupportedAndChangedSourceBytesLeaveNoPartialImport(String failure) throws Exception {
        if (failure.equals("corrupt")) Files.writeString(source, "not an image");
        else {
            BufferedImage changed = new BufferedImage(3, 2, BufferedImage.TYPE_INT_RGB);
            changed.setRGB(0, 0, 0xabcdef);
            assertTrue(ImageIO.write(changed, failure.equals("gif") ? "gif" : "png", source.toFile()));
        }
        assertThrows(InvalidManagedMediaException.class, () -> service.importImage(document.id(), image.id()));
        assertNoImport();
    }

    @Test void databaseAndFileFinalizationFailuresCompensateCatalogueImports() throws Exception {
        try (var connection = new SQLiteConnectionProvider(directory.resolve("application/application.sqlite")).getConnection();
             var statement = connection.createStatement()) {
            statement.execute("CREATE TRIGGER fail_import BEFORE INSERT ON media_metadata BEGIN SELECT RAISE(ABORT, 'forced insert failure'); END");
        }
        assertThrows(RepositoryAccessException.class, () -> service.importImage(document.id(), image.id()));
        assertNoImport();
        try (var connection = new SQLiteConnectionProvider(directory.resolve("application/application.sqlite")).getConnection();
             var statement = connection.createStatement()) { statement.execute("DROP TRIGGER fail_import"); }
        Path root = directory.resolve("application/media");
        Files.writeString(root.resolve("objects"), "blocks finalization");
        assertThrows(ManagedMediaStorageException.class, () -> service.importImage(document.id(), image.id()));
        assertTrue(application.mediaRepository().findAll().isEmpty());
        try (var staging = Files.list(root.resolve(".staging"))) { assertEquals(0L, staging.count()); }
    }

    @Test void userAnonymousAndInactiveAdminAreDeniedBeforeBrowsePreviewOrImport() throws Exception {
        var admin = application.userRepository().findById(application.currentUserSession().current().orElseThrow().id()).orElseThrow();
        application.currentUserSession().logout();
        assertDenied();
        var user = application.userRepository().create(new NewUser("learner", "Learner", "fixture-hash", UserRole.USER, admin.createdAt()));
        application.currentUserSession().login(AuthenticatedUser.from(user));
        assertDenied();
        application.currentUserSession().login(AuthenticatedUser.from(admin));
        application.userRepository().update(new User(admin.id(), admin.username(), admin.displayName(), admin.passwordHash(),
                admin.role(), false, admin.createdAt(), Instant.now()));
        assertDenied();
        assertNoImport();
    }

    private void assertDenied() {
        assertThrows(AuthorizationException.class, () -> service.findIssuers(GeographicScope.world()));
        assertThrows(AuthorizationException.class, () -> service.previewImage(document.id(), image.id()));
        assertThrows(AuthorizationException.class, () -> service.importImage(document.id(), image.id()));
    }

    private void assertNoImport() throws Exception {
        assertTrue(application.mediaRepository().findAll().isEmpty());
        try (var files = Files.walk(directory.resolve("application/media"))) {
            assertEquals(0L, files.filter(Files::isRegularFile).count());
        }
    }

    private void updateCatalogue(String sql) throws Exception {
        try (var connection = new SQLiteConnectionProvider(catalogueDatabase).getConnection();
             var statement = connection.createStatement()) { statement.execute(sql); }
    }

    private void setSourcePath(String relativePath) throws Exception {
        try (var connection = new SQLiteConnectionProvider(catalogueDatabase).getConnection();
             var statement = connection.prepareStatement("UPDATE passport_images SET source_relative_path = ? WHERE id = ?")) {
            statement.setString(1, relativePath); statement.setString(2, image.id()); statement.executeUpdate();
        }
    }
}
