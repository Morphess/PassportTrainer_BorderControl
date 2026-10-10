package ua.passporttrainer.service;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.Set;
import java.util.function.Supplier;

import ua.passporttrainer.media.ManagedMediaResolver;
import ua.passporttrainer.media.ManagedMediaResolver.ChecksumPolicy;
import ua.passporttrainer.model.AssessmentDefinition;
import ua.passporttrainer.model.AssessmentDraft;
import ua.passporttrainer.model.AssessmentDraftDefinition;
import ua.passporttrainer.model.AssessmentOrderingPolicy;
import ua.passporttrainer.model.AssessmentState;
import ua.passporttrainer.model.AssessmentVersion;
import ua.passporttrainer.model.GeneratedComponentDefinition;
import ua.passporttrainer.model.GeographicScope;
import ua.passporttrainer.model.GeographicScopePolicy;
import ua.passporttrainer.model.MediaMetadata;
import ua.passporttrainer.model.MediaReferenceType;
import ua.passporttrainer.model.Question;
import ua.passporttrainer.model.QuestionLifecycleState;
import ua.passporttrainer.model.QuestionOption;
import ua.passporttrainer.model.QuestionVersion;
import ua.passporttrainer.repository.AssessmentRepository;
import ua.passporttrainer.repository.MediaRepository;
import ua.passporttrainer.repository.QuestionRepository;
import ua.passporttrainer.repository.QuestionVersionRepository;
import ua.passporttrainer.security.AuthenticatedUser;

import static ua.passporttrainer.service.AssessmentPublicationException.Reason.ARCHIVED_MEDIA;
import static ua.passporttrainer.service.AssessmentPublicationException.Reason.DUPLICATE_QUESTION_VERSION;
import static ua.passporttrainer.service.AssessmentPublicationException.Reason.EMPTY_ASSESSMENT;
import static ua.passporttrainer.service.AssessmentPublicationException.Reason.INCOMPATIBLE_QUESTION_GEOGRAPHY;
import static ua.passporttrainer.service.AssessmentPublicationException.Reason.MISSING_MEDIA;
import static ua.passporttrainer.service.AssessmentPublicationException.Reason.MISSING_QUESTION;
import static ua.passporttrainer.service.AssessmentPublicationException.Reason.MISSING_QUESTION_VERSION;
import static ua.passporttrainer.service.AssessmentPublicationException.Reason.QUESTION_NOT_ACTIVE;
import static ua.passporttrainer.service.AssessmentPublicationException.Reason.UNRESOLVABLE_MEDIA;
import static ua.passporttrainer.service.AssessmentPublicationException.Reason.UNSUPPORTED_CATALOGUE_MEDIA;

/** ADMIN boundary for assessment drafts, publication preflight, and immutable versions. */
public final class AdminAssessmentService {

    private final AuthorizationService authorizationService;
    private final AssessmentRepository assessmentRepository;
    private final QuestionRepository questionRepository;
    private final QuestionVersionRepository questionVersionRepository;
    private final MediaRepository mediaRepository;
    private final ManagedMediaResolver mediaResolver;
    private final GeneratedComponentPreflight generatedPreflight;
    private final Clock clock;
    private final Supplier<String> idSupplier;

    public AdminAssessmentService(
            AuthorizationService authorizationService,
            AssessmentRepository assessmentRepository,
            QuestionRepository questionRepository,
            QuestionVersionRepository questionVersionRepository,
            MediaRepository mediaRepository,
            ManagedMediaResolver mediaResolver,
            Clock clock,
            Supplier<String> idSupplier,
            GeneratedComponentPreflight generatedPreflight
    ) {
        this.authorizationService = Objects.requireNonNull(
                authorizationService, "authorizationService"
        );
        this.assessmentRepository = Objects.requireNonNull(
                assessmentRepository, "assessmentRepository"
        );
        this.questionRepository = Objects.requireNonNull(
                questionRepository, "questionRepository"
        );
        this.questionVersionRepository = Objects.requireNonNull(
                questionVersionRepository, "questionVersionRepository"
        );
        this.mediaRepository = Objects.requireNonNull(mediaRepository, "mediaRepository");
        this.mediaResolver = Objects.requireNonNull(mediaResolver, "mediaResolver");
        this.generatedPreflight = Objects.requireNonNull(generatedPreflight, "generatedPreflight");
        this.clock = Objects.requireNonNull(clock, "clock");
        this.idSupplier = Objects.requireNonNull(idSupplier, "idSupplier");
    }

