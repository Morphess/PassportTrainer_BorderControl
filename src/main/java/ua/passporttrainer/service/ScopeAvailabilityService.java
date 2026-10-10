package ua.passporttrainer.service;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

import ua.passporttrainer.geography.GeographyRegistry;
import ua.passporttrainer.model.ContinentCode;
import ua.passporttrainer.model.GeneratedComponentDefinition;
import ua.passporttrainer.model.GeneratedExecutionDefinition;
import ua.passporttrainer.model.GeographicScope;
import ua.passporttrainer.model.GeographicScopePolicy;
import ua.passporttrainer.model.QuestionSetRequest;
import ua.passporttrainer.model.QuizCandidate;
import ua.passporttrainer.model.QuizMode;
import ua.passporttrainer.model.QuizGenerationFailureReason;
import ua.passporttrainer.model.QuizSessionConfiguration;
import ua.passporttrainer.repository.PassportRepository;

/** Stage 14I read-only boundary: counts are facts, generated availability uses real provisioning. */
public final class ScopeAvailabilityService {
    public record GeneratedAvailability(boolean available, Optional<QuizGenerationFailureReason> failure) {
        public GeneratedAvailability {
            Objects.requireNonNull(failure, "failure");
            if (available == failure.isPresent()) throw new IllegalArgumentException("Availability requires its failure reason");
        }
    }
    public record ScopeAvailability(GeographicScope scope, String registryRevision,
                                    int eligibleIssuerCount, int eligibleDocumentCount,
                                    boolean learningAvailable, GeneratedAvailability training,
                                    GeneratedAvailability generatedExamination, int launchablePublicationCount) {
        public ScopeAvailability {
            Objects.requireNonNull(scope, "scope");
            Objects.requireNonNull(registryRevision, "registryRevision");
            Objects.requireNonNull(training, "training");
            Objects.requireNonNull(generatedExamination, "generatedExamination");
            if (eligibleIssuerCount < 0 || eligibleDocumentCount < 0 || launchablePublicationCount < 0) {
                throw new IllegalArgumentException("Counts cannot be negative");
            }
        }
        public boolean examinationAvailable() {
            return generatedExamination.available() || launchablePublicationCount > 0;
        }
    }

    private final PassportRepository passportRepository;
    private final GeographyRegistry geographyRegistry;
    private final GeneratedQuestionSetProvider generatedProvider;
    private final PublishedAssessmentQueryService publishedQuery;
    private final TrainingConfigurationFactory trainingFactory;

    public ScopeAvailabilityService(PassportRepository passportRepository, GeographyRegistry geographyRegistry,
                                    GeneratedQuestionSetProvider generatedProvider,
                                    PublishedAssessmentQueryService publishedQuery,
                                    TrainingConfigurationFactory trainingFactory) {
        this.passportRepository = Objects.requireNonNull(passportRepository, "passportRepository");
        this.geographyRegistry = Objects.requireNonNull(geographyRegistry, "geographyRegistry");
        this.generatedProvider = Objects.requireNonNull(generatedProvider, "generatedProvider");
        this.publishedQuery = Objects.requireNonNull(publishedQuery, "publishedQuery");
        this.trainingFactory = Objects.requireNonNull(trainingFactory, "trainingFactory");
    }

    public List<GeographicScope> supportedScopes() {
        List<GeographicScope> scopes = new ArrayList<>(ContinentCode.values().length + 1);
        scopes.add(GeographicScope.world());
        for (ContinentCode code : ContinentCode.values()) scopes.add(GeographicScope.continent(code));
        return List.copyOf(scopes);
    }

    /** No sessions start here. Repository/unresolved-review failures propagate, never masquerade as zero content. */
    public ScopeAvailability findAvailability(GeographicScope scope) {
        Objects.requireNonNull(scope, "scope");
        GeographicScopePolicy policy = GeographicScopePolicy.forScope(scope);
        geographyRegistry.requirePolicy(scope, policy);
        List<QuizCandidate> candidates = geographyRegistry.filterEligibleCandidates(
                passportRepository.findQuizEligibleCandidates(), scope);
        Set<String> issuers = new HashSet<>();
        Set<String> documents = new HashSet<>();
        for (QuizCandidate candidate : candidates) {
            if (candidate.usable()) {
                issuers.add(candidate.entityId());
                documents.add(candidate.documentId());
            }
        }
        return new ScopeAvailability(scope, geographyRegistry.revision(), issuers.size(), documents.size(),
                !documents.isEmpty(), probe(trainingFactory.defaultConfiguration(), scope, policy),
                probe(GeneratedComponentDefinition.global(10).configuration(QuizMode.EXAMINATION), scope, policy),
                publishedQuery.listLaunchableAssessments(scope).size());
    }

    private GeneratedAvailability probe(QuizSessionConfiguration configuration, GeographicScope scope,
                                        GeographicScopePolicy policy) {
        try {
            generatedProvider.provide(new QuestionSetRequest(1L, 0L, configuration.mode(), 0L,
                    new GeneratedExecutionDefinition(configuration, scope, policy)));
            return new GeneratedAvailability(true, Optional.empty());
        } catch (QuizGenerationException failure) {
            return new GeneratedAvailability(false, Optional.of(failure.reason()));
        }
    }
}
