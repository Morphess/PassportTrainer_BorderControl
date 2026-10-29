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

class GlobalCatalogueActivationTest {
    private record Target(String suffix, String entityId, DocumentType type, String sha256, ContinentCode continent) {
        String documentId() { return "document:" + suffix; }
        String imageId() { return "image:" + suffix; }
    }
    private static final List<Target> TARGETS = List.of(
            new Target("0802029fafa6b502181582e3c994b03fe9cd95daf424454db9ca2a6cb3aeff87",
                    "entity:45d33ccbc85c541298629b32854de2f927055cea5d0116f0c7167ea81d507f5c",
                    DocumentType.ORDINARY_PASSPORT,
                    "840646e910342b226449bd0c27e3f7a90bcc36fa834e77e5aeb2fdd3714238b3", ContinentCode.ASIA),
            new Target("e1bae473cdb02a79fa33c22816b445a3cbbcbeb7ae29adc4acd45f7c8111736d",
                    "entity:b5b3b3b50547eae73bb9cb6a75591042b15608b820f35ff6faa4600a02354248",
                    DocumentType.ORDINARY_PASSPORT,
                    "d6b0048b97da9cacf557cde27592d2c6fe73c11e0e4e95dd4a072f4542f5e8ab", ContinentCode.AFRICA),
            new Target("97c8bf5e74c3ed55526ed614ca76adc6d377579b24bc24deac1bb4d5dd41d723",
                    "entity:bd9dad240853626d1f28f0253ba7145c7b37bdc2a34f9319c56de65a7852bd56",
                    DocumentType.DIPLOMATIC_PASSPORT,
                    "55faa54484eebd54bb2382d2d5f11beddeac6555f87e30821b609ea3909ed3fe", ContinentCode.AFRICA),
            new Target("4ae2b49b12322a2f2f1c73a765660d9d86e495a38d84edff46fba2b1fcbf101a",
                    "entity:ebb067097c4cc50ffc1ea06ad67c729b08b468a8e890bd990ac2ee89b282a421",
                    DocumentType.ORDINARY_PASSPORT,
                    "45d77180eee9e9cff76cca548d7736b65d029260a6639d468ae367135a8b348a", ContinentCode.NORTH_AMERICA),
            new Target("b6dc2a37471c6c78c74c6ddd5c98afdfd3be5ee9022478368b2deaf9e05aab26",
                    "entity:0c81a1942f16707a75d23ad1ea3da638aaad34e15478d2723ba178c5e85b7f1b",
                    DocumentType.ORDINARY_PASSPORT,
                    "8fa3710935d31f0cd8456adee8a171ceb90f82b08bbb7e74bb3a36c8b858f420", ContinentCode.SOUTH_AMERICA));
    private static final String HELD_SOUTH_AFRICA =
            "document:7c41b42d164fa51900f94a1c912e474cc530311a3ca2bf800f43092cab83af7e";
    private static final Set<String> BLOCKED = Set.of(HELD_SOUTH_AFRICA,
            "document:3573984b5d61a16bda2f847f4741db4649d8758c791016baec3b5d2b396f86c4",
            "document:20843a7d4529b269e0d2843ae3d7f0d9d3d29cece62b42b95a1722beaf569090",
            "document:64810db88106637a0d0948dff39155d5572a183911722d6d850b1cf64cb43c13",
            "document:6272239bf48e8641f2ae71556adb27b7596f4f19980fa2a1a0e54499cac397a0",
            "document:95be484cb9f3fc2e84198517a1b19c76e54cfd0dc8ca5dc33477867ea6f7b357",
            "document:e09ca51c7a1f04fdc17c0cf72b0435f5561e7986c33d1988345362acfd23b6ee",
            "document:b003e42fcab5d82008e91468286c719f3c3bdd9392309e8b2e9a7fdfb8be78f6",
            "document:2025766d52f722c9844277d244f670feb882cd70d182789658876ec92a6ca56c",
            "document:e6f6da2aba9a76e9ab7f9cfe5513de206a37137b8cb7d44aa7e06b206cfe68d6",
            "document:9adb9556005ec5d60d2a737581eb0d79d759e80eb49ab73dd1aa0394872838b8",
            "document:123c4c85a2c1a3e5b14fbe89e1e6d4ba71cea721171fc5f826b07e8e5019aacf",
            "document:f83b9b935ff39c2999bcebf4256afad4c688cb5e8f87f7092896064c30c1ac5e",
            "document:72db75a4573a91a92cb6a8167641f3406be43b8d42e11d540b954de9bb852f2e",
            "document:72fc4493a6658a7b52b4161101b2f8451fd3fac7d6f71a0e4d4253422b66e053",
            "document:85966dc1dbfacda8ab5aab13900cae8aee189afc63ceac835109837d0174d7ad",
            "document:21d9f8109505eb6da26f353d9c92bafb61668442aff42548a1118cde88f82b8f",
            "document:271f5e72229089a154f70541262e6251405746db1e138f28b9face027ec6656f",
            "document:4b2e3241c5d889e1ad2f168e12c1631e75bbaefecbb495db8362cbea492f5fa3",
            "document:06e9159ba01258754cc01e4c85df03d065e83fdfb2cd712bd2960ae5489278dc",
            "document:257b7fdf52ebaeeea475366d146991b7aed79c36ee0f9555bb9e7fef34845205");
    private static final GeographicScope WORLD = GeographicScope.world();
    private static final GeographicScope EUROPE = GeographicScope.continent(ContinentCode.EUROPE);
    private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-10-16T00:00:00Z"), ZoneOffset.UTC);
    @TempDir Path directory;

