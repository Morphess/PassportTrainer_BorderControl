package ua.passporttrainer.service;

import java.net.URI;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

import ua.passporttrainer.image.ImageLocationException;
import ua.passporttrainer.image.PassportImageLocator;
import ua.passporttrainer.media.ManagedMediaResolutionException;
import ua.passporttrainer.media.ManagedMediaResolver;
import ua.passporttrainer.model.AssessmentOrderingPolicy;
import ua.passporttrainer.model.AssessmentVersion;
import ua.passporttrainer.model.MediaMetadata;
import ua.passporttrainer.model.PublishedAssessmentExecutionDefinition;
import ua.passporttrainer.model.QuestionOption;
import ua.passporttrainer.model.QuestionSet;
import ua.passporttrainer.model.QuestionSetExecutionDescriptor;
import ua.passporttrainer.model.QuestionSetRequest;
import ua.passporttrainer.model.QuestionVersion;
import ua.passporttrainer.model.QuizContent;
import ua.passporttrainer.model.QuizQuestion;
import ua.passporttrainer.model.QuizQuestionType;
import ua.passporttrainer.model.ResolvedRuntimeMedia;
import ua.passporttrainer.repository.MediaRepository;
import ua.passporttrainer.repository.RepositoryAccessException;

import static ua.passporttrainer.service.QuestionSetProvisionException.Reason.INVALID_CATALOGUE_REFERENCE;
import static ua.passporttrainer.service.QuestionSetProvisionException.Reason.INVALID_MEDIA_METADATA;
import static ua.passporttrainer.service.QuestionSetProvisionException.Reason.INVALID_SNAPSHOT;
import static ua.passporttrainer.service.QuestionSetProvisionException.Reason.MEDIA_CHECKSUM_MISMATCH;
import static ua.passporttrainer.service.QuestionSetProvisionException.Reason.MEDIA_CONTAINMENT;
import static ua.passporttrainer.service.QuestionSetProvisionException.Reason.MISSING_MEDIA;
import static ua.passporttrainer.service.QuestionSetProvisionException.Reason.REPOSITORY_FAILURE;
import static ua.passporttrainer.service.QuestionSetProvisionException.Reason.UNSUPPORTED_MEDIA_REFERENCE;
import static ua.passporttrainer.service.QuestionSetProvisionException.Reason.UNSUPPORTED_SOURCE;

/** Projects an exact immutable publication into transient runtime questions after full preflight. */
public final class AuthoredQuestionSetProvider implements QuestionSetProvider {
    private final PublishedAssessmentQueryService assessments;
    private final MediaRepository mediaRepository;
    private final ManagedMediaResolver managedMediaResolver;
    private final PassportImageLocator catalogueImages;

    public AuthoredQuestionSetProvider(
            PublishedAssessmentQueryService assessments, MediaRepository mediaRepository,
            ManagedMediaResolver managedMediaResolver, PassportImageLocator catalogueImages
    ) {
        this.assessments = Objects.requireNonNull(assessments, "assessments");
        this.mediaRepository = Objects.requireNonNull(mediaRepository, "mediaRepository");
        this.managedMediaResolver = Objects.requireNonNull(managedMediaResolver, "managedMediaResolver");
        this.catalogueImages = Objects.requireNonNull(catalogueImages, "catalogueImages");
    }

    @Override
    public QuestionSet provide(QuestionSetRequest request) {
        Objects.requireNonNull(request, "request");
        PublishedAssessmentExecutionDefinition published;
        var scoped = request.executionDefinition() instanceof ua.passporttrainer.model.ScopedPublishedAssessmentExecutionDefinition value
                ? value : null;
        if (scoped != null) {
            published = scoped.publication();
            if (scoped.profile().isPresent() && scoped.profile().orElseThrow().mode() != request.mode()) {
                throw new QuestionSetProvisionException(INVALID_SNAPSHOT, "Advanced profile does not match execution mode");
            }
        } else if (request.executionDefinition() instanceof PublishedAssessmentExecutionDefinition value) {
            published = value;
        } else {
            throw new QuestionSetProvisionException(UNSUPPORTED_SOURCE, "Authored provider requires a publication");
        }
        try {
            AssessmentVersion version = scoped == null
                    ? assessments.resolveLaunchableVersion(published.assessmentId(), published.versionId())
                    : assessments.resolveLaunchableVersion(published.assessmentId(), published.versionId(), scoped.selectedScope());
            if (scoped != null && request.mode() == ua.passporttrainer.model.QuizMode.TRAINING && version.duration().isPresent()) {
                throw new QuestionSetProvisionException(INVALID_SNAPSHOT, "Selected Training publication must be untimed");
            }
            if (version.generatedComponent().isPresent()) {
                throw new QuestionSetProvisionException(UNSUPPORTED_SOURCE, "Hybrid publication requires the Hybrid provider");
            }
            return provideComponent(request, version, true);
        } catch (RepositoryAccessException failure) {
            throw new QuestionSetProvisionException(REPOSITORY_FAILURE, "Published content could not be read", failure);
        }
    }

