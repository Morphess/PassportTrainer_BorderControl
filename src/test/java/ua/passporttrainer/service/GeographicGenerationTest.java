package ua.passporttrainer.service;

import java.nio.file.Path;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import ua.passporttrainer.image.FileSystemPassportImageLocator;
import ua.passporttrainer.geography.GeographyException;
import ua.passporttrainer.geography.GeographyRegistry;
import ua.passporttrainer.model.*;
import ua.passporttrainer.repository.PassportRepository;

import static org.junit.jupiter.api.Assertions.*;

class GeographicGenerationTest {
    @TempDir Path directory;
    private static final GeographicScope WORLD = GeographicScope.world();
    private static final GeographicScope EUROPE = GeographicScope.continent(ContinentCode.EUROPE);
    private static final GeographicScope ASIA = GeographicScope.continent(ContinentCode.ASIA);
    private static final Clock CLOCK = Clock.fixed(Instant.parse("2030-01-01T00:00:00Z"), ZoneOffset.UTC);
    private static final GeographyRegistry REGISTRY = GeographyRegistry.defaultRegistry();
    private static final List<String> ISSUERS = List.of(
            "entity:e5df33a6ff5428d861f6692b7451d534939580c1b0cfd7a2f012fa4f1360f3fb",
            "entity:ef58fbe0cd7b430b45b086d57c8e5b5077001d18a1eba03c44a3516dc7c87b11",
            "entity:54f1a55318470addcbd58ef2825e7916ede3822527b1d1671e15e40e1757cb58",
            "entity:25acedd446acf5ecc9e6f8fd73c0e14abb592f8422f2b17427b95101fc2c0093",
            "entity:45d33ccbc85c541298629b32854de2f927055cea5d0116f0c7167ea81d507f5c",
            "entity:c7a7f758758bd282fb438a5d059977de1a15c9025a4810dfb32612097edfcbb9",
            "entity:7daa8fb4d7a19330e8baf9e935aa1be537565a3f98498751e737261fbfdfad30",
            "entity:fd8caf869907f7098c2b8af554e285c38932ce262fcf56c17fefd08071bf8149");

    @Test
    void everyGeneratedStrategyKeepsCorrectCandidatesAndDistractorsInsideCanonicalEurope() {
        var provider = generated(new Pool(pool()));
        for (QuizQuestionType type : QuizQuestionType.generatedTypes()) {
            var request = request(EUROPE, 4, Set.of(type), Set.of(), 77);
            QuestionSet first = provider.provide(request);
            assertEquals(first, provider.provide(request));
            assertEquals(EUROPE, first.executionDescriptor().geographicScope());
            assertEquals(GeographicScopePolicy.M49_SCOPE_V1, first.executionDescriptor().scopePolicy());
            assertEquals(4, first.questions().size());
            assertEuropean(first);
        }
    }

    @Test
    void emptyAndInsufficientContinentsAndCountryIntersectionsNeverWidenOrReduceCount() {
        var provider = generated(new Pool(pool()));
        assertThrows(QuizGenerationException.class, () -> provider.provide(request(
                GeographicScope.continent(ContinentCode.AFRICA), 1,
                Set.of(QuizQuestionType.DOCUMENT_TYPE), Set.of(), 3)));
        assertThrows(QuizGenerationException.class, () -> provider.provide(request(
                EUROPE, 17, Set.of(QuizQuestionType.DOCUMENT_TYPE), Set.of(), 3)));
        assertThrows(QuizGenerationException.class, () -> provider.provide(request(
                EUROPE, 1, Set.of(QuizQuestionType.DOCUMENT_TYPE), Set.of(ISSUERS.get(4)), 3)));
        var refinement = new TrainingConfigurationFactory().create(2,
                Set.of(QuizQuestionType.DOCUMENT_TYPE), Optional.of(ISSUERS.getFirst()), EUROPE);
        var refined = provider.provide(new QuestionSetRequest(1, 0, QuizMode.TRAINING, 3,
                refinement.executionDefinition()));
        for (var question : refined.questions()) {
            assertEquals(ISSUERS.getFirst(), ((QuizContent.Document) question.subject()).entityId());
        }
    }

