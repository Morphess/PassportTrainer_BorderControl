package ua.passporttrainer.service;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.stream.LongStream;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import ua.passporttrainer.CatalogueTestSupport;
import ua.passporttrainer.catalogue.CatalogueApplicationContext;
import ua.passporttrainer.database.ApplicationDatabaseContext;
import ua.passporttrainer.database.SQLiteConnectionProvider;
import ua.passporttrainer.image.FileSystemPassportImageLocator;
import ua.passporttrainer.media.ManagedMediaResolver;
import ua.passporttrainer.model.AssessmentOrderingPolicy;
import ua.passporttrainer.model.AssessmentSource;
import ua.passporttrainer.model.AssessmentVersion;
import ua.passporttrainer.model.AuthoredQuestionType;
import ua.passporttrainer.model.GeneratedComponentDefinition;
import ua.passporttrainer.model.GeneratedExecutionDefinition;
import ua.passporttrainer.model.NewUser;
import ua.passporttrainer.model.PublishedAssessmentExecutionDefinition;
import ua.passporttrainer.model.Question;
import ua.passporttrainer.model.QuestionSet;
import ua.passporttrainer.model.QuestionSetExecutionDescriptor;
import ua.passporttrainer.model.QuestionSetRequest;
import ua.passporttrainer.model.QuestionVersion;
import ua.passporttrainer.model.QuizCompletionReason;
import ua.passporttrainer.model.QuizContent;
import ua.passporttrainer.model.QuizExecutionConfiguration;
import ua.passporttrainer.model.QuizMode;
import ua.passporttrainer.model.QuizQuestion;
import ua.passporttrainer.model.QuizQuestionType;
import ua.passporttrainer.model.QuizSessionLifecycle;
import ua.passporttrainer.model.User;
import ua.passporttrainer.model.UserRole;
import ua.passporttrainer.presentation.ExaminationResultPresentation;
import ua.passporttrainer.security.AuthenticatedUser;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static ua.passporttrainer.service.QuestionSetProvisionException.Reason.ASSESSMENT_ARCHIVED;
import static ua.passporttrainer.service.QuestionSetProvisionException.Reason.GENERATED_COMPONENT_FAILED;
import static ua.passporttrainer.service.QuestionSetProvisionException.Reason.MEDIA_CHECKSUM_MISMATCH;
import static ua.passporttrainer.service.QuestionSetProvisionException.Reason.MISSING_MEDIA;
import static ua.passporttrainer.service.QuestionSetProvisionException.Reason.MISSING_QUESTION_VERSION;
import static ua.passporttrainer.service.QuestionSetProvisionException.Reason.REPOSITORY_FAILURE;
import static ua.passporttrainer.service.QuestionSetProvisionException.Reason.VERSION_MISMATCH;

class HybridAssessmentExecutionTest {
    @TempDir Path directory;
    private static final Instant START = Instant.parse("2030-01-01T00:00:00Z");

    @Test
    void snapshotsComponentOrderAndPoliciesAndNextDraftDoesNotMutatePriorPublication() throws Exception {
        var fixture = fixture(directory, 2);
        var service = fixture.context().adminAssessmentService();
        String id = draft(fixture, 4);
        service.reorderQuestions(id, List.of(fixture.questions().getLast().versionId(), fixture.questions().getFirst().versionId()));
        service.configurePolicies(id, AssessmentOrderingPolicy.FIXED, true,
                Optional.of(Duration.ofMinutes(3)), OptionalInt.of(50));
        service.updateDraftMetadata(id, "Hybrid publication", Optional.of("Snapshot description"));
        var first = service.publish(id);
        assertEquals(GeneratedComponentDefinition.global(4), first.generatedComponent().orElseThrow());
        assertEquals(6, first.totalQuestionCount());
        assertEquals(2, first.questionCount());
        assertEquals(AssessmentSource.HYBRID, first.source());
        assertEquals(List.of(fixture.questions().getLast().versionId(), fixture.questions().getFirst().versionId()), first.questionVersionIds());
        assertEquals(Optional.of(Duration.ofMinutes(3)), first.duration());
        assertEquals(OptionalInt.of(50), first.passThresholdPercent());
        assertEquals(first, fixture.context().assessmentRepository().findVersionById(first.versionId()).orElseThrow());
        var next = service.createNextDraft(id);
        assertEquals(first.generatedComponent(), next.draft().generatedComponent());
        service.configureGeneratedComponent(id, Optional.of(GeneratedComponentDefinition.global(2)));
        service.configurePolicies(id, AssessmentOrderingPolicy.SEEDED_RANDOM, false, Optional.empty(), OptionalInt.empty());
        var second = service.publish(id);
        assertEquals(2, second.versionNumber());
        assertEquals(4, second.totalQuestionCount());
        assertEquals(2, second.generatedComponent().orElseThrow().questionCount());
        assertEquals(first, fixture.context().publishedAssessmentQueryService().resolveHistoricalVersion(id, first.versionId()));
        assertEquals(second, fixture.context().publishedAssessmentQueryService().resolveLatestLaunchableVersion(id));
        assertEquals(List.of(first, second), service.listVersions(id));
        assertEquals(1, fixture.context().adminQuestionService().listQuestionVersions(fixture.questions().getFirst().questionId()).size());
    }

