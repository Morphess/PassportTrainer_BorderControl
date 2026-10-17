package ua.passporttrainer.service;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.OptionalLong;
import java.util.ResourceBundle;
import java.util.Set;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import ua.passporttrainer.CatalogueTestSupport;
import ua.passporttrainer.catalogue.CatalogueApplicationContext;
import ua.passporttrainer.database.ApplicationDatabaseContext;
import ua.passporttrainer.image.FileSystemPassportImageLocator;
import ua.passporttrainer.model.AssessmentDefinition;
import ua.passporttrainer.model.AssessmentOrderingPolicy;
import ua.passporttrainer.model.AssessmentSource;
import ua.passporttrainer.model.AssessmentState;
import ua.passporttrainer.model.AssessmentVersion;
import ua.passporttrainer.model.AuthoredQuestionType;
import ua.passporttrainer.model.GeneratedExecutionDefinition;
import ua.passporttrainer.model.MediaReferenceType;
import ua.passporttrainer.model.PublishedAssessmentExecutionDefinition;
import ua.passporttrainer.model.QuestionSet;
import ua.passporttrainer.model.QuestionSetRequest;
import ua.passporttrainer.model.QuestionVersion;
import ua.passporttrainer.model.QuizContent;
import ua.passporttrainer.model.QuizExecutionConfiguration;
import ua.passporttrainer.model.QuizGenerationRequest;
import ua.passporttrainer.model.QuizMode;
import ua.passporttrainer.model.QuizQuestion;
import ua.passporttrainer.model.QuizQuestionType;
import ua.passporttrainer.model.QuizSessionLifecycle;
import ua.passporttrainer.model.QuizSessionConfiguration;
import ua.passporttrainer.presentation.QuestionLayoutKind;
import ua.passporttrainer.presentation.QuestionPresentationMapper;
import ua.passporttrainer.repository.QuestionVersionRepository;

import static org.junit.jupiter.api.Assertions.*;
import static ua.passporttrainer.service.QuestionSetProvisionException.Reason.*;

class AuthoredRuntimeFoundationTest {
    @TempDir Path directory;

    @Test
    void publicationRemainsLaunchableDuringNextDraftAndLatestReplacesItWithoutChangingHistory() throws Exception {
        var context = AuthoredRuntimeTestSupport.open(directory);
        var query = context.publishedAssessmentQueryService();
        var questions = AuthoredRuntimeTestSupport.questions(context, 2);
        String draftOnly = context.adminAssessmentService().createDraftAssessment(
                "Draft only", Optional.empty()).assessment().assessmentId();
        assertFailure(NO_PUBLISHED_VERSION, () -> query.resolveLatestLaunchableVersion(draftOnly));
        assertEquals(List.of(), query.listLaunchableAssessments());
        var first = AuthoredRuntimeTestSupport.publish(context, questions);
        assertEquals(List.of(first), query.listLaunchableAssessments());
        context.adminAssessmentService().createNextDraft(first.assessmentId());
        context.adminAssessmentService().updateDraftMetadata(first.assessmentId(), "Unpublished title", Optional.empty());
        assertEquals(AssessmentState.DRAFT, context.assessmentRepository().findById(first.assessmentId()).orElseThrow().state());
        assertEquals(first, query.resolveLatestLaunchableVersion(first.assessmentId()));
        assertEquals(first, query.resolveLaunchableVersion(first.assessmentId(), first.versionId()));
        assertEquals(List.of(first), query.listLaunchableAssessments());
        var second = context.adminAssessmentService().publish(first.assessmentId());
        assertEquals(second, query.resolveLatestLaunchableVersion(first.assessmentId()));
        assertEquals(first, query.resolveHistoricalVersion(first.assessmentId(), first.versionId()));
        assertFailure(VERSION_MISMATCH, () -> query.resolveLaunchableVersion(first.assessmentId(), first.versionId()));
        assertFailure(VERSION_MISMATCH, () -> query.resolveHistoricalVersion(draftOnly, second.versionId()));
        context.adminAssessmentService().archiveAssessment(first.assessmentId());
        assertEquals(List.of(), query.listLaunchableAssessments());
        assertFailure(ASSESSMENT_ARCHIVED, () -> query.resolveLatestLaunchableVersion(first.assessmentId()));
        assertFailure(ASSESSMENT_ARCHIVED, () -> provider(context).provide(request(second, 12)));
        assertEquals(first, query.resolveHistoricalVersion(first.assessmentId(), first.versionId()));
        assertEquals(second, query.resolveHistoricalVersion(first.assessmentId(), second.versionId()));
    }

