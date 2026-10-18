package ua.passporttrainer.service;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import ua.passporttrainer.model.PassportDocument;
import ua.passporttrainer.model.QuizCandidate;
import ua.passporttrainer.presentation.LearningDocumentPresentation;
import ua.passporttrainer.presentation.LearningEntityPresentation;
import ua.passporttrainer.repository.PassportRepository;
import ua.passporttrainer.model.LearningImage;
import ua.passporttrainer.model.GeographicScope;
import ua.passporttrainer.model.GeographicScopePolicy;

/** Full image-level passive Learning and explicitly separate quiz-only country summaries. */
public final class LearningService {

    private static final Comparator<QuizCandidate> CANDIDATE_ORDER = Comparator
            .comparing(QuizCandidate::entityDisplayName)
            .thenComparing(QuizCandidate::entityId)
            .thenComparingInt(candidate -> candidate.documentType().ordinal())
            .thenComparing(QuizCandidate::documentTitle)
            .thenComparing(QuizCandidate::documentId)
            .thenComparing(QuizCandidate::imageId);

    private final PassportRepository passportRepository;
    private final ua.passporttrainer.geography.GeographyRegistry geographyRegistry;

    public LearningService(PassportRepository passportRepository) {
        this(passportRepository, ua.passporttrainer.geography.GeographyRegistry.defaultRegistry());
    }

    public LearningService(PassportRepository passportRepository,
            ua.passporttrainer.geography.GeographyRegistry geographyRegistry) {
        this.passportRepository = Objects.requireNonNull(passportRepository, "passportRepository");
        this.geographyRegistry = Objects.requireNonNull(geographyRegistry, "geographyRegistry");
    }

    /** Every registered image, not deduplicated by document, hash or canonical representative. */
    public List<LearningDocumentPresentation> findImages(GeographicScope scope) {
        Objects.requireNonNull(scope, "scope");
        geographyRegistry.requirePolicy(scope, GeographicScopePolicy.forScope(scope));
        var allowed = scope.continentCode().map(geographyRegistry::entityIds);
        return passportRepository.findLearningImages().stream()
                .filter(image -> allowed.isEmpty() || allowed.orElseThrow().contains(image.entityId()))
                .sorted(Comparator.comparing(LearningImage::entityDisplayName)
                        .thenComparing(LearningImage::entityId)
                        .thenComparingInt(image -> image.documentType().ordinal())
                        .thenComparing(LearningImage::title)
                        .thenComparing(LearningImage::documentId)
                        .thenComparing(LearningImage::imageId))
                .map(image -> new LearningDocumentPresentation(image.entityId(), image.entityDisplayName(),
                        image.documentId(), image.imageId(), image.imageRelativePath(),
                        "documentType." + image.documentType().name(), image.title(), image.variant(),
                        image.canonicalDocumentId(), image.canonicalImageId(), image.entityReviewStatus(),
                        image.documentReviewStatus(), image.imageReviewStatus(), image.quizEnabled(),
                        geographyStatusKey(image.entityId())))
                .toList();
    }

    public List<LearningEntityPresentation> findEntities(GeographicScope scope) {
        Map<String, EntityAccumulator> entities = new LinkedHashMap<>();
        for (var image : findImages(scope)) entities.computeIfAbsent(image.entityId(),
                ignored -> new EntityAccumulator(image.entityId(), image.entityDisplayName())).documentCount++;
        return entities.values().stream().map(entity -> new LearningEntityPresentation(
                entity.entityId, entity.displayName, entity.documentCount)).toList();
    }

    public List<LearningDocumentPresentation> findDocuments(String entityId, GeographicScope scope) {
        Objects.requireNonNull(entityId, "entityId");
        if (entityId.isBlank()) throw new IllegalArgumentException("entityId must not be blank");
        return findImages(scope).stream().filter(image -> image.entityId().equals(entityId)).toList();
    }

    private String geographyStatusKey(String entityId) {
        return "learning.full.geography." + geographyRegistry.entry(entityId)
                .map(entry -> entry.review().name()).orElse("UNRESOLVED");
    }

    /** Quiz-only summary used by Training refinement and scored availability, not Learning visibility. */
    public List<LearningEntityPresentation> findEligibleEntities() {
        return findEligibleEntities(ua.passporttrainer.model.GeographicScope.world());
    }