    /** Fails unless the current persisted principal is an active administrator. */
    public void requireAdminAccess() {
        authorizationService.requireAdmin();
    }

    public AssessmentDraftDefinition createDraftAssessment(
            String title,
            Optional<String> description
    ) {
        AuthenticatedUser administrator = authorizationService.requireAdmin();
        Instant now = clock.instant();
        AssessmentDefinition assessment = new AssessmentDefinition(
                nextId("assessment"),
                AssessmentState.DRAFT,
                title,
                description,
                administrator.id(),
                now,
                now
        );
        AssessmentDraft draft = new AssessmentDraft(
                assessment.assessmentId(),
                1,
                List.of(),
                AssessmentOrderingPolicy.FIXED,
                false,
                Optional.empty(),
                OptionalInt.empty(),
                administrator.id(),
                now,
                administrator.id(),
                now,
                Optional.empty(),
                GeographicScope.world(),
                GeographicScopePolicy.LEGACY_WORLD_V1
        );
        return assessmentRepository.createDraft(
                new AssessmentDraftDefinition(assessment, draft)
        );
    }

    public AssessmentDraftDefinition updateDraftMetadata(
            String assessmentId,
            String title,
            Optional<String> description
    ) {
        AuthenticatedUser administrator = authorizationService.requireAdmin();
        AssessmentDraftDefinition current = requireDraft(assessmentId);
        Instant now = timestampNotBefore(
                current.assessment().updatedAt(), current.draft().updatedAt()
        );
        AssessmentDefinition updatedAssessment = new AssessmentDefinition(
                current.assessment().assessmentId(),
                AssessmentState.DRAFT,
                title,
                description,
                current.assessment().createdBy(),
                current.assessment().createdAt(),
                now
        );
        return updateDraft(
                current,
                updatedAssessment,
                current.draft().questionVersionIds(),
                current.draft().orderingPolicy(),
                current.draft().randomizeOptions(),
                current.draft().duration(),
                current.draft().passThresholdPercent(),
                administrator.id(),
                now
        );
    }

    public AssessmentDraftDefinition selectQuestion(
            String assessmentId,
            String questionVersionId
    ) {
        AuthenticatedUser administrator = authorizationService.requireAdmin();
        AssessmentDraftDefinition current = requireDraft(assessmentId);
        QuestionVersion version = requireQuestionVersion(questionVersionId);
        requireActiveSourceQuestion(version);
        requireCompatibleGeography(version, current.draft().geographicScope());
        if (current.draft().questionVersionIds().contains(version.versionId())) {
            throw new IllegalArgumentException(
                    "Question version is already selected: " + version.versionId()
            );
        }
        List<String> selected = new ArrayList<>(current.draft().questionVersionIds());
        selected.add(version.versionId());
        Instant now = timestampNotBefore(
                current.assessment().updatedAt(), current.draft().updatedAt()
        );
        return updateDraft(
                current,
                withUpdatedAt(current.assessment(), now),
                selected,
                current.draft().orderingPolicy(),
                current.draft().randomizeOptions(),
                current.draft().duration(),
                current.draft().passThresholdPercent(),
                administrator.id(),
                now
        );
    }

    public AssessmentDraftDefinition removeQuestion(
            String assessmentId,
            String questionVersionId
    ) {
        AuthenticatedUser administrator = authorizationService.requireAdmin();
        AssessmentDraftDefinition current = requireDraft(assessmentId);
        List<String> selected = new ArrayList<>(current.draft().questionVersionIds());
        if (!selected.remove(questionVersionId)) {
            throw new IllegalArgumentException(
                    "Question version is not selected: " + questionVersionId
            );
        }
        Instant now = timestampNotBefore(
                current.assessment().updatedAt(), current.draft().updatedAt()
        );
        return updateDraft(
                current,
                withUpdatedAt(current.assessment(), now),
                selected,
                current.draft().orderingPolicy(),
                current.draft().randomizeOptions(),
                current.draft().duration(),
                current.draft().passThresholdPercent(),
                administrator.id(),
                now
        );
    }