    @Test
    void mapsExactTextSnapshotsAfterQuestionArchiveWithSeparateRuntimeIdentitiesAndRetainedPolicies() throws Exception {
        var context = AuthoredRuntimeTestSupport.open(directory);
        var questions = AuthoredRuntimeTestSupport.questions(context, 2);
        var version = AuthoredRuntimeTestSupport.publish(context, questions);
        context.adminQuestionService().archiveQuestion(questions.getFirst().questionId());
        context.currentUserSession().logout(); // Runtime reads neither require Admin nor depend on a principal.
        var set = provider(context).provide(request(version, 88));
        assertEquals(List.of(1L, 2L), set.questions().stream().map(QuizQuestion::id).toList());
        assertEquals(Map.of(1L, questions.get(0).versionId(), 2L, questions.get(1).versionId()),
                set.executionDescriptor().questionVersionMapping());
        assertEquals(AssessmentSource.AUTHORED, set.executionDescriptor().source());
        assertEquals(version.versionId(), set.executionDescriptor().assessmentProvenance().orElseThrow().versionId());
        for (int index = 0; index < questions.size(); index++) {
            var runtime = set.questions().get(index);
            var prompt = (QuizContent.AuthoredPrompt) runtime.subject();
            assertEquals("Prompt " + index + "\nChoose one answer", prompt.text());
            assertFalse(prompt.media().isPresent());
            assertNotEquals(questions.get(index).versionId(), prompt.id());
            assertEquals(List.of("Alpha", "Beta", "Gamma", "Delta"), runtime.options().stream()
                    .map(QuizContent.AuthoredOption.class::cast).map(QuizContent.AuthoredOption::text).toList());
            assertEquals("Beta", ((QuizContent.AuthoredOption) runtime.options().stream()
                    .filter(option -> option.id().equals(runtime.correctAnswerId())).findFirst().orElseThrow()).text());
        }
        assertEquals(set, provider(context).provide(request(version, 88)));
        var coordinator = new QuizSessionCoordinator(provider(context), new QuizSessionLifecycleService(Clock.systemUTC()),
                () -> 0L, () -> 99L, () -> 88L);
        coordinator.configure(new QuizExecutionConfiguration(QuizMode.EXAMINATION,
                new PublishedAssessmentExecutionDefinition(version.assessmentId(), version.versionId())));
        coordinator.start();
        assertEquals(set.executionDescriptor(), coordinator.executionDescriptor().orElseThrow());
        assertEquals(QuizSessionLifecycle.ACTIVE, coordinator.lifecycle().orElseThrow());
        coordinator.submitAnswer(coordinator.currentQuestion().correctAnswerId());
        coordinator.advance();
        coordinator.submitAnswer(coordinator.currentQuestion().correctAnswerId());
        var result = context.examResultService().saveExamResult(99L, ua.passporttrainer.model.QuizSessionCompletion.answered(coordinator.complete()), coordinator.executionDescriptor().orElseThrow());
        assertEquals(AssessmentSource.AUTHORED, result.assessmentSource());
        assertEquals(2, result.correctAnswers());
        assertNull(result.userId());
        assertEquals(result, context.resultRepository().findById(99L).orElseThrow());
    }

