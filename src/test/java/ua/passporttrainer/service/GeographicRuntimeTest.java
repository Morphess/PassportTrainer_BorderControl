package ua.passporttrainer.service;

import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import ua.passporttrainer.model.AssessmentState;
import ua.passporttrainer.model.AuthoredQuestionType;
import ua.passporttrainer.model.ContinentCode;
import ua.passporttrainer.model.GeographicScope;
import ua.passporttrainer.model.GeographicScopePolicy;
import ua.passporttrainer.model.PassportDocument;
import ua.passporttrainer.model.PassportImage;
import ua.passporttrainer.model.QuestionApplicability;
import ua.passporttrainer.model.QuestionOption;
import ua.passporttrainer.model.QuestionVersion;
import ua.passporttrainer.model.QuizCandidate;
import ua.passporttrainer.model.QuizQuestionType;
import ua.passporttrainer.repository.PassportRepository;

import static org.junit.jupiter.api.Assertions.*;

class GeographicRuntimeTest {
    @TempDir Path tmp;

    private static final GeographicScope WORLD = GeographicScope.world();
    private static final GeographicScope EUROPE = GeographicScope.continent(ContinentCode.EUROPE);
    private static final GeographicScope ASIA = GeographicScope.continent(ContinentCode.ASIA);
    private static final String UK = "entity:e5df33a6ff5428d861f6692b7451d534939580c1b0cfd7a2f012fa4f1360f3fb";
    private static final String CYPRUS = "entity:45d33ccbc85c541298629b32854de2f927055cea5d0116f0c7167ea81d507f5c";


    @Test
    void europeSelectionAndPublicationAcceptNeutralAndExactEurope() throws Exception {
        var context = AuthoredRuntimeTestSupport.open(tmp);
        var admin = context.adminAssessmentService();
        QuestionVersion neutral = question(context, QuestionApplicability.globalNeutral());
        QuestionVersion european = question(context, QuestionApplicability.continent(ContinentCode.EUROPE));
        String id = admin.createDraftAssessment("Europe", Optional.empty()).assessment().assessmentId();
        admin.configureGeographicScope(id, EUROPE);
        admin.selectQuestion(id, neutral.versionId());
        admin.selectQuestion(id, european.versionId());
        var published = admin.publish(id);
        assertEquals(List.of(neutral.versionId(), european.versionId()), published.questionVersionIds());
        assertEquals(EUROPE, published.geographicScope());
        assertEquals(GeographicScopePolicy.M49_SCOPE_V1, published.scopePolicy());
        assertEquals(AssessmentState.PUBLISHED, admin.findAssessment(id).orElseThrow().state());
    }

    @Test
    void europeRejectsEveryIncompatibleKindAtSelectionWithoutChangingDraft() throws Exception {
        var context = AuthoredRuntimeTestSupport.open(tmp);
        var admin = context.adminAssessmentService();
        String id = admin.createDraftAssessment("Europe selection", Optional.empty()).assessment().assessmentId();
        admin.configureGeographicScope(id, EUROPE);
        for (QuestionApplicability applicability : incompatible()) {
            QuestionVersion question = question(context, applicability);
            assertThrows(AssessmentPublicationException.class,
                    () -> admin.selectQuestion(id, question.versionId()));
            assertTrue(admin.previewDraftDefinition(id).draft().questionVersionIds().isEmpty());
            assertTrue(admin.listVersions(id).isEmpty());
            assertEquals(AssessmentState.DRAFT, admin.findAssessment(id).orElseThrow().state());
        }
    }

    @Test
    void changingScopeRetainsSelectionButPublicationRejectsIncompatibleSnapshotsAtomically() throws Exception {
        var context = AuthoredRuntimeTestSupport.open(tmp);
        var admin = context.adminAssessmentService();
        for (QuestionApplicability applicability : incompatible()) {
            QuestionVersion question = question(context, applicability);
            String id = admin.createDraftAssessment("Changed scope", Optional.empty()).assessment().assessmentId();
            admin.selectQuestion(id, question.versionId());
            var changed = admin.configureGeographicScope(id, EUROPE);
            assertEquals(List.of(question.versionId()), changed.draft().questionVersionIds());
            assertThrows(AssessmentPublicationException.class, () -> admin.publish(id));
            assertTrue(admin.listVersions(id).isEmpty());
            assertEquals(AssessmentState.DRAFT, admin.findAssessment(id).orElseThrow().state());
            assertEquals(List.of(question.versionId()),
                    admin.previewDraftDefinition(id).draft().questionVersionIds());
        }
    }

    @Test
    void legacyWorldPublishesUnclassifiedQuestionWithLegacyPolicy() throws Exception {
        var context = AuthoredRuntimeTestSupport.open(tmp);
        QuestionVersion question = AuthoredRuntimeTestSupport.question(context, "Legacy theory",
                AuthoredQuestionType.THEORETICAL, Optional.empty(), Optional.empty());
        var version = AuthoredRuntimeTestSupport.publish(context, List.of(question));
        assertEquals(WORLD, version.geographicScope());
        assertEquals(GeographicScopePolicy.LEGACY_WORLD_V1, version.scopePolicy());
        assertEquals(List.of(question.versionId()), version.questionVersionIds());
        assertEquals(QuestionApplicability.unclassified(),
                context.adminAssessmentService().findQuestionVersion(question.versionId()).orElseThrow().applicability());
    }

