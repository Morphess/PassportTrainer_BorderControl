package ua.passporttrainer.service;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.ResourceBundle;
import java.util.Set;
import java.util.concurrent.atomic.AtomicLong;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import ua.passporttrainer.database.ApplicationDatabaseContext;
import ua.passporttrainer.image.FileSystemPassportImageLocator;
import ua.passporttrainer.model.*;
import ua.passporttrainer.presentation.QuestionPresentationMapper;
import ua.passporttrainer.security.AuthenticatedUser;
import static org.junit.jupiter.api.Assertions.*;
import static ua.passporttrainer.model.AdvancedAssessmentProfile.*;
import static ua.passporttrainer.service.QuestionSetProvisionException.Reason.*;

class AdvancedAssessmentRuntimeTest {
    private static final Instant START = Instant.parse("2030-01-01T00:00:00Z");
    private static final GeographicScope EUROPE = GeographicScope.continent(ContinentCode.EUROPE);
    private static final GeographicScope ASIA = GeographicScope.continent(ContinentCode.ASIA);
    @TempDir Path directory;

    @Test
    void trainingSelectsSeparatePinnedFormsAndProjectsExplanationWithoutStartingDuringPreflight() throws Exception {
        var context = AuthoredRuntimeTestSupport.open(directory);
        var questions = AuthoredRuntimeTestSupport.advancedQuestions(context, 30, Optional.empty());
        var first = publish(context, questions.subList(0, 20), TRAINING_20, "Training A");
        var second = publish(context, questions.subList(10, 30), TRAINING_20, "Training B");
        var exam = publish(context, questions, EXAMINATION_30, "Examination A");
        var fixture = runtime(context);
        assertEquals(List.of(first, second), fixture.selection().list(EUROPE, QuizMode.TRAINING, Optional.of(TRAINING_20)));
        assertEquals(List.of(exam), fixture.selection().list(EUROPE, QuizMode.EXAMINATION, Optional.of(EXAMINATION_30)));
        assertEquals(List.of(), fixture.selection().list(ASIA, QuizMode.TRAINING, Optional.of(TRAINING_20)));
        var configuration = fixture.selection().prepare(first, EUROPE, QuizMode.TRAINING, Optional.of(TRAINING_20));
        assertTrue(fixture.coordinator().session().isEmpty());
        assertEquals(100, fixture.ids().get());
        assertEquals(200, fixture.seeds().get());
        var original = questions.getFirst();
        var revised = context.adminQuestionService().createNextVersion(original.questionId(),
                new QuestionVersionInput(original.questionType(), "New prompt", original.instructions(),
                        Optional.of("New explanation must not replace the publication"), original.difficulty(),
                        original.options(), original.mediaId(), original.applicability()));
        assertNotEquals(original.versionId(), revised.versionId());
        context.adminQuestionService().archiveQuestion(questions.getFirst().questionId());
        context.currentUserSession().logout();
        fixture.coordinator().configure(configuration);
        var started = fixture.coordinator().start();
        assertEquals(101, started.id());
        assertEquals(201, fixture.coordinator().randomSeed().orElseThrow());
        assertTrue(fixture.coordinator().deadline().isEmpty());
        assertEquals(Set.copyOf(first.questionVersionIds()), Set.copyOf(fixture.coordinator()
                .executionDescriptor().orElseThrow().questionVersionMapping().values()));
        var resources = ResourceBundle.getBundle("i18n.messages");
        var mapper = new QuestionPresentationMapper(resources,
                new ua.passporttrainer.presentation.DocumentTerminologyPresentation(
                        ua.passporttrainer.terminology.TerminologyRegistry.defaultRegistry(), resources));
        for (int index = 0; index < 20; index++) {
            var question = fixture.coordinator().currentQuestion();
            String explanation = ((QuizContent.AuthoredPrompt) question.subject()).explanation().orElseThrow();
            String pinned = fixture.coordinator().executionDescriptor().orElseThrow().questionVersionMapping().get(question.id());
            assertEquals(questions.stream().filter(q -> q.versionId().equals(pinned)).findFirst().orElseThrow()
                    .explanation().orElseThrow(), explanation);
            assertFalse(mapper.map(question).toString().contains(explanation));
            assertInstanceOf(QuizAnswerSubmissionResult.Feedback.class,
                    fixture.coordinator().submitAnswer(question.correctAnswerId()));
            assertEquals(explanation, mapper.disclosureForFeedback(question));
            if (index < 19) fixture.coordinator().advance();
        }
        fixture.coordinator().complete();
        assertEquals(20, fixture.coordinator().session().orElseThrow().answers().size());
        assertEquals(first, context.publishedAssessmentQueryService().resolveHistoricalVersion(first.assessmentId(), first.versionId()));
    }

    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void examinationCompletesOrTimesOutOnceWithExactDeadlineCapturedOwnerAndProvenance(boolean timeout) throws Exception {
        var context = AuthoredRuntimeTestSupport.open(directory);
        var version = publish(context, AuthoredRuntimeTestSupport.advancedQuestions(context, 30, Optional.empty()),
                EXAMINATION_30, "Advanced examination");
        var user = context.userRepository().create(new NewUser("advanced-user", "Advanced learner",
                "fixture-password-hash", UserRole.USER, START));
        context.currentUserSession().login(AuthenticatedUser.from(user));
        var fixture = runtime(context);
        var configuration = fixture.selection().prepare(version, EUROPE, QuizMode.EXAMINATION, Optional.of(EXAMINATION_30));
        fixture.coordinator().configure(configuration);
        fixture.coordinator().start();
        assertEquals(START.plusSeconds(1800), fixture.coordinator().deadline().orElseThrow());
        assertEquals(30, fixture.coordinator().session().orElseThrow().questions().size());
        assertEquals(EUROPE, fixture.coordinator().executionDescriptor().orElseThrow().geographicScope());
        assertTrue(fixture.coordinator().session().orElseThrow().questions().stream()
                .allMatch(q -> ((QuizContent.AuthoredPrompt) q.subject()).explanation().isEmpty()));
        int answers = timeout ? 1 : 30;
        for (int index = 0; index < answers; index++) {
            var submission = fixture.coordinator().submitAnswer(fixture.coordinator().currentQuestion().correctAnswerId());
            assertInstanceOf(QuizAnswerSubmissionResult.Accepted.class, submission);
            if (index < answers - 1) fixture.coordinator().advance();
        }
        var active = fixture.coordinator().session().orElseThrow();
        var descriptor = fixture.coordinator().executionDescriptor().orElseThrow();
        fixture.coordinator().preflight(configuration);
        assertSame(active, fixture.coordinator().session().orElseThrow());
        assertSame(descriptor, fixture.coordinator().executionDescriptor().orElseThrow());
        assertEquals(START.plusSeconds(1800), fixture.coordinator().deadline().orElseThrow());
        context.currentUserSession().logout();
        if (timeout) {
            fixture.clock().advance(Duration.ofSeconds(1800));
            assertEquals(QuizCompletionReason.TIMED_OUT, fixture.coordinator().pollCompletion().orElseThrow().reason());
        } else {
            fixture.coordinator().complete();
        }
        var completion = fixture.coordinator().completion().orElseThrow();
        var saved = context.examResultService().saveExamResult(active.id(), completion, descriptor);
        assertEquals(saved, context.examResultService().saveExamResult(active.id(), completion, descriptor));
        assertEquals(user.id(), saved.userId());
        assertEquals(30, saved.totalQuestions());
        assertEquals(answers, saved.correctAnswers());
        assertEquals(version.versionId(), saved.assessmentProvenance().orElseThrow().versionId());
        assertEquals(AssessmentSource.AUTHORED, saved.assessmentSource());
        assertEquals(List.of(saved), context.resultRepository().findByUserId(user.id()));
    }