    @Test
    void resolvesSimultaneousManagedPromptAndOptionImagesAndRetainsArchivedMedia() throws Exception {
        var context = AuthoredRuntimeTestSupport.open(directory);
        var media = context.adminMediaService().importImage(AuthoredRuntimeTestSupport.image(directory.resolve("source.png")));
        var question = AuthoredRuntimeTestSupport.question(context, "Image prompt", AuthoredQuestionType.IMAGE_BASED,
                Optional.of(media.mediaId()), Optional.of(media.mediaId()));
        var version = AuthoredRuntimeTestSupport.publish(context, List.of(question));
        context.adminMediaService().archiveMetadata(media.mediaId());
        var set = provider(context).provide(request(version, 7));
        var promptMedia = ((QuizContent.AuthoredPrompt) set.questions().getFirst().subject()).media().orElseThrow();
        var optionMedia = ((QuizContent.AuthoredOption) set.questions().getFirst().options().getFirst()).media().orElseThrow();
        assertEquals(promptMedia.location(), optionMedia.location());
        assertEquals(MediaReferenceType.UPLOADED_FILE, promptMedia.origin());
        assertEquals(OptionalInt.of(3), promptMedia.widthPixels());
        assertEquals(OptionalInt.of(2), promptMedia.heightPixels());
        assertEquals(context.managedMediaResolver().resolve(media,
                ua.passporttrainer.media.ManagedMediaResolver.ChecksumPolicy.VERIFY_SHA256).toUri(), promptMedia.location());
        assertTrue(Files.isRegularFile(Path.of(promptMedia.location())));
    }

    @Test
    void failsMissingOrTamperedManagedMediaBeforeSessionCreation() throws Exception {
        var context = AuthoredRuntimeTestSupport.open(directory);
        var media = context.adminMediaService().importImage(AuthoredRuntimeTestSupport.image(directory.resolve("source.png")));
        var version = AuthoredRuntimeTestSupport.publish(context, List.of(AuthoredRuntimeTestSupport.question(
                context, "Image", AuthoredQuestionType.IMAGE_BASED, Optional.of(media.mediaId()), Optional.empty())));
        Path path = context.adminMediaService().resolveImage(media.mediaId());
        byte[] original = Files.readAllBytes(path);
        Files.write(path, new byte[] {1, 2, 3});
        assertFailure(MEDIA_CHECKSUM_MISMATCH, () -> provider(context).provide(request(version, 1)));
        Files.write(path, original);
        Files.delete(path);
        var coordinator = new QuizSessionCoordinator(provider(context), new QuizSessionLifecycleService(Clock.systemUTC()),
                () -> 0, () -> 101, () -> 1);
        coordinator.configure(new QuizExecutionConfiguration(QuizMode.EXAMINATION,
                new PublishedAssessmentExecutionDefinition(version.assessmentId(), version.versionId())));
        assertFailure(MISSING_MEDIA, coordinator::start);
        assertEquals(QuizSessionLifecycle.CREATED, coordinator.lifecycle().orElseThrow());
        assertTrue(coordinator.session().isEmpty());
        assertTrue(coordinator.executionDescriptor().isEmpty());
    }

    @Test
    void rejectsUnsafeManagedMetadataAndMissingExactQuestionReferences() throws Exception {
        var context = AuthoredRuntimeTestSupport.open(directory);
        var media = context.adminMediaService().importImage(AuthoredRuntimeTestSupport.image(directory.resolve("source.png")));
        var version = AuthoredRuntimeTestSupport.publish(context, List.of(AuthoredRuntimeTestSupport.question(
                context, "Image", AuthoredQuestionType.IMAGE_BASED, Optional.of(media.mediaId()), Optional.empty())));
        corruptMediaReference(media.mediaId(), "../escape.png");
        assertFailure(MEDIA_CONTAINMENT, () -> provider(context).provide(request(version, 1)));
        QuestionVersionRepository missing = new QuestionVersionRepository() {
            public QuestionVersion append(QuestionVersion value) { throw new UnsupportedOperationException(); }
            public Optional<QuestionVersion> findById(String id) { return Optional.empty(); }
            public List<QuestionVersion> findByQuestionId(String id) { return List.of(); }
        };
        var query = new PublishedAssessmentQueryService(context.assessmentRepository(), missing);
        assertFailure(MISSING_QUESTION_VERSION, () -> query.loadQuestionVersions(version));
        assertFailure(VERSION_NOT_FOUND, () -> context.publishedAssessmentQueryService()
                .resolveHistoricalVersion(version.assessmentId(), "absent-version"));
        assertFailure(ASSESSMENT_NOT_FOUND, () -> context.publishedAssessmentQueryService()
                .resolveLatestLaunchableVersion("absent-assessment"));
    }

