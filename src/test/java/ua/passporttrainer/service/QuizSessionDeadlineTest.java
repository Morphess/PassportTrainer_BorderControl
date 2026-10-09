package ua.passporttrainer.service;

import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import ua.passporttrainer.database.ApplicationDatabaseContext;
import ua.passporttrainer.database.SQLiteConnectionProvider;
import ua.passporttrainer.image.FileSystemPassportImageLocator;
import ua.passporttrainer.model.AssessmentOrderingPolicy;
import ua.passporttrainer.model.QuizCompletionReason;
import ua.passporttrainer.model.PublishedAssessmentExecutionDefinition;
import ua.passporttrainer.model.QuizExecutionConfiguration;
import ua.passporttrainer.model.QuizMode;
import ua.passporttrainer.model.QuizSessionLifecycle;

import static org.junit.jupiter.api.Assertions.*;

class QuizSessionDeadlineTest {
    private static final Instant START = Instant.parse("2030-01-01T00:00:00Z");
    @TempDir Path directory;

    @Test
    void untimedAttemptHasNoDeadlineAndNormalCompletionStillRequiresEveryAnswer() throws Exception {
        Fixture fixture = fixture(Optional.empty());
        var coordinator = fixture.coordinator();
        coordinator.start();
        fixture.clock().advance(Duration.ofDays(30));
        assertTrue(coordinator.deadline().isEmpty());
        assertTrue(coordinator.remainingTime().isEmpty());
        assertTrue(coordinator.pollCompletion().isEmpty());
        assertThrows(IllegalStateException.class, coordinator::complete);
        answerAll(coordinator);
        var completed = coordinator.complete();
        assertEquals(QuizCompletionReason.ANSWERED, coordinator.completion().orElseThrow().reason());
        assertEquals(fixture.clock().instant(), completed.completedAt());
        assertEquals(3, completed.answers().size());
    }

    @Test
    void deadlineUsesStartSnapshotAndRemainingTimeClampsWithoutReset() throws Exception {
        Fixture fixture = fixture(Optional.of(Duration.ofSeconds(10)));
        var coordinator = fixture.coordinator();
        var started = coordinator.start();
        assertEquals(START, started.startedAt());
        assertEquals(START.plusSeconds(10), coordinator.deadline().orElseThrow());
        assertEquals(Duration.ofSeconds(10), coordinator.remainingTime().orElseThrow());
        fixture.clock().advance(Duration.ofSeconds(3));
        assertEquals(Duration.ofSeconds(7), coordinator.remainingTime().orElseThrow());
        coordinator.currentQuestion();
        coordinator.progress();
        assertEquals(START.plusSeconds(10), coordinator.deadline().orElseThrow());
        fixture.clock().advance(Duration.ofSeconds(20));
        assertEquals(Duration.ZERO, coordinator.remainingTime().orElseThrow());
        assertEquals(START.plusSeconds(10), coordinator.pollCompletion().orElseThrow().session().completedAt());
    }

    @Test
    void partialTimeoutRetainsAnswersAndCompletesExactlyOnceAtDeadline() throws Exception {
        Fixture fixture = fixture(Optional.of(Duration.ofSeconds(10)));
        var coordinator = fixture.coordinator();
        coordinator.start();
        coordinator.submitAnswer(coordinator.currentQuestion().correctAnswerId());
        coordinator.advance();
        String answer = coordinator.currentQuestion().correctAnswerId();
        fixture.clock().advance(Duration.ofSeconds(12));
        var completion = coordinator.pollCompletion().orElseThrow();
        assertEquals(QuizCompletionReason.TIMED_OUT, completion.reason());
        assertEquals(START.plusSeconds(10), completion.session().completedAt());
        assertEquals(1, completion.session().answers().size());
        assertEquals(1, coordinator.visibleScore().orElseThrow());
        assertEquals(QuizSessionLifecycle.COMPLETED, coordinator.lifecycle().orElseThrow());
        assertSame(completion, coordinator.pollCompletion().orElseThrow());
        assertSame(completion.session(), coordinator.complete());
        assertThrows(QuizSessionTimedOutException.class, () -> coordinator.submitAnswer(answer));
        assertThrows(QuizSessionTimedOutException.class, coordinator::advance);
        assertEquals(1, coordinator.session().orElseThrow().answers().size());
        var saved = fixture.application().examResultService().saveExamResult(
                901L, completion, coordinator.executionDescriptor().orElseThrow());
        assertEquals(1, saved.correctAnswers());
        assertEquals(3, saved.totalQuestions());
        assertEquals(saved, fixture.application().resultRepository().findById(901L).orElseThrow());
    }