    @Test
    void startReresolvesExactPublicationAndScopeInsteadOfReusingAStaleSelection() throws Exception {
        var context = AuthoredRuntimeTestSupport.open(directory);
        var version = publish(context, AuthoredRuntimeTestSupport.advancedQuestions(context, 20, Optional.empty()), TRAINING_20, "Original");
        var fixture = runtime(context);
        var configuration = fixture.selection().prepare(version, EUROPE, QuizMode.TRAINING, Optional.of(TRAINING_20));
        assertThrows(QuestionSetProvisionException.class,
                () -> fixture.selection().prepare(version, ASIA, QuizMode.TRAINING, Optional.of(TRAINING_20)));
        context.adminAssessmentService().createNextDraft(version.assessmentId());
        context.adminAssessmentService().configureGeographicScope(version.assessmentId(), ASIA);
        var newer = context.adminAssessmentService().publish(version.assessmentId());
        fixture.coordinator().configure(configuration);
        assertEquals(VERSION_MISMATCH, assertThrows(QuestionSetProvisionException.class, fixture.coordinator()::start).reason());
        assertTrue(fixture.coordinator().session().isEmpty());
        assertEquals(List.of(), fixture.selection().list(EUROPE, QuizMode.TRAINING, Optional.of(TRAINING_20)));
        assertEquals(List.of(newer), fixture.selection().list(ASIA, QuizMode.TRAINING, Optional.of(TRAINING_20)));
        context.adminAssessmentService().archiveAssessment(version.assessmentId());
        assertEquals(ASSESSMENT_ARCHIVED, assertThrows(QuestionSetProvisionException.class,
                () -> fixture.selection().prepare(newer, ASIA, QuizMode.TRAINING, Optional.of(TRAINING_20))).reason());
        assertEquals(version, context.publishedAssessmentQueryService().resolveHistoricalVersion(version.assessmentId(), version.versionId()));
    }