    @Test
    void exactApprovalsAreCanonicalFingerprintBoundAndHistoricalSpecimenRemainsHeld() throws Exception {
        var manifest = ManifestCatalogue.read(CatalogueTestSupport.MANIFEST_DIRECTORY);
        var source = ReviewDecisionSource.read(CatalogueTestSupport.REVIEW_SOURCE);
        ReviewDecisionValidator.validate(manifest, source);
        for (var target : TARGETS) {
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
            assertEquals(target.continent(), GeographyRegistry.defaultRegistry().entry(target.entityId())
                    .orElseThrow().continent().orElseThrow());
            var fingerprints = Map.of(ReviewDecisionSource.TargetType.ENTITY, ReviewTargetFingerprint.entity(entity),
                    ReviewDecisionSource.TargetType.DOCUMENT, ReviewTargetFingerprint.document(document),
                    ReviewDecisionSource.TargetType.IMAGE, ReviewTargetFingerprint.image(image));
            for (var kind : ReviewDecisionSource.TargetType.values()) {
                var review = source.find(ReviewDecisionSource.RecordType.REVIEW, kind, id(target, kind));
                assertEquals(ReviewDecisionSource.Decision.VERIFIED, review.decision());
                assertEquals(fingerprints.get(kind), review.targetFingerprintSha256());
                assertEquals("codex-gpt-6.1", review.reviewer());
                assertFalse(review.decidedAt().isBefore(CLOCK.instant()));
            }
            var activation = source.find(ReviewDecisionSource.RecordType.QUIZ_ACTIVATION,
                    ReviewDecisionSource.TargetType.DOCUMENT, target.documentId());
            assertEquals(ReviewDecisionSource.Decision.ENABLED, activation.decision());
            assertEquals(fingerprints.get(ReviewDecisionSource.TargetType.DOCUMENT), activation.targetFingerprintSha256());
        }
        var held = manifest.documents().stream().filter(d -> d.id().equals(HELD_SOUTH_AFRICA)).findFirst().orElseThrow();
        for (var kind : ReviewDecisionSource.TargetType.values()) {
            String id = switch (kind) {
                case ENTITY -> held.entityId();
                case DOCUMENT -> held.id();
                case IMAGE -> held.id().replace("document:", "image:");
            };
            assertNull(source.find(ReviewDecisionSource.RecordType.REVIEW, kind, id));
        }
        assertNull(source.find(ReviewDecisionSource.RecordType.QUIZ_ACTIVATION,
                ReviewDecisionSource.TargetType.DOCUMENT, HELD_SOUTH_AFRICA));
        assertEquals("ac25eb68de2ba4a09a5060028b6b1aab324c92b1037cfe4ff7d73a615abc50b0", priorSource().checksum(),
                "All prior decision values and attribution must remain unchanged");
    }