    @Test
    void rejectsInvalidComponentsGeneratedOnlyPublicationAndOverflowAndSupportsRemoval() throws Exception {
        assertThrows(IllegalArgumentException.class, () -> GeneratedComponentDefinition.global(0));
        assertThrows(IllegalArgumentException.class, () -> GeneratedComponentDefinition.global(-1));
        assertThrows(IllegalArgumentException.class, () -> new GeneratedComponentDefinition(1, "FUTURE_V2"));
        var fixture = fixture(directory, 1);
        var service = fixture.context().adminAssessmentService();
        String id = service.createDraftAssessment("Incomplete hybrid", Optional.empty()).assessment().assessmentId();
        service.configureGeneratedComponent(id, Optional.of(GeneratedComponentDefinition.global(3)));
        assertEquals(AssessmentPublicationException.Reason.EMPTY_ASSESSMENT,
                assertThrows(AssessmentPublicationException.class, () -> service.publish(id)).reason());
        assertTrue(service.listVersions(id).isEmpty());
        service.selectQuestion(id, fixture.questions().getFirst().versionId());
        assertThrows(IllegalArgumentException.class, () -> service.configureGeneratedComponent(id,
                Optional.of(GeneratedComponentDefinition.global(Integer.MAX_VALUE))));
        assertEquals(3, service.previewDraftDefinition(id).draft().generatedComponent().orElseThrow().questionCount());
        service.configureGeneratedComponent(id, Optional.empty());
        var authored = service.publish(id);
        assertEquals(AssessmentSource.AUTHORED, authored.source());
        assertEquals(1, authored.totalQuestionCount());
        assertInstanceOf(PublishedAssessmentExecutionDefinition.class, authored.executionDefinition());
    }

    @Test
    void realGeneratedPoolFailureBlocksPublicationAtomicallyAndDataOnlyContextCannotCertifyIt() throws Exception {
        var fixture = fixture(directory, 1);
        String id = draft(fixture, 1_000_000);
        var before = fixture.context().adminAssessmentService().previewDraftDefinition(id);
        assertEquals(AssessmentPublicationException.Reason.GENERATED_COMPONENT_FAILED,
                assertThrows(AssessmentPublicationException.class, () -> fixture.context().adminAssessmentService().publish(id)).reason());
        assertEquals(before, fixture.context().adminAssessmentService().previewDraftDefinition(id));
        assertTrue(fixture.context().assessmentRepository().findVersionsByAssessmentId(id).isEmpty());
        var isolated = AuthoredRuntimeTestSupport.open(directory.resolve("data-only"));
        var question = AuthoredRuntimeTestSupport.questions(isolated, 1).getFirst();
        String unavailable = isolated.adminAssessmentService().createDraftAssessment("Unavailable pool", Optional.empty()).assessment().assessmentId();
        isolated.adminAssessmentService().selectQuestion(unavailable, question.versionId());
        isolated.adminAssessmentService().configureGeneratedComponent(unavailable, Optional.of(GeneratedComponentDefinition.global(2)));
        assertEquals(AssessmentPublicationException.Reason.GENERATED_COMPONENT_UNAVAILABLE,
                assertThrows(AssessmentPublicationException.class, () -> isolated.adminAssessmentService().publish(unavailable)).reason());
        assertTrue(isolated.assessmentRepository().findVersionsByAssessmentId(unavailable).isEmpty());
    }

