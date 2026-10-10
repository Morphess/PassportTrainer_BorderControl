package ua.passporttrainer.service;

import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.OptionalInt;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import ua.passporttrainer.database.ApplicationDatabaseContext;
import ua.passporttrainer.image.FileSystemPassportImageLocator;
import ua.passporttrainer.model.AssessmentOrderingPolicy;
import ua.passporttrainer.model.AssessmentSource;
import ua.passporttrainer.model.AssessmentVersion;
import ua.passporttrainer.model.NewUser;
import ua.passporttrainer.model.PublishedAssessmentExecutionDefinition;
import ua.passporttrainer.model.QuestionVersion;
import ua.passporttrainer.model.QuizCompletionReason;
import ua.passporttrainer.model.QuizExecutionConfiguration;
import ua.passporttrainer.model.QuizMode;
import ua.passporttrainer.model.QuizSession;
import ua.passporttrainer.model.QuizSessionCompletion;
import ua.passporttrainer.model.UserRole;
import ua.passporttrainer.presentation.ExaminationResultPresentation;
import ua.passporttrainer.security.AuthenticatedUser;

import static org.junit.jupiter.api.Assertions.*;

class AuthoredExaminationExecutionTest {
    private static final Instant START = Instant.parse("2030-01-01T00:00:00Z");
    @TempDir Path directory;

    @Test
    void anonymousPublishedExecutionPersistsNullOwnerAndExactProvenance() throws Exception {
        Fixture fixture = fixture(Optional.empty(), OptionalInt.of(50));
        var context = fixture.context();
        context.currentUserSession().logout();
        assertEquals(List.of(fixture.version()), context.publishedAssessmentQueryService().listLaunchableAssessments());
        fixture.coordinator().start();
        answerAndComplete(fixture.coordinator(), 2);
        var saved = context.examResultService().saveExamResult(990L,
                fixture.coordinator().completion().orElseThrow(), fixture.coordinator().executionDescriptor().orElseThrow());
        assertNull(saved.userId());
        assertEquals(AssessmentSource.AUTHORED, saved.assessmentSource());
        assertEquals(fixture.version().assessmentId(), saved.assessmentProvenance().orElseThrow().assessmentId());
        assertEquals(fixture.version().versionId(), saved.assessmentProvenance().orElseThrow().versionId());
        assertEquals(2, saved.correctAnswers());
        assertEquals(3, saved.totalQuestions());
        assertEquals(saved, context.resultRepository().findById(990L).orElseThrow());
    }

    @ParameterizedTest
    @EnumSource(value = UserRole.class, names = {"USER", "ADMIN"})
    void executionUsesCapturedAccountOwnerWithoutRoleScoringPrivileges(UserRole role) throws Exception {
        Fixture fixture = fixture(Optional.empty(), OptionalInt.empty());
        var context = fixture.context();
        var user = context.userRepository().create(new NewUser(
                "executor", "Assessment executor", "fixture-password-hash", role, START));
        context.currentUserSession().login(AuthenticatedUser.from(user));
        fixture.coordinator().start();
        context.currentUserSession().logout();
        answerAndComplete(fixture.coordinator(), 2);
        var saved = context.examResultService().saveExamResult(991L,
                fixture.coordinator().completion().orElseThrow(), fixture.coordinator().executionDescriptor().orElseThrow());
        assertEquals(user.id(), saved.userId());
        assertEquals(2, saved.correctAnswers());
        assertEquals(3, saved.totalQuestions());
        assertEquals(List.of(saved), context.resultRepository().findByUserId(user.id()));
        assertTrue(ExaminationResultPresentation.fromCompletion(
                fixture.coordinator().completion().orElseThrow(),
                fixture.coordinator().executionDescriptor().orElseThrow()).passResult().isEmpty());
    }

    @Test
    void activePublicationKeepsItsQuestionsTitleDeadlineAndThresholdAfterLaterAuthoring() throws Exception {
        Fixture fixture = fixture(Optional.of(Duration.ofSeconds(10)), OptionalInt.of(50));
        var context = fixture.context();
        var coordinator = fixture.coordinator();
        var started = coordinator.start();
        var descriptor = coordinator.executionDescriptor().orElseThrow();
        context.adminAssessmentService().createNextDraft(fixture.version().assessmentId());
        assertEquals(fixture.version(), context.publishedAssessmentQueryService()
                .resolveLatestLaunchableVersion(fixture.version().assessmentId()));
        context.adminAssessmentService().updateDraftMetadata(fixture.version().assessmentId(),
                "Replacement title", Optional.of("New policy only"));
        context.adminAssessmentService().configurePolicies(fixture.version().assessmentId(),
                AssessmentOrderingPolicy.SEEDED_RANDOM, true, Optional.of(Duration.ofSeconds(200)), OptionalInt.of(100));
        var newer = context.adminAssessmentService().publish(fixture.version().assessmentId());
        context.adminQuestionService().archiveQuestion(fixture.questions().getFirst().questionId());
        context.adminAssessmentService().archiveAssessment(fixture.version().assessmentId());
        assertNotEquals(fixture.version().versionId(), newer.versionId());
        assertEquals(START.plusSeconds(10), coordinator.deadline().orElseThrow());
        assertEquals(started.questions(), coordinator.session().orElseThrow().questions());
        assertSame(descriptor, coordinator.executionDescriptor().orElseThrow());
        fixture.clock().advance(Duration.ofSeconds(3));
        answerAndComplete(coordinator, 2);
        var presentation = ExaminationResultPresentation.fromCompletion(
                coordinator.completion().orElseThrow(), coordinator.executionDescriptor().orElseThrow());
        assertEquals("Executable assessment", presentation.publishedAssessmentDetails().orElseThrow().title());
        assertEquals(1, presentation.publishedAssessmentDetails().orElseThrow().versionNumber());
        assertEquals(50, presentation.passResult().orElseThrow().thresholdPercent());
        assertTrue(presentation.passResult().orElseThrow().passed());
        var saved = context.examResultService().saveExamResult(992L,
                coordinator.completion().orElseThrow(), coordinator.executionDescriptor().orElseThrow());
        assertEquals(fixture.version().versionId(), saved.assessmentProvenance().orElseThrow().versionId());
    }