    public AssessmentDraftDefinition reorderQuestions(
            String assessmentId,
            List<String> orderedQuestionVersionIds
    ) {
        AuthenticatedUser administrator = authorizationService.requireAdmin();
        AssessmentDraftDefinition current = requireDraft(assessmentId);
        List<String> ordered = List.copyOf(Objects.requireNonNull(
                orderedQuestionVersionIds, "orderedQuestionVersionIds"
        ));
        Set<String> currentIds = Set.copyOf(current.draft().questionVersionIds());
        Set<String> reorderedIds = new HashSet<>(ordered);
        if (ordered.size() != reorderedIds.size()
                || !reorderedIds.equals(currentIds)
                || ordered.size() != current.draft().questionVersionIds().size()) {
            throw new IllegalArgumentException(
                    "Reordered question versions must be an exact permutation of the draft"
            );
        }
        Instant now = timestampNotBefore(
                current.assessment().updatedAt(), current.draft().updatedAt()
        );
        return updateDraft(
                current,
                withUpdatedAt(current.assessment(), now),
                ordered,
                current.draft().orderingPolicy(),
                current.draft().randomizeOptions(),
                current.draft().duration(),
                current.draft().passThresholdPercent(),
                administrator.id(),
                now
        );
    }

    public AssessmentDraftDefinition configurePolicies(
            String assessmentId,
            AssessmentOrderingPolicy orderingPolicy,
            boolean randomizeOptions,
            Optional<Duration> duration,
            OptionalInt passThresholdPercent
    ) {
        AuthenticatedUser administrator = authorizationService.requireAdmin();
        AssessmentDraftDefinition current = requireDraft(assessmentId);
        Instant now = timestampNotBefore(
                current.assessment().updatedAt(), current.draft().updatedAt()
        );
        return updateDraft(
                current,
                withUpdatedAt(current.assessment(), now),
                current.draft().questionVersionIds(),
                orderingPolicy,
                randomizeOptions,
                duration,
                passThresholdPercent,
                administrator.id(),
                now
        );
    }

    public AssessmentDraftDefinition previewDraftDefinition(String assessmentId) {
        authorizationService.requireAdmin();
        return assessmentRepository.findDraftByAssessmentId(assessmentId).orElseThrow(() ->
                new IllegalStateException(
                        "Assessment has no retained draft definition: " + assessmentId
                )
        );
    }

    public Optional<AssessmentDraftDefinition> findRetainedDraft(String assessmentId) {
        authorizationService.requireAdmin();
        return assessmentRepository.findDraftByAssessmentId(assessmentId);
    }

    public AssessmentDraftDefinition configureGeographicScope(
            String assessmentId, GeographicScope scope
    ) {
        AuthenticatedUser administrator = authorizationService.requireAdmin();
        Objects.requireNonNull(scope, "scope");
        AssessmentDraftDefinition current = requireDraft(assessmentId);
        Instant now = timestampNotBefore(current.assessment().updatedAt(), current.draft().updatedAt());
        AssessmentDraft previous = current.draft();
        AssessmentDraft updated = new AssessmentDraft(
                previous.assessmentId(), previous.versionNumber(), previous.questionVersionIds(),
                previous.orderingPolicy(), previous.randomizeOptions(), previous.duration(),
                previous.passThresholdPercent(), previous.createdBy(), previous.createdAt(),
                administrator.id(), now, previous.generatedComponent(),
                scope, GeographicScopePolicy.forScope(scope)
        );
        return assessmentRepository.updateDraft(current,
                new AssessmentDraftDefinition(withUpdatedAt(current.assessment(), now), updated));
    }

    public AssessmentDraftDefinition configureGeneratedComponent(
            String assessmentId, Optional<GeneratedComponentDefinition> generatedComponent
    ) {
        AuthenticatedUser administrator = authorizationService.requireAdmin();
        Objects.requireNonNull(generatedComponent, "generatedComponent");
        AssessmentDraftDefinition current = requireDraft(assessmentId);
        Instant now = timestampNotBefore(current.assessment().updatedAt(), current.draft().updatedAt());
        AssessmentDraft previous = current.draft();
        AssessmentDraft updated = new AssessmentDraft(
                previous.assessmentId(), previous.versionNumber(), previous.questionVersionIds(),
                previous.orderingPolicy(), previous.randomizeOptions(), previous.duration(),
                previous.passThresholdPercent(), previous.createdBy(), previous.createdAt(),
                administrator.id(), now, generatedComponent,
                previous.geographicScope(), previous.scopePolicy()
        );
        return assessmentRepository.updateDraft(current,
                new AssessmentDraftDefinition(withUpdatedAt(current.assessment(), now), updated));
    }