    @Test
    void generatedComponentConfigurationRequiresActiveAdministratorEvenWithStalePrincipal() throws Exception {
        var fixture = fixture(directory, 1);
        var context = fixture.context();
        String id = draft(fixture, 2);
        var administrator = context.userRepository().findById(context.currentUserSession().current().orElseThrow().id()).orElseThrow();
        var user = context.userRepository().create(new NewUser("component-user", "User", "fixture-hash", UserRole.USER, START));
        context.currentUserSession().login(AuthenticatedUser.from(user));
        assertThrows(AuthorizationException.class, () -> context.adminAssessmentService().configureGeneratedComponent(id, Optional.empty()));
        context.currentUserSession().logout();
        assertThrows(AuthorizationException.class, () -> context.adminAssessmentService().configureGeneratedComponent(id, Optional.empty()));
        context.currentUserSession().login(AuthenticatedUser.from(administrator));
        context.userRepository().update(new User(administrator.id(), administrator.username(), administrator.displayName(),
                administrator.passwordHash(), administrator.role(), false, administrator.createdAt(), START));
        assertThrows(AuthorizationException.class, () -> context.adminAssessmentService().configureGeneratedComponent(id, Optional.empty()));
        assertEquals(2, context.assessmentRepository().findDraftByAssessmentId(id).orElseThrow().draft().generatedComponent().orElseThrow().questionCount());
    }

    @Test
    void fixedCompositionPreservesAuthoredOrderDelegatedGeneratorContentAndFinalOriginsWithoutPersistingQuestions() throws Exception {
        var fixture = fixture(directory, 2);
        var version = fixture.context().adminAssessmentService().publish(draft(fixture, 4));
        long seed = 456L;
        var set = fixture.hybrid().provide(request(version, seed));
        assertEquals(6, set.questions().size());
        assertEquals(LongStream.rangeClosed(1, 6).boxed().toList(), set.questions().stream().map(QuizQuestion::id).toList());
        assertEquals(List.of(QuizQuestionType.AUTHORED_MULTIPLE_CHOICE, QuizQuestionType.AUTHORED_MULTIPLE_CHOICE),
                set.questions().subList(0, 2).stream().map(QuizQuestion::type).toList());
        assertEquals(Map.of(1L, fixture.questions().getFirst().versionId(), 2L, fixture.questions().getLast().versionId()),
                set.executionDescriptor().questionVersionMapping());
        long base = seed ^ AuthoredOrdering.identityHash(version.versionId());
        long generatedSeed = AuthoredOrdering.mix(base ^ HybridQuestionSetProvider.GENERATED_SEED);
        assertNotEquals(generatedSeed, AuthoredOrdering.mix(base ^ HybridQuestionSetProvider.AUTHORED_SEED));
        assertNotEquals(generatedSeed, AuthoredOrdering.mix(base ^ HybridQuestionSetProvider.COMPOSITION_SEED));
        var expected = fixture.generated().provide(new QuestionSetRequest(77, 0, QuizMode.EXAMINATION, generatedSeed,
                new GeneratedExecutionDefinition(version.generatedComponent().orElseThrow().configuration(QuizMode.EXAMINATION), ua.passporttrainer.model.GeographicScope.world(), ua.passporttrainer.model.GeographicScopePolicy.LEGACY_WORLD_V1)));
        for (int index = 0; index < expected.questions().size(); index++) {
            var generated = expected.questions().get(index);
            var actual = set.questions().get(index + 2);
            assertEquals(generated.type(), actual.type());
            assertEquals(generated.subject(), actual.subject());
            assertEquals(generated.options(), actual.options());
            assertEquals(generated.correctAnswerId(), actual.correctAnswerId());
            assertFalse(set.executionDescriptor().questionVersionMapping().containsKey(actual.id()));
        }
        assertEquals(AssessmentSource.HYBRID, set.executionDescriptor().source());
        assertEquals(version.versionId(), set.executionDescriptor().assessmentProvenance().orElseThrow().versionId());
        for (var question : fixture.questions()) assertEquals(List.of(question), fixture.context().adminQuestionService().listQuestionVersions(question.questionId()));
        assertEquals(set, fixture.routing().provide(request(version, seed)));
        var authoredOnly = AuthoredRuntimeTestSupport.publish(fixture.context(), fixture.questions());
        assertEquals(AssessmentSource.AUTHORED, fixture.routing().provide(new QuestionSetRequest(78, 0, QuizMode.EXAMINATION,
                seed, authoredOnly.executionDefinition())).executionDescriptor().source());
        assertEquals(fixture.questions().stream().map(QuestionVersion::questionId).collect(java.util.stream.Collectors.toSet()),
                fixture.context().questionRepository().findAll().stream().map(Question::questionId)
                        .collect(java.util.stream.Collectors.toSet()));
    }

