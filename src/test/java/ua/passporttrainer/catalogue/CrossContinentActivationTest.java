package ua.passporttrainer.catalogue;

import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.HashSet;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import ua.passporttrainer.CatalogueTestSupport;
import ua.passporttrainer.database.ApplicationDatabaseContext;
import ua.passporttrainer.database.SQLiteConnectionProvider;
import ua.passporttrainer.geography.GeographyRegistry;
import ua.passporttrainer.manifest.ManifestCatalogue;
import ua.passporttrainer.model.ContinentCode;
import ua.passporttrainer.model.DocumentType;
import ua.passporttrainer.model.GeographicScope;
import ua.passporttrainer.model.GeographicScopePolicy;
import ua.passporttrainer.model.QuizCandidate;
import ua.passporttrainer.model.QuizContent;
import ua.passporttrainer.model.QuizGenerationFailureReason;
import ua.passporttrainer.model.QuizGenerationRequest;
import ua.passporttrainer.model.QuizMode;
import ua.passporttrainer.model.QuizQuestionType;
import ua.passporttrainer.repository.sqlite.SQLitePassportRepository;
import ua.passporttrainer.service.GeneratedQuestionSetProvider;
import ua.passporttrainer.service.LearningService;
import ua.passporttrainer.service.QuizGenerationException;
import ua.passporttrainer.service.QuizGenerationService;
import ua.passporttrainer.service.ScopeAvailabilityService;
import ua.passporttrainer.service.TrainingConfigurationFactory;

import static org.junit.jupiter.api.Assertions.*;

class CrossContinentActivationTest {
    private record Target(String suffix, String entityId, DocumentType type, String sha256) {
        String documentId() { return "document:" + suffix; }
        String imageId() { return "image:" + suffix; }
    }

    private static final List<Target> TARGETS = List.of(
            new Target("3a878f38014475eeb719de45ac17e4148d3999e4fe95fcf0bc7a5d95f8d35ea6",
                    "entity:d550d5f51e6a4916a663822ebd25b991d9e3de512c826be26f121c4b1cff870b",
                    DocumentType.DIPLOMATIC_PASSPORT,
                    "48f4359de42c76758e3530a01405ba8321e7e887cb570b23cf98cb21df4ff3f4"),
            new Target("c4f74f9c50e5f466ce1f1cfef13756784df784040132c6b99f7cc87ea7410888",
                    "entity:3494f7114582da4a7574602296c2a232c4bf74f818babd1a92edd935cbe0054b",
                    DocumentType.DIPLOMATIC_PASSPORT,
                    "b5686f8fb1b3063afd56bc32a085cf71ef2cf2eb7991dcb5e1ab464b7f16a922"),
            new Target("7335bb493bead9be0c3d2e8d5a8d17e3e167d9a4367b8b42db1bd35c08a651a1",
                    "entity:5c762f428c3eb7f3c6fed15e234dcd139cb5ff35d032c80394e996782bfb3dad",
                    DocumentType.ORDINARY_PASSPORT,
                    "39b2f80bea92eaeae9451fa61d720a294bf461d7985d1efe58c16c7eb8dbbe95"));
    private static final Set<String> APPROVED = TARGETS.stream().map(Target::documentId).collect(Collectors.toSet());
    private static final Set<String> UNAPPROVED = Set.of(
            "document:3573984b5d61a16bda2f847f4741db4649d8758c791016baec3b5d2b396f86c4",
            "document:20843a7d4529b269e0d2843ae3d7f0d9d3d29cece62b42b95a1722beaf569090",
            "document:64810db88106637a0d0948dff39155d5572a183911722d6d850b1cf64cb43c13",
            "document:6272239bf48e8641f2ae71556adb27b7596f4f19980fa2a1a0e54499cac397a0",
            "document:95be484cb9f3fc2e84198517a1b19c76e54cfd0dc8ca5dc33477867ea6f7b357",
            "document:e09ca51c7a1f04fdc17c0cf72b0435f5561e7986c33d1988345362acfd23b6ee");
    private static final GeographicScope WORLD = GeographicScope.world();
    private static final GeographicScope EUROPE = GeographicScope.continent(ContinentCode.EUROPE);
    private static final GeographicScope ASIA = GeographicScope.continent(ContinentCode.ASIA);
    private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-10-14T00:00:00Z"), ZoneOffset.UTC);
    @TempDir Path directory;