    public AssessmentVersion publish(String assessmentId) {
        AuthenticatedUser administrator = authorizationService.requireAdmin();
        AssessmentDraftDefinition draftDefinition = requireDraft(assessmentId);
        preflight(draftDefinition.draft());
        Instant publishedAt = timestampNotBefore(
                draftDefinition.assessment().updatedAt(),
                draftDefinition.draft().updatedAt(),
                draftDefinition.draft().createdAt()
        );
        AssessmentVersion version = new AssessmentVersion(
                nextId("assessment-version"),
                draftDefinition.assessment().assessmentId(),
                draftDefinition.draft().versionNumber(),
                draftDefinition.assessment().title(),
                draftDefinition.assessment().description(),
                draftDefinition.draft().questionVersionIds(),
                draftDefinition.draft().questionVersionIds().size(),
                draftDefinition.draft().orderingPolicy(),
                draftDefinition.draft().randomizeOptions(),
                draftDefinition.draft().duration(),
                draftDefinition.draft().passThresholdPercent(),
                draftDefinition.draft().createdBy(),
                draftDefinition.draft().createdAt(),
                administrator.id(),
                publishedAt,
                draftDefinition.draft().generatedComponent(),
                draftDefinition.draft().geographicScope(),
                draftDefinition.draft().scopePolicy()
        );
        AssessmentDefinition publishedAssessment = new AssessmentDefinition(
                draftDefinition.assessment().assessmentId(),
                AssessmentState.PUBLISHED,
                draftDefinition.assessment().title(),
                draftDefinition.assessment().description(),
                draftDefinition.assessment().createdBy(),
                draftDefinition.assessment().createdAt(),
                publishedAt
        );
        return assessmentRepository.publish(
                draftDefinition, publishedAssessment, version
        );
    }

    public AssessmentDraftDefinition createNextDraft(String assessmentId) {
        AuthenticatedUser administrator = authorizationService.requireAdmin();
        AssessmentDefinition published = requireAssessment(assessmentId);
        if (published.state() != AssessmentState.PUBLISHED) {
            throw new IllegalStateException(
                    "Only a published assessment can start a next draft"
            );
        }
        List<AssessmentVersion> versions = assessmentRepository
                .findVersionsByAssessmentId(assessmentId);
        if (versions.isEmpty()) {
            throw new IllegalStateException(
                    "Published assessment has no immutable version: " + assessmentId
            );
        }
        AssessmentVersion latest = versions.getLast();
        Instant now = timestampNotBefore(published.updatedAt(), latest.publishedAt());
        AssessmentDefinition draftAssessment = new AssessmentDefinition(
                published.assessmentId(),
                AssessmentState.DRAFT,
                latest.title(),
                latest.description(),
                published.createdBy(),
                published.createdAt(),
                now
        );
        AssessmentDraft draft = new AssessmentDraft(
                published.assessmentId(),
                latest.versionNumber() + 1,
                latest.questionVersionIds(),
                latest.orderingPolicy(),
                latest.randomizeOptions(),
                latest.duration(),
                latest.passThresholdPercent(),
                administrator.id(),
                now,
                administrator.id(),
                now,
                latest.generatedComponent(),
                latest.geographicScope(),
                latest.scopePolicy()
        );
        return assessmentRepository.createNextDraft(
                published,
                new AssessmentDraftDefinition(draftAssessment, draft)
        );
    }

    public AssessmentDefinition archiveAssessment(String assessmentId) {
        authorizationService.requireAdmin();
        AssessmentDefinition assessment = requireAssessment(assessmentId);
        if (assessment.state() == AssessmentState.ARCHIVED) {
            return assessment;
        }
        AssessmentDefinition archived = new AssessmentDefinition(
                assessment.assessmentId(),
                AssessmentState.ARCHIVED,
                assessment.title(),
                assessment.description(),
                assessment.createdBy(),
                assessment.createdAt(),
                timestampNotBefore(assessment.updatedAt())
        );
        return assessmentRepository.archive(assessment, archived);
    }