    @Test
    void unknownEligibleIssuerBlocksContinentalProvisioningButDoesNotChangeLegacyWorld() {
        var unknown = candidate("entity:unreviewed", 100, DocumentType.NATIONAL_ID);
        var provider = generated(new Pool(List.of(unknown)));
        var failure = assertThrows(QuizGenerationException.class, () -> provider.provide(request(
                EUROPE, 1, Set.of(QuizQuestionType.DOCUMENT_TYPE), Set.of(), 3)));
        assertInstanceOf(GeographyException.class, failure.getCause());
        var world = provider.provide(request(WORLD, 1, Set.of(QuizQuestionType.DOCUMENT_TYPE), Set.of(), 3));
        assertEquals("entity:unreviewed", ((QuizContent.Document) world.questions().getFirst().subject()).entityId());
        assertEquals(GeographicScopePolicy.LEGACY_WORLD_V1, world.executionDescriptor().scopePolicy());
    }

    @Test
    void learningUsesTheSameCanonicalMembershipInsteadOfLegacyAlternateMembership() {
        var learning = new LearningService(new Pool(pool()));
        assertEquals(4, learning.findEligibleEntities(EUROPE).size());
        for (String issuer : ISSUERS.subList(0, 4)) {
            assertEquals(4, learning.findEligibleDocuments(issuer, EUROPE).size());
        }
        for (String issuer : ISSUERS.subList(4, 8)) {
            assertTrue(learning.findEligibleDocuments(issuer, EUROPE).isEmpty());
            assertEquals(4, learning.findEligibleDocuments(issuer, ASIA).size());
        }
        assertEquals(8, learning.findEligibleEntities(WORLD).size());
    }

    @Test
    void hybridPublicationAndRuntimeShareExactScopeAndFailAsAWholeAfterPoolDepletion() throws Exception {
        var repository = new Pool(pool());
        var generated = generated(repository);
        var context = AuthoredRuntimeTestSupport.open(directory, GeneratedComponentPreflight.using(generated));
        var question = classified(context, QuestionApplicability.continent(ContinentCode.EUROPE));
        var admin = context.adminAssessmentService();
        String id = admin.createDraftAssessment("Regional Hybrid", Optional.empty()).assessment().assessmentId();
        admin.configureGeographicScope(id, EUROPE);
        admin.selectQuestion(id, question.versionId());
        admin.configureGeneratedComponent(id, Optional.of(GeneratedComponentDefinition.global(4)));
        var version = admin.publish(id);
        var authored = new AuthoredQuestionSetProvider(context.publishedAssessmentQueryService(),
                context.mediaRepository(), context.managedMediaResolver(), new FileSystemPassportImageLocator(directory));
        var hybrid = new HybridQuestionSetProvider(context.publishedAssessmentQueryService(), authored, generated);
        var request = new QuestionSetRequest(1, 0, QuizMode.EXAMINATION, 99, version.executionDefinition());
        var first = hybrid.provide(request);
        assertEquals(first, hybrid.provide(request));
        assertEquals(5, first.questions().size());
        assertEquals(AssessmentSource.HYBRID, first.executionDescriptor().source());
        assertEquals(EUROPE, first.executionDescriptor().geographicScope());
        assertEquals(Set.of(question.versionId()), Set.copyOf(first.executionDescriptor().questionVersionMapping().values()));
        assertEuropean(first);
        assertEquals(1, context.adminQuestionService().listQuestions().size());
        repository.candidates = pool().subList(16, 32);
        var failure = assertThrows(QuestionSetProvisionException.class, () -> hybrid.provide(request));
        assertEquals(QuestionSetProvisionException.Reason.GENERATED_COMPONENT_FAILED, failure.reason());
        assertEquals(version, admin.findVersion(version.versionId()).orElseThrow());
    }