    @Test
    void randomizedCompositionAndOptionsRepeatWithSameSeedAndRetainCorrectAnswerAndOriginAfterIdRemapping() throws Exception {
        var fixture = fixture(directory, 4);
        String id = draft(fixture, 4);
        fixture.context().adminAssessmentService().configurePolicies(id, AssessmentOrderingPolicy.SEEDED_RANDOM,
                true, Optional.empty(), OptionalInt.empty());
        var version = fixture.context().adminAssessmentService().publish(id);
        var first = fixture.hybrid().provide(request(version, 44));
        var repeat = fixture.hybrid().provide(request(version, 44));
        var different = fixture.hybrid().provide(request(version, 45));
        assertEquals(first, repeat);
        assertNotEquals(first.questions(), different.questions());
        assertNotEquals(first.executionDescriptor().questionVersionMapping(), different.executionDescriptor().questionVersionMapping());
        assertEquals(LongStream.rangeClosed(1, 8).boxed().toList(), first.questions().stream().map(QuizQuestion::id).toList());
        for (var question : first.questions()) {
            boolean authored = question.type() == QuizQuestionType.AUTHORED_MULTIPLE_CHOICE;
            assertEquals(authored, first.executionDescriptor().questionVersionMapping().containsKey(question.id()));
            if (authored) {
                assertEquals("Beta", ((QuizContent.AuthoredOption) question.options().stream()
                        .filter(option -> option.id().equals(question.correctAnswerId())).findFirst().orElseThrow()).text());
            }
        }
        assertThrows(IllegalArgumentException.class, () -> new QuestionSet(first.questions(),
                QuestionSetExecutionDescriptor.hybrid(version, Map.of(8L, fixture.questions().getFirst().versionId()))));
    }

    @Test
    void missingOrTamperedAuthoredMediaFailsWholeStartWithoutSessionDescriptorOrResult() throws Exception {
        var fixture = fixture(directory, 0);
        var context = fixture.context();
        var media = context.adminMediaService().importImage(AuthoredRuntimeTestSupport.image(directory.resolve("source.png")));
        var question = AuthoredRuntimeTestSupport.question(context, "Required managed image", AuthoredQuestionType.IMAGE_BASED,
                Optional.of(media.mediaId()), Optional.of(media.mediaId()));
        String id = context.adminAssessmentService().createDraftAssessment("Media hybrid", Optional.empty()).assessment().assessmentId();
        context.adminAssessmentService().selectQuestion(id, question.versionId());
        context.adminAssessmentService().configureGeneratedComponent(id, Optional.of(GeneratedComponentDefinition.global(3)));
        var version = context.adminAssessmentService().publish(id);
        var valid = fixture.hybrid().provide(request(version, 1));
        assertTrue(((QuizContent.AuthoredPrompt) valid.questions().getFirst().subject()).media().isPresent());
        assertTrue(((QuizContent.AuthoredOption) valid.questions().getFirst().options().getFirst()).media().isPresent());
        Path path = context.managedMediaResolver().resolve(media, ManagedMediaResolver.ChecksumPolicy.TRUST_IMMUTABLE_STORAGE);
        byte[] original = Files.readAllBytes(path);
        Files.delete(path);
        assertFailedStart(fixture, version, MISSING_MEDIA);
        original[original.length - 1] ^= 1;
        Files.write(path, original);
        assertFailedStart(fixture, version, MEDIA_CHECKSUM_MISMATCH);
    }

    @Test
    void depletedGeneratedPoolFailsWholeStartWithoutFallback() throws Exception {
        var fixture = fixture(directory, 1);
        var version = fixture.context().adminAssessmentService().publish(draft(fixture, 3));
        try (var connection = new SQLiteConnectionProvider(directory.resolve("catalogue.sqlite")).getConnection();
             var sql = connection.createStatement()) {
            sql.executeUpdate("UPDATE documents SET quiz_eligible=0");
        }
        assertFailedStart(fixture, version, GENERATED_COMPONENT_FAILED);
    }

