package ua.passporttrainer.service;

import java.time.Duration;
import java.time.Instant;
import java.util.Objects;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.OptionalLong;
import java.util.function.LongSupplier;

import ua.passporttrainer.model.GeneratedExecutionDefinition;
import ua.passporttrainer.model.PublishedAssessmentExecutionDefinition;
import ua.passporttrainer.model.HybridAssessmentExecutionDefinition;
import ua.passporttrainer.model.QuestionSetExecutionDescriptor;
import ua.passporttrainer.model.QuestionSetRequest;
import ua.passporttrainer.model.QuizExecutionConfiguration;
import ua.passporttrainer.model.QuizAnswer;
import ua.passporttrainer.model.QuestionSet;
import ua.passporttrainer.model.QuizQuestion;
import ua.passporttrainer.model.QuizSession;
import ua.passporttrainer.model.QuizSessionLifecycle;
import ua.passporttrainer.model.QuizCompletionReason;
import ua.passporttrainer.model.QuizSessionCompletion;
import ua.passporttrainer.model.QuizMode;

/** Owns the single in-memory quiz session configured by the application. */
public final class QuizSessionCoordinator {

    /** Runtime identity used only when no local account is authenticated. */
    public static final long ANONYMOUS_USER_ID = 0L;

    private final QuestionSetProvider questionSetProvider;
    private final QuizSessionLifecycleService lifecycleService;
    private final LongSupplier userIdSupplier;
    private final LongSupplier sessionIdSupplier;
    private final LongSupplier randomSeedSupplier;

    private QuizExecutionConfiguration configuration;
    private QuizSessionLifecycle lifecycle;
    private QuizSession session;
    private int currentQuestionIndex = -1;
    private Long randomSeed;
    private QuestionSetExecutionDescriptor executionDescriptor;
    private Instant deadline;
    private Instant finalAnswerAcceptedAt;
    private QuizSessionCompletion completion;

    public QuizSessionCoordinator(
            QuestionSetProvider questionSetProvider,
            QuizSessionLifecycleService lifecycleService,
            LongSupplier userIdSupplier,
            LongSupplier sessionIdSupplier,
            LongSupplier randomSeedSupplier
    ) {
        this.questionSetProvider = Objects.requireNonNull(questionSetProvider, "questionSetProvider");
        this.lifecycleService = Objects.requireNonNull(lifecycleService, "lifecycleService");
        this.userIdSupplier = Objects.requireNonNull(userIdSupplier, "userIdSupplier");
        this.sessionIdSupplier = Objects.requireNonNull(sessionIdSupplier, "sessionIdSupplier");
        this.randomSeedSupplier = Objects.requireNonNull(randomSeedSupplier, "randomSeedSupplier");
    }

    /** Read-only provisioning: no session, owner/identity/seed supplier consumption, timer or lifecycle mutation. */
    public QuestionSet preflight(QuizExecutionConfiguration selected) {
        Objects.requireNonNull(selected, "selected");
        var request = new QuestionSetRequest(1L, ANONYMOUS_USER_ID, selected.mode(), 0L, selected.executionDefinition());
        QuestionSet questions = questionSetProvider.provide(request);
        validateQuestionSet(questions, request);
        return questions;
    }

    public synchronized void configure(QuizExecutionConfiguration acceptedConfiguration) {
        Objects.requireNonNull(acceptedConfiguration, "acceptedConfiguration");
        if (lifecycle == QuizSessionLifecycle.ACTIVE) {
            throw new IllegalStateException("Cannot replace configuration during an active session");
        }
        configuration = acceptedConfiguration;
        clearSession();
        lifecycle = QuizSessionLifecycle.CREATED;
    }

    public synchronized QuizSession start() {
        requireLifecycle(QuizSessionLifecycle.CREATED);
        long userId = userIdSupplier.getAsLong();
        if (userId < ANONYMOUS_USER_ID) {
            throw new IllegalStateException("Current user ID must not be negative");
        }
        long sessionId = sessionIdSupplier.getAsLong();
        long seed = randomSeedSupplier.getAsLong();
        QuestionSetRequest request = new QuestionSetRequest(
                sessionId, userId, configuration.mode(), seed, configuration.executionDefinition()
        );

        QuestionSet questionSet = questionSetProvider.provide(request);
        validateQuestionSet(questionSet, request);
        QuizSession started = lifecycleService.startSession(
                sessionId,
                userId,
                configuration.mode(),
                questionSet.questions()
        );
        Optional<Duration> duration = questionSet.executionDescriptor().policies().duration();
        Instant startedDeadline = started.mode() == QuizMode.EXAMINATION && duration.isPresent()
                ? started.startedAt().plus(duration.orElseThrow()) : null;
        session = started;
        currentQuestionIndex = 0;
        randomSeed = seed;
        executionDescriptor = questionSet.executionDescriptor();
        deadline = startedDeadline;
        lifecycle = QuizSessionLifecycle.ACTIVE;
        return started;
    }

