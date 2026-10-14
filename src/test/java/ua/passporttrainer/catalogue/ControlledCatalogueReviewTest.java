package ua.passporttrainer.catalogue;

import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.ResultSetMetaData;
import java.sql.Statement;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import ua.passporttrainer.CatalogueTestSupport;
import ua.passporttrainer.database.SQLiteConnectionProvider;
import ua.passporttrainer.manifest.ManifestCatalogue;
import ua.passporttrainer.model.ContinentCode;
import ua.passporttrainer.model.DocumentType;
import ua.passporttrainer.model.GeographicScope;
import ua.passporttrainer.model.GeographicScopePolicy;
import ua.passporttrainer.model.QuizCandidate;
import ua.passporttrainer.model.QuizContent;
import ua.passporttrainer.model.QuizGenerationRequest;
import ua.passporttrainer.model.QuizMode;
import ua.passporttrainer.model.QuizQuestion;
import ua.passporttrainer.model.QuizQuestionType;
import ua.passporttrainer.repository.sqlite.SQLitePassportRepository;
import ua.passporttrainer.service.LearningService;
import ua.passporttrainer.service.QuizGenerationService;

import static org.junit.jupiter.api.Assertions.*;

class ControlledCatalogueReviewTest {
    private static final String GERMAN_SERVICE =
            "document:2a3b81c00ac88e6ae4c88de499ea4634df1d1d1f9b01f9d2bb8046fa4fa3e130";
    private static final String IRISH_DIPLOMATIC =
            "document:68491e4206ba99d34e64052a2444f29faa105afc84246067c5ad942b7be45e3c";
    private static final String FRENCH_ID =
            "document:ac503401df0b323e5564b4df1b2c145424ceafe66f3467d28bbea3b60f572181";
    private static final String IRISH_CARD =
            "document:e09ca51c7a1f04fdc17c0cf72b0435f5561e7986c33d1988345362acfd23b6ee";
    private static final Set<String> APPROVED = Set.of(GERMAN_SERVICE, IRISH_DIPLOMATIC, FRENCH_ID);
    private static final Set<String> TARGETS = Set.of(GERMAN_SERVICE, IRISH_DIPLOMATIC, FRENCH_ID, IRISH_CARD);
    private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-10-14T12:00:00Z"), ZoneOffset.UTC);

    @TempDir Path temporaryDirectory;

    @Test
    void reviewedRebuildAddsOnlyThreeTargetsAndPreservesAllPriorCatalogueIdentities() throws Exception {
        ReviewDecisionSource current = ReviewDecisionSource.read(CatalogueTestSupport.REVIEW_SOURCE);
        ReviewDecisionSource prior = ReviewDecisionSource.of(current.records().stream()
                .filter(record -> !isTarget(record.targetId())).toList());
        Path priorSource = temporaryDirectory.resolve("prior-review.tsv");
        Files.write(priorSource, prior.canonicalBytes());
        SQLiteConnectionProvider before = new SQLiteConnectionProvider(temporaryDirectory.resolve("before.sqlite"));
        new PassportCatalogueImporter(before).rebuild(CatalogueTestSupport.MANIFEST_DIRECTORY, priorSource);
        SQLiteConnectionProvider after = CatalogueTestSupport.importCatalogue(temporaryDirectory.resolve("after.sqlite"));

        Set<String> previousIds = ids(new SQLitePassportRepository(before));
        assertEquals(12, previousIds.size());
        Set<String> expected = new HashSet<>(previousIds);
        expected.addAll(APPROVED);
        assertEquals(expected, ids(new SQLitePassportRepository(after)));
        assertFalse(expected.contains(IRISH_CARD));
        for (String table : List.of("entities", "continents", "entity_continents", "entity_source_names", "aliases")) {
            assertEquals(snapshot(before, table, Set.of()), snapshot(after, table, Set.of()), table);
        }
        assertEquals(snapshot(before, "documents", Set.of()).stream()
                        .filter(row -> !isTarget(row.get("id"))).toList(),
                snapshot(after, "documents", Set.of()).stream()
                        .filter(row -> !isTarget(row.get("id"))).toList());
        assertEquals(snapshot(before, "passport_images", Set.of()).stream()
                        .filter(row -> !isTarget(row.get("id"))).toList(),
                snapshot(after, "passport_images", Set.of()).stream()
                        .filter(row -> !isTarget(row.get("id"))).toList());
        assertEquals(snapshot(before, "documents", Set.of("review_status", "quiz_eligible")),
                snapshot(after, "documents", Set.of("review_status", "quiz_eligible")));
        assertEquals(snapshot(before, "passport_images", Set.of("review_status")),
                snapshot(after, "passport_images", Set.of("review_status")));

        LearningService learning = new LearningService(new SQLitePassportRepository(after));
        Set<String> learned = learning.findEligibleEntities(GeographicScope.continent(ContinentCode.EUROPE)).stream()
                .flatMap(entity -> learning.findEligibleDocuments(entity.entityId(),
                        GeographicScope.continent(ContinentCode.EUROPE)).stream())
                .map(document -> document.documentId()).collect(Collectors.toSet());
        assertEquals(expected, learned);
    }