    @Test
    void resolvesPassportLinkedCatalogueMediaWithoutCopyingAndRejectsInvalidReference() throws Exception {
        var context = AuthoredRuntimeTestSupport.open(directory);
        Path catalogueImage = AuthoredRuntimeTestSupport.image(directory.resolve("catalogue.png"));
        var media = context.adminMediaService().createMetadata(MediaReferenceType.PASSPORT_CATALOGUE,
                "catalogue.png", "image/png", OptionalLong.empty(), Optional.empty());
        var question = AuthoredRuntimeTestSupport.question(context, "Passport linked", AuthoredQuestionType.PASSPORT_LINKED,
                Optional.of(media.mediaId()), Optional.empty());
        String id = context.adminAssessmentService().createDraftAssessment("Catalogue fixture", Optional.empty())
                .assessment().assessmentId();
        context.adminAssessmentService().selectQuestion(id, question.versionId());
        // Persistence fixture only: existing Admin publication intentionally has no catalogue-selection UI.
        var draft = context.adminAssessmentService().previewDraftDefinition(id);
        var aggregate = draft.assessment();
        var version = new AssessmentVersion("catalogue-publication", id, 1, aggregate.title(), aggregate.description(), List.of(question.versionId()), 1, AssessmentOrderingPolicy.FIXED, false, Optional.empty(), OptionalInt.empty(), draft.draft().createdBy(), draft.draft().createdAt(), draft.draft().updatedBy(), draft.draft().updatedAt(), Optional.empty(), ua.passporttrainer.model.GeographicScope.world(), ua.passporttrainer.model.GeographicScopePolicy.LEGACY_WORLD_V1);
        context.assessmentRepository().publish(draft, new AssessmentDefinition(id, AssessmentState.PUBLISHED,
                aggregate.title(), aggregate.description(), aggregate.createdBy(), aggregate.createdAt(), aggregate.updatedAt()), version);
        var set = provider(context).provide(request(version, 1));
        var resolved = ((QuizContent.AuthoredPrompt) set.questions().getFirst().subject()).media().orElseThrow();
        assertEquals(MediaReferenceType.PASSPORT_CATALOGUE, resolved.origin());
        assertEquals(catalogueImage.toRealPath().toUri(), resolved.location());
        try (var files = Files.walk(context.managedMediaResolver().mediaRoot())) {
            assertEquals(List.of(), files.filter(Files::isRegularFile).toList());
        }
        corruptMediaReference(media.mediaId(), "../escape.png");
        assertFailure(INVALID_CATALOGUE_REFERENCE, () -> provider(context).provide(request(version, 1)));
    }