    @Test
    void missingPersistentQuestionAndUnsupportedPersistedPolicyFailWithoutSubstitution() throws Exception {
        var fixture = fixture(directory, 1);
        var version = fixture.context().adminAssessmentService().publish(draft(fixture, 3));
        try (var connection = new SQLiteConnectionProvider(directory.resolve("application.sqlite")).getConnection();
             var sql = connection.createStatement()) {
            sql.execute("PRAGMA foreign_keys=OFF");
            sql.executeUpdate("DELETE FROM question_versions");
        }
        assertFailedStart(fixture, version, MISSING_QUESTION_VERSION);
        var corrupted = fixture(directory.resolve("corrupt-policy"), 1);
        var policyVersion = corrupted.context().adminAssessmentService().publish(draft(corrupted, 3));
        try (var connection = new SQLiteConnectionProvider(directory.resolve("corrupt-policy/application.sqlite")).getConnection();
             var sql = connection.createStatement()) {
            sql.executeUpdate("DROP TRIGGER assessment_version_generated_component_immutable");
            sql.execute("PRAGMA ignore_check_constraints=ON");
            sql.executeUpdate("UPDATE assessment_versions SET generation_policy_id='UNSUPPORTED_V2'");
        }
        assertFailedStart(corrupted, policyVersion, REPOSITORY_FAILURE);
    }

    @Test
    void retainedPublicationDraftCoexistenceStaleAndArchiveRulesPreserveActiveSnapshot() throws Exception {
        var fixture = fixture(directory, 2);
        String id = draft(fixture, 3);
        var first = fixture.context().adminAssessmentService().publish(id);
        var clock = new MutableClock(START);
        var active = coordinator(fixture, first, clock);
        active.start();
        var questions = active.session().orElseThrow().questions();
        fixture.context().adminAssessmentService().createNextDraft(id);
        fixture.context().adminAssessmentService().configureGeneratedComponent(id, Optional.of(GeneratedComponentDefinition.global(2)));
        assertEquals(first, fixture.context().publishedAssessmentQueryService().resolveLatestLaunchableVersion(id));
        assertEquals(5, fixture.hybrid().provide(request(first, 4)).questions().size());
        var second = fixture.context().adminAssessmentService().publish(id);
        assertFailedStart(fixture, first, VERSION_MISMATCH);
        fixture.context().adminQuestionService().archiveQuestion(fixture.questions().getFirst().questionId());
        assertEquals(4, fixture.hybrid().provide(request(second, 4)).questions().size());
        fixture.context().adminAssessmentService().archiveAssessment(id);
        assertFailedStart(fixture, second, ASSESSMENT_ARCHIVED);
        assertEquals(questions, active.session().orElseThrow().questions());
        assertEquals(first.versionId(), active.executionDescriptor().orElseThrow().assessmentProvenance().orElseThrow().versionId());
        answerAll(active);
        assertEquals(QuizCompletionReason.ANSWERED, active.completion().orElseThrow().reason());
        assertEquals(first, fixture.context().publishedAssessmentQueryService().resolveHistoricalVersion(id, first.versionId()));
    }

    @Test
    void hybridTimeoutThresholdAndOwnershipUseExistingSharedLifecycleForGuestUserAndAdmin() throws Exception {
        for (String owner : List.of("guest", "user", "admin")) {
            var fixture = fixture(directory.resolve(owner), 1);
            String id = draft(fixture, 3);
            fixture.context().adminAssessmentService().configurePolicies(id, AssessmentOrderingPolicy.FIXED,
                    false, Optional.of(Duration.ofSeconds(5)), OptionalInt.of(25));
            var version = fixture.context().adminAssessmentService().publish(id);
            Long expectedOwner;
            if (owner.equals("guest")) {
                fixture.context().currentUserSession().logout(); expectedOwner = null;
            } else if (owner.equals("user")) {
                var user = fixture.context().userRepository().create(new NewUser("execution-user", "User", "fixture-hash", UserRole.USER, START));
                fixture.context().currentUserSession().login(AuthenticatedUser.from(user)); expectedOwner = user.id();
            } else {
                expectedOwner = fixture.context().currentUserSession().current().orElseThrow().id();
            }
            var clock = new MutableClock(START);
            var coordinator = coordinator(fixture, version, clock);
            coordinator.start();
            assertEquals(Optional.of(START.plusSeconds(5)), coordinator.deadline());
            coordinator.submitAnswer(coordinator.currentQuestion().correctAnswerId());
            coordinator.advance();
            fixture.context().currentUserSession().logout(); // Ownership is captured, not read at save time.
            clock.advance(Duration.ofSeconds(5));
            var completion = coordinator.pollCompletion().orElseThrow();
            assertSame(completion, coordinator.pollCompletion().orElseThrow());
            assertEquals(QuizCompletionReason.TIMED_OUT, completion.reason());
            var presentation = ExaminationResultPresentation.fromCompletion(completion, coordinator.executionDescriptor().orElseThrow());
            assertEquals(1, presentation.correctCount()); assertEquals(3, presentation.incorrectCount());
            assertTrue(presentation.passResult().orElseThrow().passed());
            assertTrue(presentation.timedOut());
            var saved = fixture.context().examResultService().saveExamResult(900, completion, coordinator.executionDescriptor().orElseThrow());
            assertEquals(AssessmentSource.HYBRID, saved.assessmentSource());
            assertEquals(expectedOwner, saved.userId());
            assertEquals(version.versionId(), saved.assessmentProvenance().orElseThrow().versionId());
            assertEquals(saved, fixture.context().examResultService().saveExamResult(900, completion, coordinator.executionDescriptor().orElseThrow()));
            assertEquals(saved, fixture.context().resultRepository().findById(900).orElseThrow());
        }
    }