    @Test
    void exclusiveDeadlineAcceptsJustBeforeAndRejectsAtBoundary() throws Exception {
        Fixture fixture = fixture(Optional.of(Duration.ofSeconds(10)));
        var coordinator = fixture.coordinator();
        coordinator.start();
        String first = coordinator.currentQuestion().correctAnswerId();
        fixture.clock().set(START.plusSeconds(10).minusNanos(1));
        coordinator.submitAnswer(first);
        coordinator.advance();
        String second = coordinator.currentQuestion().correctAnswerId();
        fixture.clock().set(START.plusSeconds(10));
        assertThrows(QuizSessionTimedOutException.class, () -> coordinator.submitAnswer(second));
        var completion = coordinator.completion().orElseThrow();
        assertEquals(QuizCompletionReason.TIMED_OUT, completion.reason());
        assertEquals(1, completion.session().answers().size());
        assertEquals(START.plusSeconds(10).minusNanos(1), completion.session().answers().getFirst().answeredAt());
    }

    @Test
    void lateAnswerTriggersTimeoutEvenWithoutPresentationPolling() throws Exception {
        Fixture fixture = fixture(Optional.of(Duration.ofSeconds(10)));
        var coordinator = fixture.coordinator();
        coordinator.start();
        String answer = coordinator.currentQuestion().correctAnswerId();
        fixture.clock().advance(Duration.ofSeconds(11));
        assertThrows(QuizSessionTimedOutException.class, () -> coordinator.submitAnswer(answer));
        assertEquals(QuizCompletionReason.TIMED_OUT, coordinator.completion().orElseThrow().reason());
        assertTrue(coordinator.session().orElseThrow().answers().isEmpty());
    }

    @Test
    void finalValidAnswerWinsOverDelayedFinishAndTimeoutPoll() throws Exception {
        Fixture fixture = fixture(Optional.of(Duration.ofSeconds(10)));
        var coordinator = fixture.coordinator();
        coordinator.start();
        fixture.clock().set(START.plusSeconds(10).minusNanos(1));
        answerAll(coordinator);
        fixture.clock().advance(Duration.ofSeconds(5));
        var completion = coordinator.pollCompletion().orElseThrow();
        assertEquals(QuizCompletionReason.ANSWERED, completion.reason());
        assertEquals(START.plusSeconds(10).minusNanos(1), completion.session().completedAt());
        assertEquals(3, completion.session().answers().size());
        assertSame(completion.session(), coordinator.complete());
        assertSame(completion, coordinator.pollCompletion().orElseThrow());
    }

    @Test
    void finalAnswerAndTimeoutCompletionRaceUsesOneSnapshotAndOnePersistedResult() throws Exception {
        Fixture fixture = fixture(Optional.of(Duration.ofSeconds(10)));
        var coordinator = fixture.coordinator();
        coordinator.start();
        fixture.clock().set(START.plusSeconds(9));
        answerAll(coordinator);
        fixture.clock().set(START.plusSeconds(10));
        CountDownLatch ready = new CountDownLatch(2);
        CountDownLatch release = new CountDownLatch(1);
        try (var executor = Executors.newFixedThreadPool(2)) {
            var first = executor.submit(() -> {
                ready.countDown();
                release.await();
                coordinator.complete();
                return fixture.application().examResultService().saveExamResult(
                        902L, coordinator.completion().orElseThrow(), coordinator.executionDescriptor().orElseThrow());
            });
            var second = executor.submit(() -> {
                ready.countDown();
                release.await();
                return fixture.application().examResultService().saveExamResult(
                        902L, coordinator.pollCompletion().orElseThrow(), coordinator.executionDescriptor().orElseThrow());
            });
            assertTrue(ready.await(10, TimeUnit.SECONDS));
            release.countDown();
            assertEquals(first.get(10, TimeUnit.SECONDS), second.get(10, TimeUnit.SECONDS));
        }
        assertEquals(QuizCompletionReason.ANSWERED, coordinator.completion().orElseThrow().reason());
        try (var connection = new SQLiteConnectionProvider(directory.resolve("application.sqlite")).getConnection();
             var statement = connection.createStatement();
             var rows = statement.executeQuery("SELECT COUNT(*) FROM examination_results")) {
            assertTrue(rows.next());
            assertEquals(1, rows.getInt(1));
        }
    }