    public Optional<AssessmentDefinition> findAssessment(String assessmentId) {
        authorizationService.requireAdmin();
        return assessmentRepository.findById(assessmentId);
    }

    public List<AssessmentDefinition> listAssessments() {
        authorizationService.requireAdmin();
        return assessmentRepository.findAll();
    }

    public Optional<AssessmentVersion> findVersion(String versionId) {
        authorizationService.requireAdmin();
        return assessmentRepository.findVersionById(versionId);
    }

    public List<AssessmentVersion> listVersions(String assessmentId) {
        authorizationService.requireAdmin();
        return assessmentRepository.findVersionsByAssessmentId(assessmentId);
    }

    public Optional<QuestionVersion> findQuestionVersion(String questionVersionId) {
        authorizationService.requireAdmin();
        return questionVersionRepository.findById(questionVersionId);
    }


    /** Returns the latest immutable version of each ACTIVE authored question. */
    public List<QuestionVersion> listSelectableQuestionVersions() {
        authorizationService.requireAdmin();
        return listSelectableQuestionVersions(GeographicScope.world());
    }

    public List<QuestionVersion> listSelectableQuestionVersions(GeographicScope scope) {
        authorizationService.requireAdmin();
        Objects.requireNonNull(scope, "scope");
        List<QuestionVersion> selectable = new ArrayList<>();
        for (Question question : questionRepository.findAll()) {
            if (question.lifecycleState() != QuestionLifecycleState.ACTIVE) {
                continue;
            }
            List<QuestionVersion> versions = questionVersionRepository.findByQuestionId(
                    question.questionId()
            );
            if (!versions.isEmpty() && versions.getLast().applicability().compatibleWith(scope)) {
                selectable.add(versions.getLast());
            }
        }
        return List.copyOf(selectable);
    }

    private AssessmentDraftDefinition updateDraft(
            AssessmentDraftDefinition current,
            AssessmentDefinition assessment,
            List<String> questionVersionIds,
            AssessmentOrderingPolicy orderingPolicy,
            boolean randomizeOptions,
            Optional<Duration> duration,
            OptionalInt passThresholdPercent,
            long updatedBy,
            Instant updatedAt
    ) {
        AssessmentDraft previous = current.draft();
        AssessmentDraft updatedDraft = new AssessmentDraft(
                previous.assessmentId(),
                previous.versionNumber(),
                questionVersionIds,
                orderingPolicy,
                randomizeOptions,
                duration,
                passThresholdPercent,
                previous.createdBy(),
                previous.createdAt(),
                updatedBy,
                updatedAt,
                previous.generatedComponent(),
                previous.geographicScope(),
                previous.scopePolicy()
        );
        return assessmentRepository.updateDraft(
                current,
                new AssessmentDraftDefinition(assessment, updatedDraft)
        );
    }

    private void preflight(AssessmentDraft draft) {
        if (draft.questionVersionIds().isEmpty()) {
            throw new AssessmentPublicationException(
                    EMPTY_ASSESSMENT,
                    "Assessment must contain at least one question before publication"
            );
        }
        Set<String> unique = new HashSet<>();
        for (String versionId : draft.questionVersionIds()) {
            if (!unique.add(versionId)) {
                throw new AssessmentPublicationException(
                        DUPLICATE_QUESTION_VERSION,
                        "Assessment contains duplicate question version: " + versionId
                );
            }
            QuestionVersion version = questionVersionRepository.findById(versionId)
                    .orElseThrow(() -> new AssessmentPublicationException(
                            MISSING_QUESTION_VERSION,
                            "Assessment question version is missing: " + versionId
                    ));
            Question question = questionRepository.findById(version.questionId())
                    .orElseThrow(() -> new AssessmentPublicationException(
                            MISSING_QUESTION,
                            "Source question is missing: " + version.questionId()
                    ));
            if (question.lifecycleState() != QuestionLifecycleState.ACTIVE) {
                throw new AssessmentPublicationException(
                        QUESTION_NOT_ACTIVE,
                        "Source question is not ACTIVE: " + question.questionId()
                );
            }
            requireCompatibleGeography(version, draft.geographicScope());
            validateMedia(version.mediaId(), version.versionId());
            for (QuestionOption option : version.options()) {
                validateMedia(option.mediaId(), version.versionId() + "/" + option.optionId());
            }
        }
        draft.generatedComponent().ifPresent(component ->
                generatedPreflight.validate(component, draft.geographicScope(), draft.scopePolicy()));
    }

