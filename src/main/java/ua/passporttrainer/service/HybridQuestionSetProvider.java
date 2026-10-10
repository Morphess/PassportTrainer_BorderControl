package ua.passporttrainer.service;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import ua.passporttrainer.model.AssessmentOrderingPolicy;
import ua.passporttrainer.model.GeneratedExecutionDefinition;
import ua.passporttrainer.model.HybridAssessmentExecutionDefinition;
import ua.passporttrainer.model.QuestionSet;
import ua.passporttrainer.model.QuestionSetExecutionDescriptor;
import ua.passporttrainer.model.QuestionSetRequest;
import ua.passporttrainer.model.QuizQuestion;
import ua.passporttrainer.repository.RepositoryAccessException;

/** One immutable publication, two reused component providers, one ordered runtime question set. */
public final class HybridQuestionSetProvider implements QuestionSetProvider {
    // UTF-8 FNV-1a version hash XOR root XOR fixed namespace, then SplitMix64 finalization.
    static final long AUTHORED_SEED = 0x4859425F41555448L;
    static final long GENERATED_SEED = 0x4859425F47454E45L;
    static final long COMPOSITION_SEED = 0x4859425F434F4D50L;
    private final PublishedAssessmentQueryService assessments;
    private final AuthoredQuestionSetProvider authored;
    private final GeneratedQuestionSetProvider generated;

    public HybridQuestionSetProvider(PublishedAssessmentQueryService assessments,
            AuthoredQuestionSetProvider authored, GeneratedQuestionSetProvider generated) {
        this.assessments = Objects.requireNonNull(assessments, "assessments");
        this.authored = Objects.requireNonNull(authored, "authored");
        this.generated = Objects.requireNonNull(generated, "generated");
    }

    @Override
    public QuestionSet provide(QuestionSetRequest request) {
        Objects.requireNonNull(request, "request");
        if (!(request.executionDefinition() instanceof HybridAssessmentExecutionDefinition identity)) {
            throw new QuestionSetProvisionException(QuestionSetProvisionException.Reason.UNSUPPORTED_SOURCE,
                    "Hybrid provider requires an exact Hybrid publication");
        }
        try {
            var version = assessments.resolveLaunchableVersion(identity.assessmentId(), identity.versionId());
            var component = version.generatedComponent().orElseThrow(() -> new QuestionSetProvisionException(
                    QuestionSetProvisionException.Reason.INVALID_SNAPSHOT, "Publication has no generated component"));
            long base = request.randomSeed() ^ AuthoredOrdering.identityHash(version.versionId());
            long authoredSeed = AuthoredOrdering.mix(base ^ AUTHORED_SEED);
            long generatedSeed = AuthoredOrdering.mix(base ^ GENERATED_SEED);
            long compositionSeed = AuthoredOrdering.mix(base ^ COMPOSITION_SEED);
            var authoredSet = authored.provideComponent(new QuestionSetRequest(request.sessionId(), request.userId(),
                    request.mode(), authoredSeed, identity), version, false);
            QuestionSet generatedSet;
            try {
                generatedSet = generated.provide(new QuestionSetRequest(request.sessionId(), request.userId(),
                        request.mode(), generatedSeed, new GeneratedExecutionDefinition(component.configuration(request.mode()),
                                version.geographicScope(), version.scopePolicy())));
            } catch (QuizGenerationException failure) {
                throw new QuestionSetProvisionException(QuestionSetProvisionException.Reason.GENERATED_COMPONENT_FAILED,
                        "Generated component could not be provisioned", failure);
            }
            // Persisted authored order followed by existing generator output is the canonical fixed order.
            List<QuizQuestion> combined = new ArrayList<>(version.totalQuestionCount());
            combined.addAll(authoredSet.questions());
            combined.addAll(generatedSet.questions());
            if (combined.size() != version.totalQuestionCount()) {
                throw new QuestionSetProvisionException(QuestionSetProvisionException.Reason.INVALID_SNAPSHOT,
                        "Component question counts do not match the publication");
            }
            // Child numeric IDs overlap; only authored types carry persistent origins.
            if (version.orderingPolicy() == AssessmentOrderingPolicy.SEEDED_RANDOM) {
                AuthoredOrdering.shuffle(combined, compositionSeed);
            }
            Map<Long, String> origins = new LinkedHashMap<>();
            for (int index = 0; index < combined.size(); index++) {
                QuizQuestion child = combined.get(index);
                long id = index + 1L;
                String persistent = child.type() == ua.passporttrainer.model.QuizQuestionType.AUTHORED_MULTIPLE_CHOICE
                        ? authoredSet.executionDescriptor().questionVersionMapping().get(child.id()) : null;
                if (persistent != null) origins.put(id, persistent);
                if (child.id() != id) {
                    combined.set(index, new QuizQuestion(id, child.type(), child.subject(), child.options(), child.correctAnswerId()));
                }
            }
            return new QuestionSet(combined, QuestionSetExecutionDescriptor.hybrid(version, origins));
        } catch (RepositoryAccessException failure) {
            throw new QuestionSetProvisionException(QuestionSetProvisionException.Reason.REPOSITORY_FAILURE,
                    "Published Hybrid dependencies could not be read", failure);
        } catch (IllegalArgumentException failure) {
            throw new QuestionSetProvisionException(QuestionSetProvisionException.Reason.INVALID_SNAPSHOT,
                    "Published Hybrid runtime content is invalid", failure);
        }
    }
}