    /** Hybrid keeps persisted authored order and reuses the same media/content/option projection. */
    QuestionSet provideComponent(QuestionSetRequest request, AssessmentVersion version, boolean orderQuestions) {
        try {
            List<QuestionVersion> ordered = assessments.loadQuestionVersions(version);
            if (request.executionDefinition() instanceof ua.passporttrainer.model.ScopedPublishedAssessmentExecutionDefinition scoped
                    && scoped.profile().isPresent()) {
                scoped.profile().orElseThrow().validate(version, ordered);
            }
            for (QuestionVersion question : ordered) {
                if (!question.applicability().compatibleWith(version.geographicScope())) {
                    throw new QuestionSetProvisionException(
                            QuestionSetProvisionException.Reason.GEOGRAPHIC_SCOPE_FAILURE,
                            "Published question is incompatible with publication scope: " + question.versionId());
                }
            }
            if (orderQuestions && version.orderingPolicy() == AssessmentOrderingPolicy.SEEDED_RANDOM) {
                ordered = new ArrayList<>(ordered);
                AuthoredOrdering.shuffle(ordered, AuthoredOrdering.seed(
                        request.randomSeed(), AuthoredOrdering.QUESTIONS, version.versionId()
                ));
            }
            // Provision-local cache: a shared prompt/option image is verified once, never across sessions.
            Map<String, ResolvedRuntimeMedia> resolvedMedia = new HashMap<>();
            Map<Long, String> origins = new LinkedHashMap<>();
            List<QuizQuestion> questions = new ArrayList<>(ordered.size());
            for (QuestionVersion question : ordered) {
                long runtimeId = questions.size() + 1L;
                String prompt = question.prompt();
                if (question.instructions().isPresent()) {
                    prompt += "\n" + question.instructions().orElseThrow();
                }
                QuizContent.AuthoredPrompt subject = new QuizContent.AuthoredPrompt(
                        "prompt:" + runtimeId, prompt, resolveMedia(question.mediaId(), resolvedMedia),
                        request.mode() == ua.passporttrainer.model.QuizMode.TRAINING ? question.explanation() : Optional.empty()
                );
                List<QuizContent> options = new ArrayList<>(question.options().size());
                String correctId = null;
                for (QuestionOption option : question.options()) {
                    // Runtime option identities depend on persisted order, not persistent IDs or shuffle order.
                    String optionId = "option:" + (option.displayOrder() + 1);
                    options.add(new QuizContent.AuthoredOption(
                            optionId, option.text(), resolveMedia(option.mediaId(), resolvedMedia)
                    ));
                    if (option.correct()) {
                        correctId = optionId;
                    }
                }
                if (version.randomizeOptions()) {
                    AuthoredOrdering.shuffle(options, AuthoredOrdering.seed(
                            request.randomSeed(), AuthoredOrdering.OPTIONS, question.versionId()
                    ));
                }
                questions.add(new QuizQuestion(runtimeId, QuizQuestionType.AUTHORED_MULTIPLE_CHOICE,
                        subject, options, correctId));
                origins.put(runtimeId, question.versionId());
            }
            return new QuestionSet(questions, QuestionSetExecutionDescriptor.authored(version, origins));
        } catch (RepositoryAccessException failure) {
            throw new QuestionSetProvisionException(REPOSITORY_FAILURE, "Published content could not be read", failure);
        } catch (IllegalArgumentException failure) {
            throw new QuestionSetProvisionException(INVALID_SNAPSHOT, "Published runtime content is invalid", failure);
        }
    }

    private Optional<ResolvedRuntimeMedia> resolveMedia(
            Optional<String> mediaId, Map<String, ResolvedRuntimeMedia> cache
    ) {
        return mediaId.map(id -> cache.computeIfAbsent(id, this::resolveMedia));
    }

    private ResolvedRuntimeMedia resolveMedia(String id) {
        MediaMetadata media = mediaRepository.findById(id).orElseThrow(() ->
                new QuestionSetProvisionException(MISSING_MEDIA, "Media metadata is missing: " + id));
        if (!media.mediaId().equals(id)
                || (!media.mimeType().equals("image/png") && !media.mimeType().equals("image/jpeg"))) {
            throw new QuestionSetProvisionException(INVALID_MEDIA_METADATA, "Unsupported image metadata: " + id);
        }
        URI location;
        switch (media.referenceType()) {
            case UPLOADED_FILE -> {
                try {
                    location = managedMediaResolver.resolve(
                            media, ManagedMediaResolver.ChecksumPolicy.VERIFY_SHA256
                    ).toUri();
                } catch (ManagedMediaResolutionException failure) {
                    var reason = switch (failure.reason()) {
                        case MISSING_FILE -> MISSING_MEDIA;
                        case INVALID_METADATA -> INVALID_MEDIA_METADATA;
                        case INVALID_REFERENCE -> MEDIA_CONTAINMENT;
                        case CHECKSUM_MISMATCH -> MEDIA_CHECKSUM_MISMATCH;
                    };
                    throw new QuestionSetProvisionException(reason, "Managed media preflight failed: " + id, failure);
                }
            }
            case PASSPORT_CATALOGUE -> {
                try {
                    location = catalogueImages.locate(media.reference());
                } catch (ImageLocationException | IllegalArgumentException failure) {
                    throw new QuestionSetProvisionException(INVALID_CATALOGUE_REFERENCE,
                            "Catalogue media preflight failed: " + id, failure);
                }
            }
            default -> throw new QuestionSetProvisionException(UNSUPPORTED_MEDIA_REFERENCE,
                    "Unsupported media reference: " + id);
        }
        try {
            return new ResolvedRuntimeMedia(media.referenceType(), id, media.mimeType(),
                    media.widthPixels(), media.heightPixels(), location);
        } catch (IllegalArgumentException failure) {
            throw new QuestionSetProvisionException(INVALID_MEDIA_METADATA, "Invalid resolved media: " + id, failure);
        }
    }
}