    @Test
    void regionalHybridPublicationRejectsInsufficientPoolAndRetainsItsDraft() throws Exception {
        var generated = generated(new Pool(pool().subList(16, 32)));
        var context = AuthoredRuntimeTestSupport.open(directory, GeneratedComponentPreflight.using(generated));
        var question = classified(context, QuestionApplicability.globalNeutral());
        var admin = context.adminAssessmentService();
        String id = admin.createDraftAssessment("Unavailable Europe", Optional.empty()).assessment().assessmentId();
        admin.configureGeographicScope(id, EUROPE);
        admin.selectQuestion(id, question.versionId());
        admin.configureGeneratedComponent(id, Optional.of(GeneratedComponentDefinition.global(4)));
        assertThrows(AssessmentPublicationException.class, () -> admin.publish(id));
        assertTrue(admin.listVersions(id).isEmpty());
        assertEquals(List.of(question.versionId()), admin.previewDraftDefinition(id).draft().questionVersionIds());
    }

    @Test
    void scopedPublishedQueriesDoNotReinterpretWorldMembershipAndMapAvailabilityUsesRealCapacity() throws Exception {
        var repository = new Pool(pool());
        var generated = generated(repository);
        var context = AuthoredRuntimeTestSupport.open(directory, GeneratedComponentPreflight.using(generated));
        var question = classified(context, QuestionApplicability.globalNeutral());
        var admin = context.adminAssessmentService();
        var world = AuthoredRuntimeTestSupport.publish(context, List.of(question));
        String id = admin.createDraftAssessment("Europe authored", Optional.empty()).assessment().assessmentId();
        admin.configureGeographicScope(id, EUROPE);
        admin.selectQuestion(id, question.versionId());
        var europe = admin.publish(id);
        var query = context.publishedAssessmentQueryService();
        assertEquals(Set.of(world.versionId(), europe.versionId()), query.listLaunchableAssessments(WORLD).stream()
                .map(AssessmentVersion::versionId).collect(java.util.stream.Collectors.toSet()));
        assertEquals(List.of(europe), query.listLaunchableAssessments(EUROPE));
        assertTrue(query.listLaunchableAssessments(ASIA).isEmpty());
        admin.createNextDraft(id);
        admin.configureGeographicScope(id, ASIA);
        assertEquals(List.of(europe), query.listLaunchableAssessments(EUROPE));
        assertEquals(europe, query.resolveHistoricalVersion(id, europe.versionId()));
        var authored = new AuthoredQuestionSetProvider(query, context.mediaRepository(),
                context.managedMediaResolver(), new FileSystemPassportImageLocator(directory));
        var availability = new ScopeAvailabilityService(new LearningService(repository, REGISTRY),
                REGISTRY, generated, query, new TrainingConfigurationFactory(),
                new AuthoredAssessmentSelectionService(query, configuration -> authored.provide(
                        new QuestionSetRequest(1, 0, configuration.mode(), 0, configuration.executionDefinition()))));
        var full = availability.findAvailability(EUROPE);
        assertEquals(4, full.eligibleIssuerCount());
        assertEquals(16, full.eligibleDocumentCount());
        assertTrue(full.training().available());
        assertTrue(full.generatedExamination().available());
        repository.candidates = List.of(pool().getFirst());
        var tiny = availability.findAvailability(EUROPE);
        assertTrue(tiny.learningAvailable());
        assertFalse(tiny.training().available());
        assertFalse(tiny.generatedExamination().available());
        assertEquals(1, tiny.launchablePublicationCount());
        assertTrue(tiny.trainingAvailable());
        assertTrue(tiny.examinationAvailable());
    }