    @Test
    void nextDraftInheritsScopeAndLaterPublicationCannotRewriteHistoricalScope() throws Exception {
        var context = AuthoredRuntimeTestSupport.open(tmp);
        var admin = context.adminAssessmentService();
        QuestionVersion neutral = question(context, QuestionApplicability.globalNeutral());
        String id = admin.createDraftAssessment("Scope history", Optional.empty()).assessment().assessmentId();
        admin.configureGeographicScope(id, EUROPE);
        admin.selectQuestion(id, neutral.versionId());
        var first = admin.publish(id);
        var next = admin.createNextDraft(id);
        assertEquals(EUROPE, next.draft().geographicScope());
        assertEquals(first.scopePolicy(), next.draft().scopePolicy());
        assertEquals(first.questionVersionIds(), next.draft().questionVersionIds());
        assertEquals(first.versionNumber() + 1, next.draft().versionNumber());
        admin.configureGeographicScope(id, ASIA);
        assertEquals(first, admin.findVersion(first.versionId()).orElseThrow());
        var second = admin.publish(id);
        assertEquals(ASIA, second.geographicScope());
        assertNotEquals(first.versionId(), second.versionId());
        assertEquals(first, admin.findVersion(first.versionId()).orElseThrow());
        assertEquals(List.of(first, second), admin.listVersions(id));
        assertEquals(ASIA, admin.createNextDraft(id).draft().geographicScope());
    }

    @Test
    void selectableQuestionsAreFilteredByImmutableApplicability() throws Exception {
        var context = AuthoredRuntimeTestSupport.open(tmp);
        var admin = context.adminAssessmentService();
        QuestionVersion neutral = question(context, QuestionApplicability.globalNeutral());
        QuestionVersion european = question(context, QuestionApplicability.continent(ContinentCode.EUROPE));
        QuestionVersion asian = question(context, QuestionApplicability.continent(ContinentCode.ASIA));
        QuestionVersion legacy = question(context, QuestionApplicability.unclassified());
        QuestionVersion worldOnly = question(context, QuestionApplicability.worldOnly());
        assertEquals(Set.of(neutral.versionId(), european.versionId()),
                ids(admin.listSelectableQuestionVersions(EUROPE)));
        assertEquals(Set.of(neutral.versionId(), asian.versionId()),
                ids(admin.listSelectableQuestionVersions(ASIA)));
        assertEquals(Set.of(neutral.versionId(), european.versionId(), asian.versionId(),
                legacy.versionId(), worldOnly.versionId()), ids(admin.listSelectableQuestionVersions(WORLD)));
    }

    @Test
    void trainingRejectsCountryOutsideOuterScopeButAllowsReviewedCountryInside() {
        TrainingConfigurationFactory factory = new TrainingConfigurationFactory();
        assertThrows(QuestionSetProvisionException.class, () -> factory.create(5,
                Set.of(QuizQuestionType.PASSPORT_TO_COUNTRY), Optional.of(CYPRUS), EUROPE));
        var regional = factory.create(5,
                Set.of(QuizQuestionType.PASSPORT_TO_COUNTRY), Optional.of(UK), EUROPE);
        var regionalDefinition = (ua.passporttrainer.model.GeneratedExecutionDefinition) regional.executionDefinition();
        assertEquals(EUROPE, regionalDefinition.geographicScope());
        assertEquals(Set.of(UK), regionalDefinition.configuration().entityIds());
        var global = factory.create(5,
                Set.of(QuizQuestionType.PASSPORT_TO_COUNTRY), Optional.of(CYPRUS), WORLD);
        var globalDefinition = (ua.passporttrainer.model.GeneratedExecutionDefinition) global.executionDefinition();
        assertEquals(WORLD, globalDefinition.geographicScope());
        assertEquals(Set.of(CYPRUS), globalDefinition.configuration().entityIds());
    }

    @Test
    void learningEmptyPoolDoesNotInventCountriesOrDocumentsInAnyScope() {
        PassportRepository repository = new PassportRepository() {
            @Override public List<ua.passporttrainer.model.LearningImage> findLearningImages() { return List.of(); }
            @Override public Optional<PassportDocument> findById(String id) { return Optional.empty(); }
            @Override public List<PassportDocument> findByCountryId(String id) { return List.of(); }
            @Override public List<PassportImage> findImagesByDocumentId(String id) { return List.of(); }
            @Override public List<QuizCandidate> findQuizEligibleCandidates() { return List.of(); }
        };
        LearningService learning = new LearningService(repository);
        for (GeographicScope scope : List.of(WORLD, EUROPE, ASIA)) {
            assertTrue(learning.findEligibleEntities(scope).isEmpty());
            assertTrue(learning.findEligibleDocuments(UK, scope).isEmpty());
            assertTrue(learning.findEligibleDocuments(CYPRUS, scope).isEmpty());
        }
    }

    private static List<QuestionApplicability> incompatible() {
        return List.of(QuestionApplicability.unclassified(), QuestionApplicability.worldOnly(),
                QuestionApplicability.continent(ContinentCode.ASIA));
    }

    private static Set<String> ids(List<QuestionVersion> versions) {
        return versions.stream().map(QuestionVersion::versionId).collect(java.util.stream.Collectors.toSet());
    }

    private static QuestionVersion question(ua.passporttrainer.database.ApplicationDatabaseContext context,
                                            QuestionApplicability applicability) {
        var question = context.adminQuestionService().createDraftQuestion(new QuestionVersionInput(
                AuthoredQuestionType.THEORETICAL, "Geographic theory", Optional.empty(), Optional.empty(),
                Optional.empty(), List.of(
                        new QuestionOption("a", 0, "Alpha", true, Optional.empty()),
                        new QuestionOption("b", 1, "Beta", false, Optional.empty()),
                        new QuestionOption("c", 2, "Gamma", false, Optional.empty()),
                        new QuestionOption("d", 3, "Delta", false, Optional.empty())),
                Optional.empty(), applicability));
        context.adminQuestionService().activateQuestion(question.questionId());
        return context.adminQuestionService().listQuestionVersions(question.questionId()).getLast();
    }
}