    @Test
    void timeoutScoresUnansweredIncorrectAndStillEvaluatesThreshold() throws Exception {
        Fixture fixture = fixture(Optional.of(Duration.ofSeconds(10)), OptionalInt.of(50));
        var coordinator = fixture.coordinator();
        coordinator.start();
        coordinator.submitAnswer(coordinator.currentQuestion().correctAnswerId());
        fixture.clock().advance(Duration.ofSeconds(10));
        var completion = coordinator.pollCompletion().orElseThrow();
        var presentation = ExaminationResultPresentation.fromCompletion(completion,
                coordinator.executionDescriptor().orElseThrow());
        assertTrue(presentation.timedOut());
        assertEquals(1, presentation.correctCount());
        assertEquals(2, presentation.incorrectCount());
        assertEquals(3, presentation.totalCount());
        assertEquals(10, presentation.durationSeconds());
        assertFalse(presentation.passResult().orElseThrow().passed());
        var saved = fixture.context().examResultService().saveExamResult(993L,
                completion, coordinator.executionDescriptor().orElseThrow());
        assertEquals(1, saved.correctAnswers());
        assertEquals(2, saved.incorrectAnswers());
        assertEquals(saved, fixture.context().resultRepository().findById(993L).orElseThrow());
    }

    @Test
    void timeoutEvidenceCannotInventADifferentDeadlineOrAnUntimedPolicy() throws Exception {
        Fixture fixture = fixture(Optional.of(Duration.ofSeconds(10)), OptionalInt.empty());
        var coordinator = fixture.coordinator();
        QuizSession started = coordinator.start();
        var forged = new QuizSessionCompletion(new QuizSession(started.id(), started.userId(), started.mode(),
                started.startedAt(), START.plusSeconds(1), started.questions(), List.of()),
                QuizCompletionReason.TIMED_OUT, Optional.of(START.plusSeconds(1)));
        assertThrows(IllegalArgumentException.class, () -> fixture.context().examResultService().saveExamResult(
                994L, forged, coordinator.executionDescriptor().orElseThrow()));
        assertTrue(fixture.context().resultRepository().findById(994L).isEmpty());
        assertThrows(IllegalStateException.class, () -> QuizSessionCompletion.answered(forged.session()));
        var descriptor = coordinator.executionDescriptor().orElseThrow();
        var untimedDescriptor = new ua.passporttrainer.model.QuestionSetExecutionDescriptor(
                descriptor.source(), descriptor.assessmentProvenance(),
                new ua.passporttrainer.model.AssessmentExecutionPolicies(
                        descriptor.policies().orderingPolicy(), descriptor.policies().randomizeOptions(),
                        Optional.empty(), descriptor.policies().passThresholdPercent()),
                descriptor.questionVersionMapping(), descriptor.publishedAssessmentDetails(),
                descriptor.geographicScope(), descriptor.scopePolicy());
        assertThrows(IllegalArgumentException.class, () -> fixture.context().examResultService()
                .saveExamResult(995L, forged, untimedDescriptor));
        assertTrue(fixture.context().resultRepository().findById(995L).isEmpty());
    }

    private Fixture fixture(Optional<Duration> duration, OptionalInt threshold) throws Exception {
        var context = AuthoredRuntimeTestSupport.open(directory);
        var questions = AuthoredRuntimeTestSupport.questions(context, 3);
        String id = context.adminAssessmentService().createDraftAssessment(
                "Executable assessment", Optional.of("Immutable execution definition"))
                .assessment().assessmentId();
        for (var question : questions) context.adminAssessmentService().selectQuestion(id, question.versionId());
        context.adminAssessmentService().configurePolicies(id, AssessmentOrderingPolicy.FIXED,
                false, duration, threshold);
        var version = context.adminAssessmentService().publish(id);
        MutableClock clock = new MutableClock(START);
        var coordinator = new QuizSessionCoordinator(new AuthoredQuestionSetProvider(
                context.publishedAssessmentQueryService(), context.mediaRepository(), context.managedMediaResolver(),
                new FileSystemPassportImageLocator(directory)), new QuizSessionLifecycleService(clock),
                () -> context.currentUserSession().currentUserIdOr(0L), () -> 900L, () -> 12L);
        coordinator.configure(new QuizExecutionConfiguration(QuizMode.EXAMINATION,
                new PublishedAssessmentExecutionDefinition(version.assessmentId(), version.versionId())));
        return new Fixture(context, version, questions, clock, coordinator);
    }

    private static void answerAndComplete(QuizSessionCoordinator coordinator, int correctCount) {
        int count = coordinator.session().orElseThrow().questions().size();
        for (int index = 0; index < count; index++) {
            var question = coordinator.currentQuestion();
            String selected = index < correctCount ? question.correctAnswerId() : question.options().stream()
                    .filter(option -> !option.id().equals(question.correctAnswerId())).findFirst().orElseThrow().id();
            coordinator.submitAnswer(selected);
            if (index + 1 < count) coordinator.advance();
        }
        coordinator.complete();
    }

    private record Fixture(ApplicationDatabaseContext context, AssessmentVersion version,
                           List<QuestionVersion> questions, MutableClock clock, QuizSessionCoordinator coordinator) { }
}
