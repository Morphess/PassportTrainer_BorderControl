package ua.passporttrainer.service;

import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Supplier;

import ua.passporttrainer.model.MediaMetadata;
import ua.passporttrainer.model.Question;
import ua.passporttrainer.model.QuestionLifecycleState;
import ua.passporttrainer.model.QuestionOption;
import ua.passporttrainer.model.QuestionVersion;
import ua.passporttrainer.repository.MediaRepository;
import ua.passporttrainer.repository.QuestionBankRepository;
import ua.passporttrainer.repository.QuestionRepository;
import ua.passporttrainer.repository.QuestionVersionRepository;
import ua.passporttrainer.security.AuthenticatedUser;

/** Authorization-aware application boundary for authored question foundations. */
public final class AdminQuestionService {

    private final AuthorizationService authorizationService;
    private final QuestionRepository questionRepository;
    private final QuestionVersionRepository versionRepository;
    private final QuestionBankRepository questionBankRepository;
    private final MediaRepository mediaRepository;
    private final QuestionValidationService validationService;
    private final Clock clock;
    private final Supplier<String> idSupplier;

    public AdminQuestionService(
            AuthorizationService authorizationService,
            QuestionRepository questionRepository,
            QuestionVersionRepository versionRepository,
            QuestionBankRepository questionBankRepository,
            MediaRepository mediaRepository,
            QuestionValidationService validationService,
            Clock clock,
            Supplier<String> idSupplier
    ) {
        this.authorizationService = Objects.requireNonNull(
                authorizationService, "authorizationService"
        );
        this.questionRepository = Objects.requireNonNull(
                questionRepository, "questionRepository"
        );
        this.versionRepository = Objects.requireNonNull(
                versionRepository, "versionRepository"
        );
        this.questionBankRepository = Objects.requireNonNull(
                questionBankRepository, "questionBankRepository"
        );
        this.mediaRepository = Objects.requireNonNull(mediaRepository, "mediaRepository");
        this.validationService = Objects.requireNonNull(
                validationService, "validationService"
        );
        this.clock = Objects.requireNonNull(clock, "clock");
        this.idSupplier = Objects.requireNonNull(idSupplier, "idSupplier");
    }

    /** Fails unless the current persisted principal is an active administrator. */
    public void requireAdminAccess() {
        authorizationService.requireAdmin();
    }

    public Question createDraftQuestion(QuestionVersionInput input) {
        AuthenticatedUser administrator = authorizationService.requireAdmin();
        validationService.validateVersionInput(input);
        requireAvailableMedia(input);
        Instant now = clock.instant();
        Question question = new Question(
                nextId("question"),
                QuestionLifecycleState.DRAFT,
                administrator.id(),
                now,
                now
        );
        QuestionVersion initialVersion = version(
                question.questionId(), 1, input, administrator.id(), now
        );
        validationService.validateInitialVersion(question, initialVersion);
        return questionBankRepository.create(question, initialVersion);
    }

    public Optional<Question> findQuestion(String questionId) {
        authorizationService.requireAdmin();
        return questionRepository.findById(questionId);
    }

    public List<Question> listQuestions() {
        authorizationService.requireAdmin();
        return questionRepository.findAll();
    }

    public Question activateQuestion(String questionId) {
        authorizationService.requireAdmin();
        Question question = requireQuestion(questionId);
        if (question.lifecycleState() == QuestionLifecycleState.ACTIVE) {
            return question;
        }
        validationService.requireTransition(
                question.lifecycleState(), QuestionLifecycleState.ACTIVE
        );
        validationService.nextVersionNumber(
                question, versionRepository.findByQuestionId(question.questionId())
        );
        return questionRepository.update(withState(question, QuestionLifecycleState.ACTIVE));
    }

    public Question archiveQuestion(String questionId) {
        authorizationService.requireAdmin();
        Question question = requireQuestion(questionId);
        if (question.lifecycleState() == QuestionLifecycleState.ARCHIVED) {
            return question;
        }
        validationService.requireTransition(
                question.lifecycleState(), QuestionLifecycleState.ARCHIVED
        );
        return questionRepository.update(withState(question, QuestionLifecycleState.ARCHIVED));
    }

    public QuestionVersion createNextVersion(
            String questionId,
            QuestionVersionInput input
    ) {
        AuthenticatedUser administrator = authorizationService.requireAdmin();
        validationService.validateVersionInput(input);
        Question question = requireQuestion(questionId);
        int versionNumber = validationService.nextVersionNumber(
                question, versionRepository.findByQuestionId(question.questionId())
        );
        requireAvailableMedia(input);
        Instant now = timestampNotBefore(question.updatedAt());
        Question updatedQuestion = new Question(
                question.questionId(),
                question.lifecycleState(),
                question.createdBy(),
                question.createdAt(),
                now
        );
        QuestionVersion version = version(
                question.questionId(), versionNumber, input, administrator.id(), now
        );
        return questionBankRepository.appendVersion(updatedQuestion, version);
    }

    public Optional<QuestionVersion> findQuestionVersion(String versionId) {
        authorizationService.requireAdmin();
        return versionRepository.findById(versionId);
    }

    public List<QuestionVersion> listQuestionVersions(String questionId) {
        authorizationService.requireAdmin();
        return versionRepository.findByQuestionId(questionId);
    }

    private Question requireQuestion(String questionId) {
        return questionRepository.findById(questionId).orElseThrow(() ->
                new IllegalArgumentException("Unknown authored question ID: " + questionId)
        );
    }

    private void requireAvailableMedia(QuestionVersionInput input) {
        requireAvailableMedia(input.mediaId(), "question version");
        for (QuestionOption option : input.options()) {
            requireAvailableMedia(option.mediaId(), "question option");
        }
    }

    private void requireAvailableMedia(Optional<String> mediaId, String owner) {
        if (mediaId.isEmpty()) {
            return;
        }
        String value = mediaId.get();
        MediaMetadata media = mediaRepository.findById(value).orElseThrow(() ->
                new IllegalArgumentException("Unknown " + owner + " media metadata ID: " + value)
        );
        if (media.archived()) {
            throw new IllegalStateException(
                    "Archived media cannot be linked to a new " + owner + ": " + media.mediaId()
            );
        }
    }

    private Question withState(Question question, QuestionLifecycleState target) {
        return new Question(
                question.questionId(),
                target,
                question.createdBy(),
                question.createdAt(),
                timestampNotBefore(question.updatedAt())
        );
    }

    private QuestionVersion version(
            String questionId,
            int versionNumber,
            QuestionVersionInput input,
            long createdBy,
            Instant createdAt
    ) {
        return new QuestionVersion(
                nextId("question-version"),
                questionId,
                versionNumber,
                input.questionType(),
                input.prompt(),
                input.instructions(),
                input.explanation(),
                input.difficulty(),
                input.mediaId(),
                input.options(),
                createdBy,
                createdAt,
                input.applicability()
        );
    }

    private Instant timestampNotBefore(Instant previous) {
        Instant now = clock.instant();
        return now.isBefore(previous) ? previous : now;
    }

    private String nextId(String namespace) {
        String token = Objects.requireNonNull(idSupplier.get(), "generated ID");
        if (token.isBlank()) {
            throw new IllegalStateException("Generated ID must not be blank");
        }
        return namespace + ":" + token;
    }
}