    @Test
    void rebuildAddsOnlyFiveApprovedDocumentsAndPreservesThePriorEighteen() throws Exception {
        var before = previousRepository().findQuizEligibleCandidates();
        var current = currentRepository().findQuizEligibleCandidates();
        assertEquals(18, before.size());
        Set<String> approved = TARGETS.stream().map(Target::documentId).collect(Collectors.toSet());
        Set<String> expected = new HashSet<>(before.stream().map(QuizCandidate::documentId).toList());
        expected.addAll(approved);
        assertEquals(expected, current.stream().map(QuizCandidate::documentId).collect(Collectors.toSet()));
        assertEquals(before, current.stream().filter(c -> !approved.contains(c.documentId())).toList());
        assertEquals(12, current.stream().map(QuizCandidate::entityId).distinct().count());
        assertEquals(current.size(), current.stream().map(QuizCandidate::imageSha256).distinct().count());
        assertTrue(current.stream().allMatch(QuizCandidate::usable));
        assertTrue(java.util.Collections.disjoint(expected, BLOCKED));
        var learning = new LearningService(currentRepository());
        assertEquals(expected, learning.findEligibleEntities(WORLD).stream()
                .flatMap(e -> learning.findEligibleDocuments(e.entityId()).stream())
                .map(d -> d.documentId()).collect(Collectors.toSet()));
    }

    @Test
    void approvalStillRequiresEveryDependencyAndRejectsStaleFingerprints() throws Exception {
        var manifest = ManifestCatalogue.read(CatalogueTestSupport.MANIFEST_DIRECTORY);
        var source = ReviewDecisionSource.read(CatalogueTestSupport.REVIEW_SOURCE);
        for (var target : TARGETS) {
            for (var kind : ReviewDecisionSource.TargetType.values()) {
                var review = source.find(ReviewDecisionSource.RecordType.REVIEW, kind, id(target, kind));
                var missing = ReviewDecisionSource.of(source.records().stream().filter(r -> !r.equals(review)).toList());
                var reason = switch (kind) {
                    case ENTITY -> ReviewFailureReason.ENTITY_NOT_VERIFIED;
                    case DOCUMENT -> ReviewFailureReason.DOCUMENT_NOT_VERIFIED;
                    case IMAGE -> ReviewFailureReason.IMAGE_NOT_VERIFIED;
                };
                assertEquals(reason, assertThrows(ReviewValidationException.class,
                        () -> ReviewDecisionValidator.validate(manifest, missing)).reason());
                var stale = source.replacing(new ReviewDecisionSource.DecisionRecord(review.recordType(),
                        kind, review.targetId(), "0".repeat(64), review.decision(), review.reviewer(),
                        review.decidedAt(), review.note()));
                assertEquals(ReviewFailureReason.STALE_TARGET_REVISION, assertThrows(ReviewValidationException.class,
                        () -> ReviewDecisionValidator.validate(manifest, stale)).reason());
            }
        }
    }