    @Test
    void seededQuestionAndOptionOrderingIsRepeatableAndOptionSeedsAreIndependentOfQuestionOrder() throws Exception {
        var context = AuthoredRuntimeTestSupport.open(directory);
        var questions = AuthoredRuntimeTestSupport.questions(context, 6);
        var first = AuthoredRuntimeTestSupport.publish(context, questions);
        var fixed = provider(context).provide(request(first, 19));
        assertEquals(first.questionVersionIds(), fixed.questions().stream()
                .map(q -> fixed.executionDescriptor().questionVersionMapping().get(q.id())).toList());
        context.adminAssessmentService().createNextDraft(first.assessmentId());
        context.adminAssessmentService().configurePolicies(first.assessmentId(), AssessmentOrderingPolicy.SEEDED_RANDOM,
                true, Optional.of(Duration.ofMinutes(5)), OptionalInt.of(75));
        var random = context.adminAssessmentService().publish(first.assessmentId());
        var set = provider(context).provide(request(random, 19));
        assertEquals(set, provider(context).provide(request(random, 19)));
        assertEquals(Optional.of(Duration.ofMinutes(5)), set.executionDescriptor().policies().duration());
        assertEquals(OptionalInt.of(75), set.executionDescriptor().policies().passThresholdPercent());
        var other = provider(context).provide(request(random, 20));
        assertNotEquals(set.questions(), other.questions());
        context.adminAssessmentService().createNextDraft(random.assessmentId());
        context.adminAssessmentService().configurePolicies(random.assessmentId(), AssessmentOrderingPolicy.FIXED,
                true, Optional.empty(), OptionalInt.empty());
        var fixedShuffled = context.adminAssessmentService().publish(random.assessmentId());
        var third = provider(context).provide(request(fixedShuffled, 19));
        for (QuizQuestion q : set.questions()) {
            String persistent = set.executionDescriptor().questionVersionMapping().get(q.id());
            QuizQuestion corresponding = third.questions().stream().filter(candidate -> persistent.equals(
                    third.executionDescriptor().questionVersionMapping().get(candidate.id()))).findFirst().orElseThrow();
            assertEquals(q.options(), corresponding.options());
            assertEquals(q.correctAnswerId(), corresponding.correctAnswerId());
        }
    }

    @Test
    void flexiblePresentationHasNoAnswerKeyAndSupportsMixedTextAndImages() throws Exception {
        var context = AuthoredRuntimeTestSupport.open(directory);
        var media = context.adminMediaService().importImage(AuthoredRuntimeTestSupport.image(directory.resolve("source.png")));
        var version = AuthoredRuntimeTestSupport.publish(context, List.of(AuthoredRuntimeTestSupport.question(
                context, "Visible prompt", AuthoredQuestionType.IMAGE_BASED, Optional.of(media.mediaId()), Optional.of(media.mediaId()))));
        QuizQuestion question = provider(context).provide(request(version, 3)).questions().getFirst();
        var resources = ResourceBundle.getBundle("i18n.messages");
        var mapper = new QuestionPresentationMapper(resources,
                new ua.passporttrainer.presentation.DocumentTerminologyPresentation(
                        ua.passporttrainer.terminology.TerminologyRegistry.defaultRegistry(), resources));
        var presentation = mapper.map(question);
        assertEquals("", mapper.disclosureForFeedback(question),
                "Managed media identity must not be used to infer catalogue names or overwrite authored text");
        assertEquals(QuestionLayoutKind.AUTHORED_FLEXIBLE, presentation.layout());
        assertEquals("Visible prompt\nChoose one answer", presentation.prompt());
        assertTrue(presentation.subject().mediaLocation().isPresent());
        assertTrue(presentation.options().getFirst().mediaLocation().isPresent());
        assertTrue(presentation.options().get(1).mediaLocation().isEmpty());
        assertEquals(List.of("Alpha", "Beta", "Gamma", "Delta"), presentation.options().stream().map(o -> o.label()).toList());
        var differentKey = new QuizQuestion(question.id(), question.type(), question.subject(), question.options(),
                question.options().getFirst().id());
        assertEquals(presentation, mapper.map(differentKey));
        assertFalse(presentation.prompt().contains("Hidden explanation"));
    }