    @Test
    void expiredAbandonmentCannotDiscardThePendingTimedResult() throws Exception {
        Fixture fixture = fixture(Optional.of(Duration.ofSeconds(10)));
        var coordinator = fixture.coordinator();
        coordinator.start();
        coordinator.submitAnswer(coordinator.currentQuestion().correctAnswerId());
        fixture.clock().advance(Duration.ofSeconds(10));
        coordinator.abandon();
        var completion = coordinator.completion().orElseThrow();
        assertEquals(QuizCompletionReason.TIMED_OUT, completion.reason());
        assertEquals(QuizSessionLifecycle.COMPLETED, coordinator.lifecycle().orElseThrow());
        var result = fixture.application().examResultService().saveExamResult(
                903L, completion, coordinator.executionDescriptor().orElseThrow());
        assertEquals(1, result.correctAnswers());
        assertEquals(3, result.totalQuestions());
        coordinator.abandon();
        assertTrue(coordinator.session().isEmpty());
        assertEquals(result, fixture.application().resultRepository().findById(903L).orElseThrow());
    }

    @Test
    void abandonmentClearsTimingAndRestartCreatesANewDeadlineOnlyForANewAttempt() throws Exception {
        Fixture fixture = fixture(Optional.of(Duration.ofSeconds(10)));
        var coordinator = fixture.coordinator();
        long firstId = coordinator.start().id();
        fixture.clock().advance(Duration.ofSeconds(4));
        var restarted = coordinator.restart();
        assertNotEquals(firstId, restarted.id());
        assertEquals(START.plusSeconds(14), coordinator.deadline().orElseThrow());
        coordinator.abandon();
        assertTrue(coordinator.deadline().isEmpty());
        assertTrue(coordinator.remainingTime().isEmpty());
        assertTrue(coordinator.completion().isEmpty());
        assertTrue(coordinator.session().isEmpty());
    }

    private Fixture fixture(Optional<Duration> duration) throws Exception {
        var application = AuthoredRuntimeTestSupport.open(directory);
        var questions = AuthoredRuntimeTestSupport.questions(application, 3);
        String assessment = application.adminAssessmentService().createDraftAssessment(
                "Timed assessment", Optional.empty()).assessment().assessmentId();
        for (var question : questions) {
            application.adminAssessmentService().selectQuestion(assessment, question.versionId());
        }
        application.adminAssessmentService().configurePolicies(assessment,
                AssessmentOrderingPolicy.FIXED, false, duration, OptionalInt.empty());
        var version = application.adminAssessmentService().publish(assessment);
        MutableClock clock = new MutableClock(START);
        AtomicLong ids = new AtomicLong(800);
        var coordinator = new QuizSessionCoordinator(
                new AuthoredQuestionSetProvider(application.publishedAssessmentQueryService(),
                        application.mediaRepository(), application.managedMediaResolver(),
                        new FileSystemPassportImageLocator(directory)),
                new QuizSessionLifecycleService(clock), () -> 0L, ids::incrementAndGet, () -> 123L);
        coordinator.configure(new QuizExecutionConfiguration(QuizMode.EXAMINATION,
                new PublishedAssessmentExecutionDefinition(version.assessmentId(), version.versionId())));
        return new Fixture(application, clock, coordinator);
    }

    private static void answerAll(QuizSessionCoordinator coordinator) {
        for (int index = 0; index < 3; index++) {
            coordinator.submitAnswer(coordinator.currentQuestion().correctAnswerId());
            if (index < 2) coordinator.advance();
        }
    }

    private record Fixture(ApplicationDatabaseContext application, MutableClock clock,
                           QuizSessionCoordinator coordinator) { }
}