    private static Fixture fixture(Path root, int authoredCount) throws Exception {
        Files.createDirectories(root);
        CatalogueTestSupport.importCatalogue(root.resolve("catalogue.sqlite"));
        var catalogue = CatalogueApplicationContext.openReadOnly(root.resolve("catalogue.sqlite"));
        var generated = new GeneratedQuestionSetProvider(catalogue.quizGenerationService());
        var context = AuthoredRuntimeTestSupport.open(root, GeneratedComponentPreflight.using(generated));
        var questions = AuthoredRuntimeTestSupport.questions(context, authoredCount);
        var authored = new AuthoredQuestionSetProvider(context.publishedAssessmentQueryService(), context.mediaRepository(),
                context.managedMediaResolver(), new FileSystemPassportImageLocator(root));
        var hybrid = new HybridQuestionSetProvider(context.publishedAssessmentQueryService(), authored, generated);
        return new Fixture(context, questions, generated, hybrid, new RoutingQuestionSetProvider(generated, authored, hybrid));
    }

    private static String draft(Fixture fixture, int generatedCount) {
        var service = fixture.context().adminAssessmentService();
        String id = service.createDraftAssessment("Hybrid assessment", Optional.empty()).assessment().assessmentId();
        for (var question : fixture.questions()) service.selectQuestion(id, question.versionId());
        service.configureGeneratedComponent(id, Optional.of(GeneratedComponentDefinition.global(generatedCount)));
        return id;
    }

    private static QuestionSetRequest request(AssessmentVersion version, long seed) {
        return new QuestionSetRequest(77, 0, QuizMode.EXAMINATION, seed, version.executionDefinition());
    }

    private static QuizSessionCoordinator coordinator(Fixture fixture, AssessmentVersion version, MutableClock clock) {
        var coordinator = new QuizSessionCoordinator(fixture.routing(), new QuizSessionLifecycleService(clock),
                () -> fixture.context().currentUserSession().currentUserIdOr(0), () -> 900, () -> 44);
        coordinator.configure(new QuizExecutionConfiguration(QuizMode.EXAMINATION, version.executionDefinition()));
        return coordinator;
    }

    private static void assertFailedStart(Fixture fixture, AssessmentVersion version, QuestionSetProvisionException.Reason reason) {
        var coordinator = coordinator(fixture, version, new MutableClock(START));
        assertEquals(reason, assertThrows(QuestionSetProvisionException.class, coordinator::start).reason());
        assertEquals(QuizSessionLifecycle.CREATED, coordinator.lifecycle().orElseThrow());
        assertTrue(coordinator.session().isEmpty()); assertTrue(coordinator.executionDescriptor().isEmpty());
        assertTrue(fixture.context().resultRepository().findById(900).isEmpty());
    }

    private static void answerAll(QuizSessionCoordinator coordinator) {
        int count = coordinator.session().orElseThrow().questions().size();
        for (int index = 0; index < count; index++) {
            coordinator.submitAnswer(coordinator.currentQuestion().correctAnswerId());
            if (index + 1 < count) coordinator.advance();
        }
        coordinator.complete();
    }

    private record Fixture(ApplicationDatabaseContext context, List<QuestionVersion> questions,
                           GeneratedQuestionSetProvider generated, HybridQuestionSetProvider hybrid,
                           RoutingQuestionSetProvider routing) { }
}