    @Test
    void scopedLearningAndRealPreflightKeepSparseContinentsUnavailableAndEuropeStable() throws Exception {
        var repository = currentRepository();
        var learning = new LearningService(repository);
        var generator = new QuizGenerationService(repository, CLOCK);
        var previous = new QuizGenerationService(previousRepository(), CLOCK);
        Map<GeographicScope, List<Integer>> counts = Map.of(
                WORLD, List.of(23, 12), EUROPE, List.of(15, 4),
                GeographicScope.continent(ContinentCode.ASIA), List.of(4, 4),
                GeographicScope.continent(ContinentCode.AFRICA), List.of(2, 2),
                GeographicScope.continent(ContinentCode.NORTH_AMERICA), List.of(1, 1),
                GeographicScope.continent(ContinentCode.SOUTH_AMERICA), List.of(1, 1),
                GeographicScope.continent(ContinentCode.OCEANIA), List.of(0, 0));
        for (var entry : counts.entrySet()) {
            var scope = entry.getKey();
            var issuers = learning.findEligibleEntities(scope);
            assertEquals(entry.getValue().get(1).intValue(), issuers.size());
            var documents = issuers.stream().flatMap(e -> learning.findEligibleDocuments(e.entityId(), scope).stream()).toList();
            assertEquals(entry.getValue().get(0).intValue(), documents.size());
            for (var document : documents) {
                assertFalse(BLOCKED.contains(document.documentId()));
                scope.continentCode().ifPresent(c -> assertEquals(c, GeographyRegistry.defaultRegistry()
                        .entry(document.entityId()).orElseThrow().continent().orElseThrow()));
            }
            for (var mode : List.of(QuizMode.TRAINING, QuizMode.EXAMINATION)) {
                var request = request(scope, mode, mode == QuizMode.TRAINING ? 5 : 10, QuizQuestionType.generatedTypes());
                if (scope.equals(WORLD) || scope.equals(EUROPE)) {
                    var questions = generator.generate(request).questions();
                    assertEquals(request.questionCount(), questions.size());
                    assertEquals(questions, generator.generate(request).questions());
                    if (scope.equals(EUROPE)) assertEquals(previous.generate(request).questions(), questions);
                    for (var q : questions) {
                        assertEquals(4, q.options().stream().map(QuizContent::id).distinct().count());
                        assertEquals(1, q.options().stream().filter(o -> o.id().equals(q.correctAnswerId())).count());
                    }
                } else {
                    var failure = assertThrows(QuizGenerationException.class, () -> generator.generate(request));
                    assertEquals(QuizGenerationFailureReason.INSUFFICIENT_ELIGIBLE_DATA, failure.reason());
                    assertEquals(documents.size(), failure.availableCandidateCount());
                }
            }
        }
        for (var target : TARGETS) {
            var request = new QuizGenerationRequest(1, 0, QuizMode.TRAINING, 1, 4,
                    Set.of(QuizQuestionType.DOCUMENT_TYPE), Set.of(), Set.of(target.entityId()), Set.of(), 33,
                    WORLD, GeographicScopePolicy.forScope(WORLD));
            var question = generator.generate(request).questions().getFirst();
            assertEquals(target.documentId(), question.subject().id());
            assertEquals(target.type().name(), question.correctAnswerId());
        }
        var asia = GeographicScope.continent(ContinentCode.ASIA);
        for (var type : List.of(QuizQuestionType.PASSPORT_TO_COUNTRY, QuizQuestionType.COUNTRY_TO_PASSPORT)) {
            var question = generator.generate(request(asia, QuizMode.TRAINING, 1, Set.of(type))).questions().getFirst();
            assertEquals(4, question.options().stream().map(o -> o instanceof QuizContent.Document d
                    ? d.entityId() : o.id()).distinct().count());
        }
        assertEquals(QuizGenerationFailureReason.INSUFFICIENT_DISTRACTORS,
                assertThrows(QuizGenerationException.class, () -> generator.generate(request(asia, QuizMode.TRAINING,
                        1, Set.of(QuizQuestionType.FIND_ORDINARY_PASSPORT)))).reason());
    }

    private ReviewDecisionSource priorSource() throws Exception {
        Set<String> newIds = TARGETS.stream().flatMap(t -> java.util.stream.Stream.of(
                t.entityId(), t.documentId(), t.imageId())).collect(Collectors.toSet());
        return ReviewDecisionSource.of(baselineReviewSource().records().stream()
                .filter(r -> !newIds.contains(r.targetId())).toList());
    }
    private SQLitePassportRepository currentRepository() throws Exception {
        Path source = directory.resolve("current.tsv");
        Files.write(source, baselineReviewSource().canonicalBytes());
        var provider = new SQLiteConnectionProvider(directory.resolve("current.sqlite"));
        new PassportCatalogueImporter(provider).rebuild(CatalogueTestSupport.MANIFEST_DIRECTORY, source);
        return new SQLitePassportRepository(provider);
    }
    private SQLitePassportRepository previousRepository() throws Exception {
        Path source = directory.resolve("prior.tsv");
        Files.write(source, priorSource().canonicalBytes());
        var provider = new SQLiteConnectionProvider(directory.resolve("prior.sqlite"));
        new PassportCatalogueImporter(provider).rebuild(CatalogueTestSupport.MANIFEST_DIRECTORY, source);
        return new SQLitePassportRepository(provider);
    }
    private static ReviewDecisionSource baselineReviewSource() throws Exception {
        // Keep this historical 18-to-23 expansion independent of later authorized activations.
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
    private static QuizGenerationRequest request(GeographicScope scope, QuizMode mode, int count, Set<QuizQuestionType> types) {
        return new QuizGenerationRequest(1, 0, mode, count, 4, types, Set.of(), Set.of(), Set.of(), 33,
                scope, GeographicScopePolicy.forScope(scope));
    }
}