    private static QuestionVersion classified(ua.passporttrainer.database.ApplicationDatabaseContext context,
                                               QuestionApplicability applicability) {
        var question = context.adminQuestionService().createDraftQuestion(new QuestionVersionInput(
                AuthoredQuestionType.THEORETICAL, "Regional authored prompt", Optional.empty(), Optional.empty(),
                Optional.empty(), List.of(new QuestionOption("a", 0, "Alpha", true, Optional.empty()),
                new QuestionOption("b", 1, "Beta", false, Optional.empty())), Optional.empty(), applicability));
        context.adminQuestionService().activateQuestion(question.questionId());
        return context.adminQuestionService().listQuestionVersions(question.questionId()).getFirst();
    }

    private static GeneratedQuestionSetProvider generated(Pool repository) {
        return new GeneratedQuestionSetProvider(new QuizGenerationService(repository, CLOCK));
    }
    private static QuestionSetRequest request(GeographicScope scope, int count, Set<QuizQuestionType> types,
                                             Set<String> entities, long seed) {
        var configuration = new QuizSessionConfiguration(QuizMode.EXAMINATION, count, 4, types,
                Set.of(), entities, Set.of());
        return new QuestionSetRequest(1, 0, QuizMode.EXAMINATION, seed,
                new GeneratedExecutionDefinition(configuration, scope, GeographicScopePolicy.forScope(scope)));
    }
    private static void assertEuropean(QuestionSet set) {
        for (var question : set.questions()) {
            assertEuropean(question.subject());
            question.options().forEach(GeographicGenerationTest::assertEuropean);
        }
    }
    private static void assertEuropean(QuizContent content) {
        String entity = switch (content) {
            case QuizContent.Document document -> document.entityId();
            case QuizContent.Country country -> country.id();
            default -> null;
        };
        if (entity != null) assertTrue(REGISTRY.entityIds(ContinentCode.EUROPE).contains(entity), entity);
    }
    private static List<QuizCandidate> pool() {
        List<QuizCandidate> candidates = new ArrayList<>();
        for (String issuer : ISSUERS) {
            for (DocumentType type : List.of(DocumentType.ORDINARY_PASSPORT, DocumentType.DIPLOMATIC_PASSPORT,
                    DocumentType.SERVICE_PASSPORT, DocumentType.NATIONAL_ID)) {
                candidates.add(candidate(issuer, candidates.size() + 1, type));
            }
        }
        return List.copyOf(candidates);
    }
    private static QuizCandidate candidate(String issuer, int number, DocumentType type) {
        String document = "document:" + number;
        String image = "image:" + number;
        return new QuizCandidate(document, issuer, "Issuer " + issuer, Set.of("continent:africa"), type,
                "Document " + number, image, "fixtures/" + number + ".png", "%064x".formatted(number),
                ReviewStatus.VERIFIED, ReviewStatus.VERIFIED, ReviewStatus.VERIFIED, true, document, image);
    }
    private static final class Pool implements PassportRepository {
        private List<QuizCandidate> candidates;
        private Pool(List<QuizCandidate> candidates) { this.candidates = candidates; }
        @Override public List<QuizCandidate> findQuizEligibleCandidates() { return candidates; }
        @Override public List<LearningImage> findLearningImages() {
            return candidates.stream().map(c -> new LearningImage(c.entityId(), c.entityDisplayName(),
                    c.documentId(), c.imageId(), c.imageRelativePath(), c.documentType(), c.documentTitle(), "",
                    c.entityReviewStatus(), c.documentReviewStatus(), c.imageReviewStatus(), c.quizEligible(),
                    c.canonicalDocumentId(), c.canonicalImageId())).toList();
        }
        @Override public Optional<PassportDocument> findById(String id) { return Optional.empty(); }
        @Override public List<PassportDocument> findByCountryId(String id) { return List.of(); }
        @Override public List<PassportImage> findImagesByDocumentId(String id) { return List.of(); }
    }
}