    private static void requireCompatibleGeography(QuestionVersion version, GeographicScope scope) {
        if (!version.applicability().compatibleWith(scope)) {
            throw new AssessmentPublicationException(
                    INCOMPATIBLE_QUESTION_GEOGRAPHY,
                    "Question version is incompatible with assessment geography: " + version.versionId()
            );
        }
    }

    private void validateMedia(Optional<String> mediaId, String owner) {
        if (mediaId.isEmpty()) {
            return;
        }
        String id = mediaId.orElseThrow();
        MediaMetadata media = mediaRepository.findById(id).orElseThrow(() ->
                new AssessmentPublicationException(
                        MISSING_MEDIA,
                        "Referenced media metadata is missing for " + owner + ": " + id
                )
        );
        if (media.archived()) {
            throw new AssessmentPublicationException(
                    ARCHIVED_MEDIA,
                    "Referenced media is archived for " + owner + ": " + id
            );
        }
        if (media.referenceType() != MediaReferenceType.UPLOADED_FILE) {
            throw new AssessmentPublicationException(
                    UNSUPPORTED_CATALOGUE_MEDIA,
                    "Catalogue media cannot be published without a catalogue selection boundary: "
                            + id
            );
        }
        try {
            mediaResolver.resolve(media, ChecksumPolicy.VERIFY_SHA256);
        } catch (RuntimeException exception) {
            throw new AssessmentPublicationException(
                    UNRESOLVABLE_MEDIA,
                    "Referenced managed media cannot be resolved for " + owner + ": " + id,
                    exception
            );
        }
    }

    private QuestionVersion requireQuestionVersion(String questionVersionId) {
        Objects.requireNonNull(questionVersionId, "questionVersionId");
        return questionVersionRepository.findById(questionVersionId).orElseThrow(() ->
                new IllegalArgumentException(
                        "Unknown authored question version ID: " + questionVersionId
                )
        );
    }

    private void requireActiveSourceQuestion(QuestionVersion version) {
        Question question = questionRepository.findById(version.questionId()).orElseThrow(() ->
                new IllegalArgumentException(
                        "Unknown source question ID: " + version.questionId()
                )
        );
        if (question.lifecycleState() != QuestionLifecycleState.ACTIVE) {
            throw new IllegalStateException(
                    "Only ACTIVE questions can be selected: " + question.questionId()
            );
        }
    }

    private AssessmentDraftDefinition requireDraft(String assessmentId) {
        AssessmentDraftDefinition definition = assessmentRepository
                .findDraftByAssessmentId(assessmentId)
                .orElseThrow(() -> new IllegalStateException(
                        "Assessment has no editable draft: " + assessmentId
                ));
        if (definition.assessment().state() != AssessmentState.DRAFT) {
            throw new IllegalStateException(
                    "Archived assessment draft is read-only: " + assessmentId
            );
        }
        return definition;
    }

    private AssessmentDefinition requireAssessment(String assessmentId) {
        return assessmentRepository.findById(assessmentId).orElseThrow(() ->
                new IllegalArgumentException(
                        "Unknown authored assessment ID: " + assessmentId
                )
        );
    }

    private static AssessmentDefinition withUpdatedAt(
            AssessmentDefinition assessment,
            Instant updatedAt
    ) {
        return new AssessmentDefinition(
                assessment.assessmentId(),
                assessment.state(),
                assessment.title(),
                assessment.description(),
                assessment.createdBy(),
                assessment.createdAt(),
                updatedAt
        );
    }

    private Instant timestampNotBefore(Instant... previousValues) {
        Instant timestamp = clock.instant();
        for (Instant previous : previousValues) {
            if (timestamp.isBefore(previous)) {
                timestamp = previous;
            }
        }
        return timestamp;
    }

    private String nextId(String namespace) {
        String token = Objects.requireNonNull(idSupplier.get(), "generated ID");
        if (token.isBlank()) {
            throw new IllegalStateException("Generated ID must not be blank");
        }
        return namespace + ":" + token;
    }
}
