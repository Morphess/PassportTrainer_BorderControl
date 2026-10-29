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
import ua.passporttrainer.service.LearningService;
import ua.passporttrainer.service.QuizGenerationException;
import ua.passporttrainer.service.QuizGenerationService;

import static org.junit.jupiter.api.Assertions.*;

class AdvancedCatalogueActivationTest {
    private record Target(String suffix, String entityId, DocumentType type, String sha256,
                          ContinentCode continent, String officialModel) {
        String documentId() { return "document:" + suffix; }
        String imageId() { return "image:" + suffix; }
        String id(ReviewDecisionSource.TargetType kind) {
            return switch (kind) {
                case ENTITY -> entityId;
                case DOCUMENT -> documentId();
                case IMAGE -> imageId();
            };
        }
    }

    private static final List<Target> TARGETS = List.of(
            new Target("20843a7d4529b269e0d2843ae3d7f0d9d3d29cece62b42b95a1722beaf569090",
                    "entity:938e41a628fdc58e29c8f60e70595d86b7cb4f4a1c3a21d5a8194d000d83f507",
                    DocumentType.DIPLOMATIC_PASSPORT,
                    "b4c3efe72978a03715bebc2758b5bf1b241940bb9fc3f228bc09a08f681e79ba",
                    ContinentCode.AFRICA, "BWA-AD-02001"),
            new Target("b003e42fcab5d82008e91468286c719f3c3bdd9392309e8b2e9a7fdfb8be78f6",
                    "entity:31434e6f29d9f997078eaf9689d7a6f00d5733d48f49273fe7b5a862f3850e2e",
                    DocumentType.ORDINARY_PASSPORT,
                    "ab763f240042a1059ab1b6ceb2c3c7f9ac4f9b9871936a25cfe0230d3980c7ae",
                    ContinentCode.ASIA, "VNM-AO-03001"),
            new Target("164f7b5b770f3014cf40e93f6f608302498506e6ff9fbb92e59da58b3026e830",
                    "entity:b5b3b3b50547eae73bb9cb6a75591042b15608b820f35ff6faa4600a02354248",
                    DocumentType.SERVICE_PASSPORT,
                    "37a543f11202479fa000c015619afefaaa4b0828ac9a10d0dab893daada84ec8",
                    ContinentCode.AFRICA, "MAR-AS-02001"),
            new Target("72fc4493a6658a7b52b4161101b2f8451fd3fac7d6f71a0e4d4253422b66e053",
                    "entity:5568cd58d0746d32d452e6987143ca1df5feef23d6084cf0874163624eb9b97d",
                    DocumentType.DIPLOMATIC_PASSPORT,
                    "60abe4d55087c47200632f9c64294657231e0020885f10c13849ec62869581ac",
                    ContinentCode.SOUTH_AMERICA, "ARG-AD-02001"));
    private static final Set<String> APPROVED = TARGETS.stream().map(Target::documentId).collect(Collectors.toSet());
    private static final Instant APPROVAL_DAY = Instant.parse("2026-10-29T00:00:00Z");
    private static final Clock CLOCK = Clock.fixed(APPROVAL_DAY, ZoneOffset.UTC);
    private static final GeographicScope WORLD = GeographicScope.world();
    private static final GeographicScope EUROPE = GeographicScope.continent(ContinentCode.EUROPE);
    private static final Set<String> HELD = Set.of(
            "document:4b2e3241c5d889e1ad2f168e12c1631e75bbaefecbb495db8362cbea492f5fa3",
            "document:e09ca51c7a1f04fdc17c0cf72b0435f5561e7986c33d1988345362acfd23b6ee",
            "document:7c41b42d164fa51900f94a1c912e474cc530311a3ca2bf800f43092cab83af7e",
            "document:e1ee11efbad01b5006c492d5aa62043f515d144ff603ce27f05cd862be5d8c5a",
            "document:64810db88106637a0d0948dff39155d5572a183911722d6d850b1cf64cb43c13");
    @TempDir Path directory;