    public synchronized QuizAnswerSubmissionResult submitAnswer(String selectedAnswerId) {
        Instant now = lifecycleService.instant();
        QuizSession activeSession = requireActiveSession(now);
        QuizQuestion question = activeSession.questions().get(currentQuestionIndex);
        session = lifecycleService.submitAnswer(activeSession, question.id(), selectedAnswerId, now);
        QuizAnswer acceptedAnswer = session.answers().getLast();
        int answeredCount = session.answers().size();
        int remainingCount = session.questions().size() - answeredCount;
        boolean completionReady = remainingCount == 0;
        if (completionReady) {
            finalAnswerAcceptedAt = now;
        }
        QuizModePolicy policy = QuizModePolicy.forMode(session.mode());
        if (policy.immediateCorrectnessFeedback()) {
            return new QuizAnswerSubmissionResult.Feedback(
                    acceptedAnswer.selectedAnswerId(),
                    acceptedAnswer.correct(),
                    question.correctAnswerId(),
                    answeredCount,
                    remainingCount,
                    completionReady
            );
        }
        return new QuizAnswerSubmissionResult.Accepted(
                acceptedAnswer.selectedAnswerId(),
                answeredCount,
                remainingCount,
                completionReady
        );
    }

    public synchronized QuizQuestion advance() {
        QuizSession activeSession = requireActiveSession();
        QuizQuestion current = activeSession.questions().get(currentQuestionIndex);
        boolean answered = false;
        for (QuizAnswer answer : activeSession.answers()) {
            if (answer.questionId() == current.id()) {
                answered = true;
                break;
            }
        }
        if (!answered) {
            throw new IllegalStateException("Current question must be answered before advancing");
        }
        if (currentQuestionIndex + 1 >= activeSession.questions().size()) {
            throw new IllegalStateException("The session has no next question");
        }
        currentQuestionIndex++;
        return activeSession.questions().get(currentQuestionIndex);
    }

    public synchronized QuizSession complete() {
        if (completion != null) {
            return completion.session();
        }
        Instant now = lifecycleService.instant();
        expireIfNecessary(now);
        if (completion != null) {
            return completion.session();
        }
        requireLifecycle(QuizSessionLifecycle.ACTIVE);
        completeAnswered(deadline == null ? now : finalAnswerAcceptedAt);
        return session;
    }

    public synchronized QuizSession restart() {
        if (session == null || lifecycle == QuizSessionLifecycle.CREATED) {
            throw new IllegalStateException("There is no session to restart");
        }
        clearSession();
        lifecycle = QuizSessionLifecycle.CREATED;
        return start();
    }

    public synchronized void abandon() {
        if (lifecycle == QuizSessionLifecycle.ACTIVE && deadline != null) {
            expireIfNecessary(lifecycleService.instant());
            if (completion != null) {
                return;
            }
        }
        clearSession();
        lifecycle = configuration == null ? null : QuizSessionLifecycle.CREATED;
    }

    public synchronized QuizQuestion currentQuestion() {
        QuizSession activeSession = requireActiveSession();
        return activeSession.questions().get(currentQuestionIndex);
    }

    public synchronized QuizSessionProgress progress() {
        if (session == null || lifecycle == QuizSessionLifecycle.CREATED) {
            throw new IllegalStateException("No session is available");
        }
        int answeredCount = session.answers().size();
        int remainingCount = session.questions().size() - answeredCount;
        return new QuizSessionProgress(
                currentQuestionIndex + 1,
                session.questions().size(),
                answeredCount,
                remainingCount,
                remainingCount == 0
        );
    }

    public synchronized OptionalInt visibleScore() {
        if (session == null || lifecycle == QuizSessionLifecycle.CREATED) {
            return OptionalInt.empty();
        }
        QuizModePolicy policy = QuizModePolicy.forMode(session.mode());
        boolean visible = lifecycle == QuizSessionLifecycle.COMPLETED
                ? policy.scoreAvailableAfterCompletion()
                : policy.scoreAvailableDuringSession();
        if (!visible) {
            return OptionalInt.empty();
        }
        int score = 0;
        for (QuizAnswer answer : session.answers()) {
            if (answer.correct()) {
                score++;
            }
        }
        return OptionalInt.of(score);
    }

    public synchronized Optional<QuizExecutionConfiguration> configuration() {
        return Optional.ofNullable(configuration);
    }

    public synchronized Optional<QuizSessionLifecycle> lifecycle() {
        return Optional.ofNullable(lifecycle);
    }

    public synchronized Optional<QuizSession> session() {
        return Optional.ofNullable(session);
    }

    public synchronized OptionalInt currentQuestionIndex() {
        return currentQuestionIndex < 0 ? OptionalInt.empty() : OptionalInt.of(currentQuestionIndex);
    }

    public synchronized OptionalLong randomSeed() {
        return randomSeed == null ? OptionalLong.empty() : OptionalLong.of(randomSeed);
    }

    public synchronized Optional<QuestionSetExecutionDescriptor> executionDescriptor() {
        return Optional.ofNullable(executionDescriptor);
    }