    @Test
    void profilesRejectWrongCountsDurationsAndOptionShapeWithoutSubstitution() throws Exception {
        var context = AuthoredRuntimeTestSupport.open(directory);
        var questions = AuthoredRuntimeTestSupport.advancedQuestions(context, 30, Optional.empty());
        var shortForm = publish(context, questions.subList(0, 19), TRAINING_20, "Nineteen");
        var timedTraining = publish(context, questions.subList(0, 20), EXAMINATION_30, "Timed twenty");
        var untimedExam = publish(context, questions, TRAINING_20, "Untimed thirty");
        var bad = context.adminQuestionService().createDraftQuestion(new QuestionVersionInput(AuthoredQuestionType.THEORETICAL,
                "Three options", Optional.empty(), Optional.empty(), Optional.empty(),
                List.of(new QuestionOption("x", 0, "X", true, Optional.empty()),
                        new QuestionOption("y", 1, "Y", false, Optional.empty()),
                        new QuestionOption("z", 2, "Z", false, Optional.empty())),
                Optional.empty(), QuestionApplicability.globalNeutral()));
        context.adminQuestionService().activateQuestion(bad.questionId());
        var selected = new ArrayList<>(questions.subList(0, 19));
        selected.add(context.adminQuestionService().listQuestionVersions(bad.questionId()).getLast());
        var threeOptions = publish(context, selected, TRAINING_20, "Three-option form");
        var fixture = runtime(context);
        assertEquals(List.of(), fixture.selection().list(EUROPE, QuizMode.TRAINING, Optional.of(TRAINING_20)));
        assertEquals(List.of(), fixture.selection().list(EUROPE, QuizMode.EXAMINATION, Optional.of(EXAMINATION_30)));
        for (var form : List.of(shortForm, timedTraining, threeOptions)) {
            assertEquals(INVALID_SNAPSHOT, assertThrows(QuestionSetProvisionException.class,
                    () -> fixture.selection().prepare(form, EUROPE, QuizMode.TRAINING, Optional.of(TRAINING_20))).reason());
        }
        assertEquals(INVALID_SNAPSHOT, assertThrows(QuestionSetProvisionException.class,
                () -> fixture.selection().prepare(untimedExam, EUROPE, QuizMode.EXAMINATION, Optional.of(EXAMINATION_30))).reason());
        assertTrue(fixture.coordinator().session().isEmpty());
    }

    @Test
    void mediaFailureMakesFormUnavailableAndWorldContextKeepsThePublicationScope() throws Exception {
        var context = AuthoredRuntimeTestSupport.open(directory);
        var media = context.adminMediaService().importImage(AuthoredRuntimeTestSupport.image(directory.resolve("source.png")));
        var version = publish(context, AuthoredRuntimeTestSupport.advancedQuestions(context, 20, Optional.of(media.mediaId())), TRAINING_20, "Media form");
        var fixture = runtime(context);
        var configuration = fixture.selection().prepare(version, GeographicScope.world(), QuizMode.TRAINING, Optional.of(TRAINING_20));
        assertEquals(EUROPE, fixture.coordinator().preflight(configuration).executionDescriptor().geographicScope());
        var file = context.managedMediaResolver().resolve(media,
                ua.passporttrainer.media.ManagedMediaResolver.ChecksumPolicy.VERIFY_SHA256);
        Files.delete(file);
        assertEquals(List.of(), fixture.selection().list(EUROPE, QuizMode.TRAINING, Optional.of(TRAINING_20)));
        assertEquals(MISSING_MEDIA, assertThrows(QuestionSetProvisionException.class,
                () -> fixture.selection().prepare(version, EUROPE, QuizMode.TRAINING, Optional.of(TRAINING_20))).reason());
        fixture.coordinator().configure(configuration);
        assertEquals(MISSING_MEDIA, assertThrows(QuestionSetProvisionException.class, fixture.coordinator()::start).reason());
        assertTrue(fixture.coordinator().session().isEmpty());
    }

    private AssessmentVersion publish(ApplicationDatabaseContext context, List<QuestionVersion> questions,
                                      AdvancedAssessmentProfile profile, String title) {
        return AuthoredRuntimeTestSupport.publishAdvanced(context, questions, profile, EUROPE, title);
    }

    private Fixture runtime(ApplicationDatabaseContext context) {
        var clock = new MutableClock(START);
        var ids = new AtomicLong(100);
        var seeds = new AtomicLong(200);
        var coordinator = new QuizSessionCoordinator(new AuthoredQuestionSetProvider(context.publishedAssessmentQueryService(),
                context.mediaRepository(), context.managedMediaResolver(), new FileSystemPassportImageLocator(directory)),
                new QuizSessionLifecycleService(clock), () -> context.currentUserSession().currentUserIdOr(0),
                ids::incrementAndGet, seeds::incrementAndGet);
        return new Fixture(coordinator, new AuthoredAssessmentSelectionService(context.publishedAssessmentQueryService(), coordinator::preflight), clock, ids, seeds);
    }

    private record Fixture(QuizSessionCoordinator coordinator, AuthoredAssessmentSelectionService selection,
                           MutableClock clock, AtomicLong ids, AtomicLong seeds) { }
}