    public List<LearningEntityPresentation> findEligibleEntities(ua.passporttrainer.model.GeographicScope scope) {
        Map<String, EntityAccumulator> entities = new LinkedHashMap<>();
        for (QuizCandidate candidate : eligibleDocuments(scope)) {
            entities.computeIfAbsent(
                    candidate.entityId(),
                    ignored -> new EntityAccumulator(candidate.entityId(), candidate.entityDisplayName())
            ).documentCount++;
        }

        List<LearningEntityPresentation> result = new ArrayList<>(entities.size());
        for (EntityAccumulator entity : entities.values()) {
            result.add(new LearningEntityPresentation(
                    entity.entityId,
                    entity.displayName,
                    entity.documentCount
            ));
        }
        return List.copyOf(result);
    }

    /** Quiz-only canonical document projection for eligibility audits; passive Learning uses findDocuments. */
    public List<LearningDocumentPresentation> findEligibleDocuments(String entityId) {
        return findEligibleDocuments(entityId, ua.passporttrainer.model.GeographicScope.world());
    }

    public List<LearningDocumentPresentation> findEligibleDocuments(String entityId,
            ua.passporttrainer.model.GeographicScope scope) {
        Objects.requireNonNull(entityId, "entityId");
        if (entityId.isBlank()) {
            throw new IllegalArgumentException("entityId must not be blank");
        }

        List<LearningDocumentPresentation> result = new ArrayList<>();
        for (QuizCandidate candidate : eligibleDocuments(scope)) {
            if (!candidate.entityId().equals(entityId)) {
                continue;
            }
            String variant = passportRepository.findById(candidate.documentId())
                    .map(PassportDocument::variant)
                    .orElse("");
            result.add(new LearningDocumentPresentation(
                    candidate.entityId(),
                    candidate.entityDisplayName(),
                    candidate.documentId(),
                    candidate.imageId(),
                    candidate.imageRelativePath(),
                    "documentType." + candidate.documentType().name(),
                    candidate.documentTitle(),
                    variant,
                    candidate.canonicalDocumentId(), candidate.canonicalImageId(),
                    candidate.entityReviewStatus(), candidate.documentReviewStatus(), candidate.imageReviewStatus(),
                    candidate.quizEligible(), geographyStatusKey(candidate.entityId())
            ));
        }
        return List.copyOf(result);
    }

    private List<QuizCandidate> eligibleDocuments(ua.passporttrainer.model.GeographicScope scope) {
        Objects.requireNonNull(scope, "scope");
        List<QuizCandidate> pool = passportRepository.findQuizEligibleCandidates();
        if (scope.continentCode().isPresent()) {
            if (!ua.passporttrainer.model.GeographicScopePolicy.forScope(scope).registryRevision()
                    .filter(geographyRegistry.revision()::equals).isPresent()) {
                throw new QuestionSetProvisionException(QuestionSetProvisionException.Reason.GEOGRAPHIC_SCOPE_FAILURE,
                        "Unsupported geography registry revision: " + geographyRegistry.revision());
            }
            try {
                pool = geographyRegistry.filterEligibleCandidates(pool, scope);
            } catch (ua.passporttrainer.geography.GeographyException cause) {
                throw new QuestionSetProvisionException(QuestionSetProvisionException.Reason.GEOGRAPHIC_SCOPE_FAILURE,
                        "Geographic Learning audit failed", cause);
            }
        }
        List<QuizCandidate> candidates = new ArrayList<>();
        for (QuizCandidate candidate : pool) {
            if (candidate.usable()) {
                candidates.add(candidate);
            }
        }
        candidates.sort(CANDIDATE_ORDER);

        Map<String, QuizCandidate> uniqueDocuments = new LinkedHashMap<>();
        for (QuizCandidate candidate : candidates) {
            uniqueDocuments.putIfAbsent(candidate.documentId(), candidate);
        }
        return List.copyOf(uniqueDocuments.values());
    }

    private static final class EntityAccumulator {

        private final String entityId;
        private final String displayName;
        private int documentCount;

        private EntityAccumulator(String entityId, String displayName) {
            this.entityId = entityId;
            this.displayName = displayName;
        }
    }
}