    @Test
    void conflictCannotActivateAndMissingImageApprovalOrStaleFingerprintFailsClosed() throws Exception {
        var catalogue = ManifestCatalogue.read(CatalogueTestSupport.MANIFEST_DIRECTORY);
        var source = ReviewDecisionSource.read(CatalogueTestSupport.REVIEW_SOURCE);
        var conflict = catalogue.documents().stream().filter(d -> d.id().equals(IRISH_CARD)).findFirst().orElseThrow();
        var attempted = source.replacing(new ReviewDecisionSource.DecisionRecord(
                ReviewDecisionSource.RecordType.QUIZ_ACTIVATION, ReviewDecisionSource.TargetType.DOCUMENT,
                IRISH_CARD, ReviewTargetFingerprint.document(conflict), ReviewDecisionSource.Decision.ENABLED,
                "test-reviewer", CLOCK.instant(), "Attempt must be rejected"));
        assertEquals(ReviewFailureReason.DOCUMENT_NOT_VERIFIED,
                assertThrows(ReviewValidationException.class,
                        () -> ReviewDecisionValidator.validate(catalogue, attempted)).reason());

        var imageReview = source.records().stream().filter(r -> r.targetType() == ReviewDecisionSource.TargetType.IMAGE
                && r.targetId().equals(GERMAN_SERVICE.replace("document:", "image:"))).findFirst().orElseThrow();
        var missingApproval = ReviewDecisionSource.of(source.records().stream().filter(r -> r != imageReview).toList());
        assertEquals(ReviewFailureReason.IMAGE_NOT_VERIFIED,
                assertThrows(ReviewValidationException.class,
                        () -> ReviewDecisionValidator.validate(catalogue, missingApproval)).reason());
        var stale = source.replacing(new ReviewDecisionSource.DecisionRecord(imageReview.recordType(),
                imageReview.targetType(), imageReview.targetId(), "0".repeat(64), imageReview.decision(),
                imageReview.reviewer(), imageReview.decidedAt(), imageReview.note()));
        assertEquals(ReviewFailureReason.STALE_TARGET_REVISION,
                assertThrows(ReviewValidationException.class,
                        () -> ReviewDecisionValidator.validate(catalogue, stale)).reason());
    }

    @Test
    void newlyReviewedImagesParticipateInGeneratedStrategiesWithoutAmbiguousAnswers() throws Exception {
        var repository = new SQLitePassportRepository(
                CatalogueTestSupport.importCatalogue(temporaryDirectory.resolve("generated.sqlite")));
        var generator = new QuizGenerationService(repository, CLOCK);
        for (QuizQuestionType type : QuizQuestionType.generatedTypes()) {
            Set<String> reached = new HashSet<>();
            for (long seed = 0; seed < 100; seed++) {
                var request = new QuizGenerationRequest(1, 0, QuizMode.TRAINING, 1, 4,
                        Set.of(type), Set.of(), Set.of(), Set.of(), seed,
                        GeographicScope.continent(ContinentCode.EUROPE), GeographicScopePolicy.M49_SCOPE_V1);
                var generated = generator.generate(request);
                assertEquals(generated.questions(), generator.generate(request).questions());
                QuizQuestion question = generated.questions().getFirst();
                QuizContent.Document correct = question.subject() instanceof QuizContent.Document document
                        ? document : question.options().stream().filter(o -> o.id().equals(question.correctAnswerId()))
                                .filter(QuizContent.Document.class::isInstance).map(QuizContent.Document.class::cast)
                                .findFirst().orElseThrow();
                if (type == QuizQuestionType.PASSPORT_TO_COUNTRY) {
                    assertEquals(correct.entityId(), question.correctAnswerId());
                } else if (type == QuizQuestionType.COUNTRY_TO_PASSPORT) {
                    assertEquals(1, question.options().stream().map(QuizContent.Document.class::cast)
                            .filter(d -> d.entityId().equals(correct.entityId())).count());
                } else if (type == QuizQuestionType.DOCUMENT_TYPE) {
                    assertEquals(correct.documentType().name(), question.correctAnswerId());
                } else {
                    assertEquals(DocumentType.ORDINARY_PASSPORT, correct.documentType());
                    assertEquals(1, question.options().stream().map(QuizContent.Document.class::cast)
                            .filter(d -> d.documentType() == DocumentType.ORDINARY_PASSPORT).count());
                }
                for (QuizContent option : question.options()) {
                    if (option instanceof QuizContent.Document d) {
                        assertNotEquals(IRISH_CARD, d.id());
                        if (APPROVED.contains(d.id())) reached.add(d.id());
                    }
                }
                assertNotEquals(IRISH_CARD, correct.id());
                if (type != QuizQuestionType.FIND_ORDINARY_PASSPORT && APPROVED.contains(correct.id())) {
                    reached.add(correct.id());
                }
            }
            assertTrue(reached.containsAll(APPROVED), type.name());
        }
    }

    private static boolean isTarget(String id) {
        return TARGETS.contains(id.replace("image:", "document:"));
    }

    private static Set<String> ids(SQLitePassportRepository repository) {
        return repository.findQuizEligibleCandidates().stream().map(QuizCandidate::documentId)
                .collect(Collectors.toSet());
    }

    private static List<Map<String, String>> snapshot(SQLiteConnectionProvider provider, String table,
            Set<String> omitted) throws Exception {
        List<Map<String, String>> rows = new ArrayList<>();
        try (Connection connection = provider.getConnection(); Statement statement = connection.createStatement();
                ResultSet result = statement.executeQuery("SELECT * FROM " + table)) {
            ResultSetMetaData columns = result.getMetaData();
            while (result.next()) {
                Map<String, String> row = new LinkedHashMap<>();
                for (int column = 1; column <= columns.getColumnCount(); column++) {
                    if (!omitted.contains(columns.getColumnName(column))) {
                        row.put(columns.getColumnName(column), result.getString(column));
                    }
                }
                rows.add(row);
            }
        }
        rows.sort(java.util.Comparator.comparing(Map::toString));
        return rows;
    }
}