    @Test
    void exactHumanApprovalsAreFingerprintBoundCanonicalAndPreserveAllPriorReviews() throws Exception {
        var manifest = ManifestCatalogue.read(CatalogueTestSupport.MANIFEST_DIRECTORY);
        var source = ReviewDecisionSource.read(CatalogueTestSupport.REVIEW_SOURCE);
        ReviewDecisionValidator.validate(manifest, source);
        var prior = priorSource(source);
        assertEquals(83, prior.records().size());
        assertEquals("11a106477abafeeace7e614074911498261f8492581e36453194214b6721d780", prior.checksum());
        assertEquals(98, source.records().size());
        for (var target : TARGETS) {
            var entity = manifest.entities().stream().filter(e -> e.id().equals(target.entityId())).findFirst().orElseThrow();
            var document = manifest.documents().stream().filter(d -> d.id().equals(target.documentId())).findFirst().orElseThrow();
            var image = manifest.images().stream().filter(i -> i.id().equals(target.imageId())).findFirst().orElseThrow();
            assertEquals(entity.id(), document.entityId());
            assertEquals(document.id(), image.documentId());
            assertEquals(target.type(), document.documentType());
            assertTrue(document.duplicateOfDocumentId().isEmpty());
            assertTrue(image.duplicateOfImageId().isEmpty());
            assertEquals(target.sha256(), image.sha256());
            assertEquals(target.sha256(), HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                    .digest(Files.readAllBytes(Path.of("Зразки паспортних документів").resolve(image.sourcePath())))));
            assertEquals(target.continent(), GeographyRegistry.defaultRegistry().entry(entity.id())
                    .orElseThrow().continent().orElseThrow());
            var fingerprints = Map.of(ReviewDecisionSource.TargetType.ENTITY, ReviewTargetFingerprint.entity(entity),
                    ReviewDecisionSource.TargetType.DOCUMENT, ReviewTargetFingerprint.document(document),
                    ReviewDecisionSource.TargetType.IMAGE, ReviewTargetFingerprint.image(image));
            for (var kind : ReviewDecisionSource.TargetType.values()) {
                var review = source.find(ReviewDecisionSource.RecordType.REVIEW, kind, target.id(kind));
                assertEquals(ReviewDecisionSource.Decision.VERIFIED, review.decision());
                assertEquals(fingerprints.get(kind), review.targetFingerprintSha256());
                var old = prior.find(ReviewDecisionSource.RecordType.REVIEW, kind, target.id(kind));
                if (old != null) {
                    assertEquals(old, review, "Previously verified issuer must not be overwritten");
                } else {
                    assertEquals("codex-gpt-6.1", review.reviewer());
                    assertFalse(review.decidedAt().isBefore(APPROVAL_DAY));
                    assertTrue(review.note().contains("2026-10-29"));
                    assertTrue(review.note().contains(target.officialModel()));
                }
            }
            var enabled = source.find(ReviewDecisionSource.RecordType.QUIZ_ACTIVATION,
                    ReviewDecisionSource.TargetType.DOCUMENT, target.documentId());
            assertEquals(ReviewDecisionSource.Decision.ENABLED, enabled.decision());
            assertEquals(fingerprints.get(ReviewDecisionSource.TargetType.DOCUMENT), enabled.targetFingerprintSha256());
        }
    }

    @Test
    void eachNewActivationStillRequiresEveryVerifiedDependencyAndCurrentFingerprint() throws Exception {
        var manifest = ManifestCatalogue.read(CatalogueTestSupport.MANIFEST_DIRECTORY);
        var source = ReviewDecisionSource.read(CatalogueTestSupport.REVIEW_SOURCE);
        for (var target : TARGETS) {
            for (var kind : ReviewDecisionSource.TargetType.values()) {
                var record = source.find(ReviewDecisionSource.RecordType.REVIEW, kind, target.id(kind));
                var missing = ReviewDecisionSource.of(source.records().stream().filter(r -> !r.equals(record)).toList());
                var expected = switch (kind) {
                    case ENTITY -> ReviewFailureReason.ENTITY_NOT_VERIFIED;
                    case DOCUMENT -> ReviewFailureReason.DOCUMENT_NOT_VERIFIED;
                    case IMAGE -> ReviewFailureReason.IMAGE_NOT_VERIFIED;
                };
                assertEquals(expected, assertThrows(ReviewValidationException.class,
                        () -> ReviewDecisionValidator.validate(manifest, missing)).reason());
                var stale = source.replacing(new ReviewDecisionSource.DecisionRecord(record.recordType(), kind,
                        record.targetId(), "0".repeat(64), record.decision(), record.reviewer(),
                        record.decidedAt(), record.note()));
                assertEquals(ReviewFailureReason.STALE_TARGET_REVISION, assertThrows(ReviewValidationException.class,
                        () -> ReviewDecisionValidator.validate(manifest, stale)).reason());
            }
        }
    }

    @Test
    void actualRebuildAddsOnlyFourSourcesAndKeepsEveryOtherRecordDisabledOrUnchanged() throws Exception {
        var previous = previousRepository().findQuizEligibleCandidates();
        var repository = currentRepository();
        var current = repository.findQuizEligibleCandidates();
        assertEquals(23, previous.size());
        assertEquals(27, current.size());
        Set<String> expected = new HashSet<>(previous.stream().map(QuizCandidate::documentId).toList());
        expected.addAll(APPROVED);
        assertEquals(expected, current.stream().map(QuizCandidate::documentId).collect(Collectors.toSet()));
        assertEquals(previous, current.stream().filter(c -> !APPROVED.contains(c.documentId())).toList());
        assertEquals(15, current.stream().map(QuizCandidate::entityId).distinct().count());
        assertEquals(27, current.stream().map(QuizCandidate::imageSha256).distinct().count());
        assertTrue(current.stream().allMatch(QuizCandidate::usable));
        assertTrue(java.util.Collections.disjoint(expected, HELD));
        var learning = new LearningService(repository);
        for (var target : TARGETS) {
            var scope = GeographicScope.continent(target.continent());
            assertTrue(learning.findEligibleDocuments(target.entityId(), scope).stream()
                    .anyMatch(d -> d.documentId().equals(target.documentId())));
            var request = new QuizGenerationRequest(1, 0, QuizMode.TRAINING, 1, 4,
                    Set.of(QuizQuestionType.DOCUMENT_TYPE), Set.of(), Set.of(target.entityId()),
                    Set.of(target.type()), 33, WORLD, GeographicScopePolicy.forScope(WORLD));
            var question = new QuizGenerationService(repository, CLOCK).generate(request).questions().getFirst();
            assertEquals(target.documentId(), question.subject().id());
            assertEquals(target.type().name(), question.correctAnswerId());
        }
    }

    @Test
    void scopePreflightKeepsFourOptionsCountsDeterminismAndEuropeanQuestionsUnchanged() throws Exception {
        var repository = currentRepository();
        var learning = new LearningService(repository);
        var generator = new QuizGenerationService(repository, CLOCK);
        var previous = new QuizGenerationService(previousRepository(), CLOCK);
        var counts = Map.of(WORLD, List.of(27, 15), EUROPE, List.of(15, 4),
                GeographicScope.continent(ContinentCode.ASIA), List.of(5, 5),
                GeographicScope.continent(ContinentCode.AFRICA), List.of(4, 3),
                GeographicScope.continent(ContinentCode.NORTH_AMERICA), List.of(1, 1),
                GeographicScope.continent(ContinentCode.SOUTH_AMERICA), List.of(2, 2),
                GeographicScope.continent(ContinentCode.OCEANIA), List.of(0, 0));
        for (var entry : counts.entrySet()) {
            var scope = entry.getKey();
            var issuers = learning.findEligibleEntities(scope);
            assertEquals(entry.getValue().get(1).intValue(), issuers.size());
            assertEquals(entry.getValue().getFirst().intValue(), issuers.stream()
                    .flatMap(e -> learning.findEligibleDocuments(e.entityId(), scope).stream()).count());
            for (var mode : List.of(QuizMode.TRAINING, QuizMode.EXAMINATION)) {
                var request = request(scope, mode, mode == QuizMode.TRAINING ? 5 : 10,
                        QuizQuestionType.generatedTypes());
                boolean available = scope.equals(WORLD) || scope.equals(EUROPE)
                        || (scope.equals(GeographicScope.continent(ContinentCode.ASIA)) && mode == QuizMode.TRAINING);
                if (available) {
                    var questions = generator.generate(request).questions();
                    assertEquals(request.questionCount(), questions.size());
                    assertEquals(questions, generator.generate(request).questions());
                    if (scope.equals(EUROPE)) assertEquals(previous.generate(request).questions(), questions);
                    for (var question : questions) {
                        assertEquals(4, question.options().stream().map(QuizContent::id).distinct().count());
                        assertEquals(1, question.options().stream()
                                .filter(o -> o.id().equals(question.correctAnswerId())).count());
                    }
                } else {
                    var failure = assertThrows(QuizGenerationException.class, () -> generator.generate(request));
                    assertEquals(QuizGenerationFailureReason.INSUFFICIENT_ELIGIBLE_DATA, failure.reason());
                    assertEquals(entry.getValue().getFirst().intValue(), failure.availableCandidateCount());
                }
            }
        }
        assertEquals(QuizGenerationFailureReason.INSUFFICIENT_DISTRACTORS,
                assertThrows(QuizGenerationException.class, () -> generator.generate(request(
                        GeographicScope.continent(ContinentCode.ASIA), QuizMode.TRAINING, 1,
                        Set.of(QuizQuestionType.FIND_ORDINARY_PASSPORT)))).reason());
    }

    private static ReviewDecisionSource priorSource(ReviewDecisionSource source) {
        return ReviewDecisionSource.of(source.records().stream()
                .filter(r -> r.decidedAt().isBefore(APPROVAL_DAY)).toList());
    }

    private SQLitePassportRepository previousRepository() throws Exception {
        Path path = directory.resolve("prior.tsv");
        Files.write(path, priorSource(ReviewDecisionSource.read(CatalogueTestSupport.REVIEW_SOURCE)).canonicalBytes());
        var provider = new SQLiteConnectionProvider(directory.resolve("prior.sqlite"));
        new PassportCatalogueImporter(provider).rebuild(CatalogueTestSupport.MANIFEST_DIRECTORY, path);
        return new SQLitePassportRepository(provider);
    }

    private SQLitePassportRepository currentRepository() throws Exception {
        return new SQLitePassportRepository(CatalogueTestSupport.importCatalogue(directory.resolve("current.sqlite")));
    }

    private static QuizGenerationRequest request(GeographicScope scope, QuizMode mode, int count,
                                                 Set<QuizQuestionType> types) {
        return new QuizGenerationRequest(1, 0, mode, count, 4, types, Set.of(), Set.of(), Set.of(), 33,
                scope, GeographicScopePolicy.forScope(scope));
    }
}