    public synchronized Optional<Instant> deadline() {
        return Optional.ofNullable(deadline);
    }

    public synchronized Optional<Duration> remainingTime() {
        if (deadline == null) {
            return Optional.empty();
        }
        if (completion != null) {
            return Optional.of(Duration.ZERO);
        }
        Duration remaining = Duration.between(lifecycleService.instant(), deadline);
        return Optional.of(remaining.isNegative() ? Duration.ZERO : remaining);
    }

    public synchronized Optional<QuizSessionCompletion> completion() {
        return Optional.ofNullable(completion);
    }

    /** Polling is runtime-authoritative and idempotent; UI does not compare clocks/deadlines. */
    public synchronized Optional<QuizSessionCompletion> pollCompletion() {
        if (lifecycle == QuizSessionLifecycle.ACTIVE && deadline != null) {
            expireIfNecessary(lifecycleService.instant());
        }
        return Optional.ofNullable(completion);
    }

    private void expireIfNecessary(Instant now) {
        if (lifecycle != QuizSessionLifecycle.ACTIVE || deadline == null || now.isBefore(deadline)) {
            return;
        }
        if (session.answers().size() == session.questions().size()) {
            // All answers won before expiry; a delayed Finish/poll cannot turn them into a timeout.
            completeAnswered(finalAnswerAcceptedAt);
        } else {
            completion = lifecycleService.completeTimedOutSession(session, deadline, now);
            session = completion.session();
            lifecycle = QuizSessionLifecycle.COMPLETED;
        }
    }

    private void completeAnswered(Instant completedAt) {
        session = lifecycleService.completeSession(session, completedAt);
        completion = new QuizSessionCompletion(
                session, QuizCompletionReason.ANSWERED, Optional.ofNullable(deadline)
        );
        lifecycle = QuizSessionLifecycle.COMPLETED;
    }

    private QuizSession requireActiveSession() {
        return requireActiveSession(deadline == null ? null : lifecycleService.instant());
    }

    private QuizSession requireActiveSession(Instant now) {
        expireIfNecessary(now);
        if (completion != null && completion.reason() == QuizCompletionReason.TIMED_OUT) {
            throw new QuizSessionTimedOutException();
        }
        requireLifecycle(QuizSessionLifecycle.ACTIVE);
        return session;
    }

    private void requireLifecycle(QuizSessionLifecycle expected) {
        if (configuration == null || lifecycle != expected) {
            throw new IllegalStateException("Quiz session must be " + expected);
        }
    }

    private void clearSession() {
        session = null;
        currentQuestionIndex = -1;
        randomSeed = null;
        executionDescriptor = null;
        deadline = null;
        finalAnswerAcceptedAt = null;
        completion = null;
    }

    private static void validateQuestionSet(
            QuestionSet questionSet,
            QuestionSetRequest request
    ) {
        Objects.requireNonNull(questionSet, "questionSet");
        QuestionSetExecutionDescriptor descriptor = questionSet.executionDescriptor();
        if (descriptor.source() != request.executionDefinition().source()) {
            throw new IllegalStateException("Question provider returned an incompatible source");
        }
        if (request.executionDefinition() instanceof GeneratedExecutionDefinition generated
                && questionSet.questions().size() != generated.configuration().questionCount()) {
            throw new IllegalStateException("Question provider returned an incompatible set");
        }
        if (request.executionDefinition() instanceof PublishedAssessmentExecutionDefinition published) {
            validatePublication(descriptor, published.assessmentId(), published.versionId());
        } else if (request.executionDefinition() instanceof ua.passporttrainer.model.ScopedPublishedAssessmentExecutionDefinition scoped) {
            validatePublication(descriptor, scoped.publication().assessmentId(), scoped.publication().versionId());
            if (scoped.selectedScope().continentCode().isPresent()
                    && !scoped.selectedScope().equals(descriptor.geographicScope())) {
                throw new IllegalStateException("Question provider returned an incompatible geographic scope");
            }
            scoped.profile().ifPresent(profile -> {
                if (profile.mode() != request.mode() || questionSet.questions().size() != profile.questionCount()
                        || !descriptor.policies().duration().equals(profile.duration())
                        || questionSet.questions().stream().anyMatch(question -> question.options().size() != 4)) {
                    throw new IllegalStateException("Question provider returned an incompatible advanced profile");
                }
            });
        } else if (request.executionDefinition() instanceof HybridAssessmentExecutionDefinition hybrid) {
            validatePublication(descriptor, hybrid.assessmentId(), hybrid.versionId());
        }
    }

    private static void validatePublication(QuestionSetExecutionDescriptor descriptor, String assessmentId, String versionId) {
        var provenance = descriptor.assessmentProvenance().orElseThrow();
        if (!provenance.assessmentId().equals(assessmentId) || !provenance.versionId().equals(versionId)) {
            throw new IllegalStateException("Question provider returned a different publication");
        }
    }
}
