package ua.passporttrainer.model;

import java.util.HashSet;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

/** Source-authoritative metadata kept alongside runtime questions, not persisted per question. */
public record QuestionSetExecutionDescriptor(
        AssessmentSource source,
        Optional<AssessmentProvenance> assessmentProvenance,
        AssessmentExecutionPolicies policies,
        Map<Long, String> questionVersionMapping,
        Optional<PublishedAssessmentDetails> publishedAssessmentDetails,
        GeographicScope geographicScope,
        GeographicScopePolicy scopePolicy
) {
    private static final QuestionSetExecutionDescriptor GENERATED = new QuestionSetExecutionDescriptor(
            AssessmentSource.GENERATED, Optional.empty(), AssessmentExecutionPolicies.generated(),
            Map.of(), Optional.empty(), GeographicScope.world(), GeographicScopePolicy.LEGACY_WORLD_V1
    );

    public QuestionSetExecutionDescriptor {
        source = Objects.requireNonNull(source, "source");
        geographicScope = Objects.requireNonNull(geographicScope, "geographicScope");
        scopePolicy = Objects.requireNonNull(scopePolicy, "scopePolicy");
        scopePolicy.validate(geographicScope);
        assessmentProvenance = Objects.requireNonNull(assessmentProvenance, "assessmentProvenance");
        policies = Objects.requireNonNull(policies, "policies");
        publishedAssessmentDetails = Objects.requireNonNull(
                publishedAssessmentDetails, "publishedAssessmentDetails");
        questionVersionMapping = Map.copyOf(Objects.requireNonNull(
                questionVersionMapping, "questionVersionMapping"
        ));
        for (Map.Entry<Long, String> entry : questionVersionMapping.entrySet()) {
            if (entry.getKey() <= 0 || entry.getValue().isBlank()) {
                throw new IllegalArgumentException("Question origins require positive runtime IDs and version IDs");
            }
        }
        if (source == AssessmentSource.GENERATED
                && (assessmentProvenance.isPresent() || !questionVersionMapping.isEmpty()
                || publishedAssessmentDetails.isPresent())) {
            throw new IllegalArgumentException("Generated execution has no authored provenance");
        }
        if (source != AssessmentSource.GENERATED && assessmentProvenance.isEmpty()) {
            throw new IllegalArgumentException("Authored/hybrid execution requires publication provenance");
        }
        if (source != AssessmentSource.GENERATED && questionVersionMapping.isEmpty()) {
            throw new IllegalArgumentException("Authored/hybrid execution requires question origins");
        }
        if (source != AssessmentSource.GENERATED && publishedAssessmentDetails.isEmpty()) {
            throw new IllegalArgumentException("Authored/hybrid execution requires immutable publication details");
        }
        if (questionVersionMapping.size() > 1
                && new HashSet<>(questionVersionMapping.values()).size() != questionVersionMapping.size()) {
            throw new IllegalArgumentException("Persistent question versions must not be duplicated");
        }
    }

    public static QuestionSetExecutionDescriptor generated() {
        return GENERATED;
    }

    public static QuestionSetExecutionDescriptor generated(
            GeographicScope scope, GeographicScopePolicy policy
    ) {
        Objects.requireNonNull(scope, "scope");
        Objects.requireNonNull(policy, "policy").validate(scope);
        if (scope.equals(GeographicScope.world()) && policy == GeographicScopePolicy.LEGACY_WORLD_V1) {
            return GENERATED;
        }
        return new QuestionSetExecutionDescriptor(AssessmentSource.GENERATED, Optional.empty(),
                AssessmentExecutionPolicies.generated(), Map.of(), Optional.empty(), scope, policy);
    }

    public static QuestionSetExecutionDescriptor authored(
            AssessmentVersion version, Map<Long, String> questionVersionMapping
    ) {
        return new QuestionSetExecutionDescriptor(
                AssessmentSource.AUTHORED,
                Optional.of(new AssessmentProvenance(version.assessmentId(), version.versionId())),
                AssessmentExecutionPolicies.fromVersion(version), questionVersionMapping,
                Optional.of(new PublishedAssessmentDetails(version.title(), version.versionNumber())),
                version.geographicScope(), version.scopePolicy()
        );
    }

    /** Hybrid maps authored final IDs; a known runtime ID absent from this map has generated origin. */
    public static QuestionSetExecutionDescriptor hybrid(AssessmentVersion version, Map<Long, String> origins) {
        return new QuestionSetExecutionDescriptor(
                AssessmentSource.HYBRID,
                Optional.of(new AssessmentProvenance(version.assessmentId(), version.versionId())),
                AssessmentExecutionPolicies.fromVersion(version), origins,
                Optional.of(new PublishedAssessmentDetails(version.title(), version.versionNumber())),
                version.geographicScope(), version.scopePolicy());
    }
}