    @Test
    void approvedIdentitiesHaveIndependentCurrentReviewsAndExplicitActivation() throws Exception {
        var manifest = ManifestCatalogue.read(CatalogueTestSupport.MANIFEST_DIRECTORY);
        var source = ReviewDecisionSource.read(CatalogueTestSupport.REVIEW_SOURCE);
        ReviewDecisionValidator.validate(manifest, source);
        for (Target target : TARGETS) {
            var entity = manifest.entities().stream().filter(e -> e.id().equals(target.entityId())).findFirst().orElseThrow();
            var document = manifest.documents().stream().filter(d -> d.id().equals(target.documentId())).findFirst().orElseThrow();
            var image = manifest.images().stream().filter(i -> i.id().equals(target.imageId())).findFirst().orElseThrow();
            assertEquals(target.entityId(), document.entityId());
            assertEquals(target.documentId(), image.documentId());
            assertEquals(target.type(), document.documentType());
            assertTrue(document.duplicateOfDocumentId().isEmpty());
            assertTrue(image.duplicateOfImageId().isEmpty());
            assertEquals(target.sha256(), image.sha256());
            assertEquals(target.sha256(), HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(
                    Files.readAllBytes(Path.of("Зразки паспортних документів").resolve(image.sourcePath())))));
            Map<ReviewDecisionSource.TargetType, String> fingerprints = Map.of(
                    ReviewDecisionSource.TargetType.ENTITY, ReviewTargetFingerprint.entity(entity),
                    ReviewDecisionSource.TargetType.DOCUMENT, ReviewTargetFingerprint.document(document),
                    ReviewDecisionSource.TargetType.IMAGE, ReviewTargetFingerprint.image(image));
            for (var kind : ReviewDecisionSource.TargetType.values()) {
                var review = source.find(ReviewDecisionSource.RecordType.REVIEW, kind, id(target, kind));
                assertNotNull(review);
                assertEquals(ReviewDecisionSource.Decision.VERIFIED, review.decision());
                assertEquals(fingerprints.get(kind), review.targetFingerprintSha256());
            }
            var activation = source.find(ReviewDecisionSource.RecordType.QUIZ_ACTIVATION,
                    ReviewDecisionSource.TargetType.DOCUMENT, target.documentId());
            assertEquals(ReviewDecisionSource.Decision.ENABLED, activation.decision());
            assertEquals(fingerprints.get(ReviewDecisionSource.TargetType.DOCUMENT), activation.targetFingerprintSha256());
            assertEquals(ContinentCode.ASIA, GeographyRegistry.defaultRegistry().entry(target.entityId())
                    .orElseThrow().continent().orElseThrow());
        }
    }

    @Test
    void rebuildAddsOnlyApprovedCanonicalDocumentsAndPreservesPriorEligibleRecords() throws Exception {
        var prior = priorRepository();
        var current = currentRepository();
        var previous = prior.findQuizEligibleCandidates();
        var expanded = current.findQuizEligibleCandidates();
        Set<String> expected = new HashSet<>(ids(previous));
        expected.addAll(APPROVED);
        assertEquals(expected, ids(expanded));
        assertEquals(previous, expanded.stream().filter(c -> !APPROVED.contains(c.documentId())).toList());
        assertEquals(12, expanded.stream().map(QuizCandidate::entityId).distinct().count());
        assertTrue(expanded.stream().allMatch(QuizCandidate::usable));
        for (String documentId : UNAPPROVED) {
            assertFalse(ids(expanded).contains(documentId));
        }
        var manifest = ManifestCatalogue.read(CatalogueTestSupport.MANIFEST_DIRECTORY);
        for (var duplicate : manifest.documents()) {
            if (APPROVED.contains(duplicate.duplicateOfDocumentId())) {
                assertFalse(ids(expanded).contains(duplicate.id()));
            }
        }
    }

    @Test
    void approvedActivationStillRejectsMissingDependenciesStaleFingerprintsAndDuplicates() throws Exception {
        var manifest = ManifestCatalogue.read(CatalogueTestSupport.MANIFEST_DIRECTORY);
        var source = ReviewDecisionSource.read(CatalogueTestSupport.REVIEW_SOURCE);
        for (Target target : TARGETS) {
            for (var kind : ReviewDecisionSource.TargetType.values()) {
                var review = source.find(ReviewDecisionSource.RecordType.REVIEW, kind, id(target, kind));
                var missing = ReviewDecisionSource.of(source.records().stream().filter(r -> !r.equals(review)).toList());
                var expected = switch (kind) {
                    case ENTITY -> ReviewFailureReason.ENTITY_NOT_VERIFIED;
                    case DOCUMENT -> ReviewFailureReason.DOCUMENT_NOT_VERIFIED;
                    case IMAGE -> ReviewFailureReason.IMAGE_NOT_VERIFIED;
                };
                assertEquals(expected, assertThrows(ReviewValidationException.class,
                        () -> ReviewDecisionValidator.validate(manifest, missing)).reason());
                var stale = source.replacing(new ReviewDecisionSource.DecisionRecord(review.recordType(),
                        review.targetType(), review.targetId(), "0".repeat(64), review.decision(),
                        review.reviewer(), review.decidedAt(), review.note()));
                assertEquals(ReviewFailureReason.STALE_TARGET_REVISION, assertThrows(ReviewValidationException.class,
                        () -> ReviewDecisionValidator.validate(manifest, stale)).reason());
            }
        }
        var duplicate = manifest.documents().stream()
                .filter(d -> APPROVED.contains(d.duplicateOfDocumentId())).findFirst().orElseThrow();
        var duplicateActivation = source.replacing(new ReviewDecisionSource.DecisionRecord(
                ReviewDecisionSource.RecordType.QUIZ_ACTIVATION, ReviewDecisionSource.TargetType.DOCUMENT,
                duplicate.id(), ReviewTargetFingerprint.document(duplicate), ReviewDecisionSource.Decision.ENABLED,
                "test-reviewer", CLOCK.instant(), "Noncanonical activation must fail"));
        assertEquals(ReviewFailureReason.NONCANONICAL_DOCUMENT, assertThrows(ReviewValidationException.class,
                () -> ReviewDecisionValidator.validate(manifest, duplicateActivation)).reason());
    }

    @Test
    void asianLearningIsAvailableButDefaultGeneratedModesStillFailClosed() throws Exception {
        var repository = currentRepository();
        var learning = new LearningService(repository);
        var generator = new QuizGenerationService(repository, CLOCK);
        var application = ApplicationDatabaseContext.open(directory.resolve("application.sqlite"));
        var authored = new ua.passporttrainer.service.AuthoredQuestionSetProvider(
                application.publishedAssessmentQueryService(), application.mediaRepository(),
                application.managedMediaResolver(), new ua.passporttrainer.image.FileSystemPassportImageLocator(directory));
        var availability = new ScopeAvailabilityService(learning, GeographyRegistry.defaultRegistry(),
                new GeneratedQuestionSetProvider(generator), application.publishedAssessmentQueryService(),
                new TrainingConfigurationFactory(), new ua.passporttrainer.service.AuthoredAssessmentSelectionService(
                        application.publishedAssessmentQueryService(), configuration -> authored.provide(
                        new ua.passporttrainer.model.QuestionSetRequest(1, 0, configuration.mode(), 0,
                                configuration.executionDefinition()))));
        for (var scope : List.of(WORLD, EUROPE, ASIA)) {
            var actual = availability.findAvailability(scope);
            assertEquals(scope.equals(WORLD) ? 23 : scope.equals(EUROPE) ? 15 : 4, actual.eligibleDocumentCount());
            assertEquals(scope.equals(WORLD) ? 12 : 4, actual.eligibleIssuerCount());
            assertTrue(actual.learningAvailable());
            assertEquals(!scope.equals(ASIA), actual.training().available());
            assertEquals(!scope.equals(ASIA), actual.generatedExamination().available());
            assertEquals(!scope.equals(ASIA), actual.examinationAvailable());
        }
        Set<String> asianDocuments = learning.findEligibleEntities(ASIA).stream()
                .flatMap(e -> learning.findEligibleDocuments(e.entityId(), ASIA).stream())
                .map(d -> d.documentId()).collect(Collectors.toSet());
        Set<String> expectedAsian = new HashSet<>(APPROVED);
        expectedAsian.add("document:0802029fafa6b502181582e3c994b03fe9cd95daf424454db9ca2a6cb3aeff87");
        assertEquals(expectedAsian, asianDocuments);
        for (QuizMode mode : List.of(QuizMode.TRAINING, QuizMode.EXAMINATION)) {
            var failure = assertThrows(QuizGenerationException.class,
                    () -> generator.generate(request(ASIA, mode, mode == QuizMode.TRAINING ? 5 : 10,
                            QuizQuestionType.generatedTypes(), 0)));
            assertEquals(QuizGenerationFailureReason.INSUFFICIENT_ELIGIBLE_DATA, failure.reason());
            assertEquals(4, failure.availableCandidateCount());
        }
    }

    @Test
    void worldStrategiesUseApprovedRecordsWithoutChangingEuropeanSeededOutput() throws Exception {
        var generator = new QuizGenerationService(currentRepository(), CLOCK);
        var previous = new QuizGenerationService(priorRepository(), CLOCK);
        for (QuizMode mode : List.of(QuizMode.TRAINING, QuizMode.EXAMINATION)) {
            var request = request(EUROPE, mode, mode == QuizMode.TRAINING ? 5 : 10,
                    QuizQuestionType.generatedTypes(), 33);
            assertEquals(previous.generate(request).questions(), generator.generate(request).questions());
            var world = request(WORLD, mode, request.questionCount(), QuizQuestionType.generatedTypes(), 33);
            assertEquals(world.questionCount(), generator.generate(world).questions().size());
            assertEquals(generator.generate(world).questions(), generator.generate(world).questions());
        }
        for (QuizQuestionType type : QuizQuestionType.generatedTypes()) {
            Set<String> reached = new HashSet<>();
            for (long seed = 0; seed < 64; seed++) {
                var question = generator.generate(request(WORLD, QuizMode.TRAINING, 1, Set.of(type), seed))
                        .questions().getFirst();
                if (question.subject() instanceof QuizContent.Document document) reached.add(document.id());
                for (var option : question.options()) {
                    if (option instanceof QuizContent.Document document) reached.add(document.id());
                }
                assertEquals(1, question.options().stream().filter(o -> o.id().equals(question.correctAnswerId())).count());
                assertTrue(java.util.Collections.disjoint(reached, UNAPPROVED));
            }
            assertTrue(reached.containsAll(APPROVED), type.name());
        }
    }

    private SQLitePassportRepository currentRepository() throws Exception {
        Path source = directory.resolve("current.tsv");
        Files.write(source, baselineReviewSource().canonicalBytes());
        var provider = new SQLiteConnectionProvider(directory.resolve("current.sqlite"));
        new PassportCatalogueImporter(provider).rebuild(CatalogueTestSupport.MANIFEST_DIRECTORY, source);
        return new SQLitePassportRepository(provider);
    }

    private SQLitePassportRepository priorRepository() throws Exception {
        var current = baselineReviewSource();
        Set<String> newIds = TARGETS.stream().flatMap(t -> java.util.stream.Stream.of(
                t.entityId(), t.documentId(), t.imageId())).collect(Collectors.toSet());
        var prior = ReviewDecisionSource.of(current.records().stream().filter(r -> !newIds.contains(r.targetId())).toList());
        Path source = directory.resolve("prior.tsv");
        Files.write(source, prior.canonicalBytes());
        var provider = new SQLiteConnectionProvider(directory.resolve("prior.sqlite"));
        new PassportCatalogueImporter(provider).rebuild(CatalogueTestSupport.MANIFEST_DIRECTORY, source);
        return new SQLitePassportRepository(provider);
    }

    private static ReviewDecisionSource baselineReviewSource() throws Exception {
        // This regression retains the approved catalogue preceding the advanced-content batch.
        return ReviewDecisionSource.of(ReviewDecisionSource.read(CatalogueTestSupport.REVIEW_SOURCE)
                .records().stream().filter(record -> record.decidedAt()
                        .isBefore(Instant.parse("2026-10-29T00:00:00Z"))).toList());
    }

    private static String id(Target target, ReviewDecisionSource.TargetType kind) {
        return switch (kind) {
            case ENTITY -> target.entityId();
            case DOCUMENT -> target.documentId();
            case IMAGE -> target.imageId();
        };
    }

    private static Set<String> ids(List<QuizCandidate> candidates) {
        return candidates.stream().map(QuizCandidate::documentId).collect(Collectors.toSet());
    }

    private static QuizGenerationRequest request(GeographicScope scope, QuizMode mode, int count,
            Set<QuizQuestionType> types, long seed) {
        return new QuizGenerationRequest(1, 0, mode, count, 4, types, Set.of(), Set.of(), Set.of(), seed,
                scope, GeographicScopePolicy.forScope(scope));
    }
}