    @Test
    void genericGeneratedAdapterAndRoutingPreserveExactCanonicalOutputForTrainingAndExamination() throws Exception {
        Path catalogue = directory.resolve("catalogue.sqlite");
        CatalogueTestSupport.importCatalogue(catalogue);
        var generation = CatalogueApplicationContext.openReadOnly(catalogue).quizGenerationService();
        var context = AuthoredRuntimeTestSupport.open(directory);
        var version = AuthoredRuntimeTestSupport.publish(context, AuthoredRuntimeTestSupport.questions(context, 1));
        var generatedProvider = new GeneratedQuestionSetProvider(generation);
        var authoredProvider = provider(context);
        var routing = new RoutingQuestionSetProvider(generatedProvider, authoredProvider,
                new HybridQuestionSetProvider(context.publishedAssessmentQueryService(), authoredProvider, generatedProvider));
        for (QuizMode mode : List.of(QuizMode.TRAINING, QuizMode.EXAMINATION)) {
            var configuration = new QuizSessionConfiguration(mode, 10, 4, QuizQuestionType.generatedTypes(),
                    Set.of(), Set.of(), Set.of());
            var legacy = new QuizGenerationRequest(700, 0, mode, 10, 4, configuration.allowedQuestionTypes(), Set.of(), Set.of(), Set.of(), 101, ua.passporttrainer.model.GeographicScope.world(), ua.passporttrainer.model.GeographicScopePolicy.LEGACY_WORLD_V1);
            var generic = new QuestionSetRequest(700, 0, mode, 101, new GeneratedExecutionDefinition(configuration, ua.passporttrainer.model.GeographicScope.world(), ua.passporttrainer.model.GeographicScopePolicy.LEGACY_WORLD_V1));
            var set = routing.provide(generic);
            assertEquals(generation.generate(legacy).questions(), set.questions());
            assertEquals(set, routing.provide(generic));
            assertEquals(AssessmentSource.GENERATED, set.executionDescriptor().source());
            assertTrue(set.executionDescriptor().questionVersionMapping().isEmpty());
            assertTrue(set.executionDescriptor().assessmentProvenance().isEmpty());
        }
        assertEquals(AssessmentSource.AUTHORED, routing.provide(request(version, 1)).executionDescriptor().source());
        assertFailure(UNSUPPORTED_SOURCE, () -> new GeneratedQuestionSetProvider(generation).provide(request(version, 1)));
        var authoredStrategy = new QuizGenerationRequest(701, 0, QuizMode.TRAINING, 1, 2, Set.of(QuizQuestionType.AUTHORED_MULTIPLE_CHOICE), Set.of(), Set.of(), Set.of(), 1, ua.passporttrainer.model.GeographicScope.world(), ua.passporttrainer.model.GeographicScopePolicy.LEGACY_WORLD_V1);
        assertEquals(ua.passporttrainer.model.QuizGenerationFailureReason.INVALID_REQUEST,
                assertThrows(QuizGenerationException.class, () -> generation.generate(authoredStrategy)).reason());
    }

    private AuthoredQuestionSetProvider provider(ApplicationDatabaseContext context) {
        return new AuthoredQuestionSetProvider(context.publishedAssessmentQueryService(), context.mediaRepository(),
                context.managedMediaResolver(), new FileSystemPassportImageLocator(directory));
    }

    private static QuestionSetRequest request(AssessmentVersion version, long seed) {
        return new QuestionSetRequest(77, 0, QuizMode.EXAMINATION, seed,
                new PublishedAssessmentExecutionDefinition(version.assessmentId(), version.versionId()));
    }

    private void corruptMediaReference(String id, String reference) throws Exception {
        // Adversarial temporary database fixture; the normal repository deliberately forbids this mutation.
        try (var connection = new ua.passporttrainer.database.SQLiteConnectionProvider(
                directory.resolve("application.sqlite")).getConnection();
             var update = connection.prepareStatement(
                     "UPDATE media_metadata SET reference_value = ? WHERE media_id = ?")) {
            update.setString(1, reference);
            update.setString(2, id);
            assertEquals(1, update.executeUpdate());
        }
    }

    private static void assertFailure(QuestionSetProvisionException.Reason reason, org.junit.jupiter.api.function.Executable action) {
        assertEquals(reason, assertThrows(QuestionSetProvisionException.class, action).reason());
    }
}
