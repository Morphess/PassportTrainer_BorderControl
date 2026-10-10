package ua.passporttrainer.model;

import java.time.Duration;
import java.time.Instant;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.Set;

/** Immutable published assessment snapshot; runtime execution is intentionally separate. */
public record AssessmentVersion(
        String versionId,
        String assessmentId,
        int versionNumber,
        String title,
        Optional<String> description,
        List<String> questionVersionIds,
        int questionCount,
        AssessmentOrderingPolicy orderingPolicy,
        boolean randomizeOptions,
        Optional<Duration> duration,
        OptionalInt passThresholdPercent,
        long createdBy,
        Instant createdAt,
        long publishedBy,
        Instant publishedAt,
        Optional<GeneratedComponentDefinition> generatedComponent,
        GeographicScope geographicScope,
        GeographicScopePolicy scopePolicy
) {
    public AssessmentVersion {
        versionId = requireText(versionId, "versionId");
        assessmentId = requireText(assessmentId, "assessmentId");
        if (versionNumber <= 0) {
            throw new IllegalArgumentException("versionNumber must be positive");
        }
        title = requireText(title, "title");
        description = requireOptionalText(description, "description");
        questionVersionIds = validateQuestionVersionIds(questionVersionIds);
        if (questionVersionIds.isEmpty()) {
            throw new IllegalArgumentException("questionVersionIds must not be empty");
        }
        if (questionCount != questionVersionIds.size()) {
            throw new IllegalArgumentException(
                    "questionCount must match questionVersionIds size"
            );
        }
        orderingPolicy = Objects.requireNonNull(orderingPolicy, "orderingPolicy");
        duration = validateDuration(duration);
        passThresholdPercent = validatePassThreshold(passThresholdPercent);
        generatedComponent = Objects.requireNonNull(generatedComponent, "generatedComponent");
        geographicScope = Objects.requireNonNull(geographicScope, "geographicScope");
        scopePolicy = Objects.requireNonNull(scopePolicy, "scopePolicy");
        scopePolicy.validate(geographicScope);
        if (generatedComponent.isPresent()
                && (long) questionCount + generatedComponent.orElseThrow().questionCount() > Integer.MAX_VALUE) {
            throw new IllegalArgumentException("Total question count exceeds the supported range");
        }
        requirePositive(createdBy, "createdBy");
        createdAt = Objects.requireNonNull(createdAt, "createdAt");
        requirePositive(publishedBy, "publishedBy");
        publishedAt = Objects.requireNonNull(publishedAt, "publishedAt");
        if (publishedAt.isBefore(createdAt)) {
            throw new IllegalArgumentException("publishedAt must not precede createdAt");
        }
    }

    public AssessmentSource source() {
        return generatedComponent.isPresent() ? AssessmentSource.HYBRID : AssessmentSource.AUTHORED;
    }

    public int totalQuestionCount() {
        return questionCount
                + (generatedComponent.isPresent() ? generatedComponent.orElseThrow().questionCount() : 0);
    }

    public AssessmentExecutionDefinition executionDefinition() {
        return generatedComponent.isPresent()
                ? new HybridAssessmentExecutionDefinition(assessmentId, versionId)
                : new PublishedAssessmentExecutionDefinition(assessmentId, versionId);
    }

    private static List<String> validateQuestionVersionIds(List<String> values) {
        List<String> copy = List.copyOf(Objects.requireNonNull(values, "questionVersionIds"));
        Set<String> unique = new HashSet<>();
        for (String value : copy) {
            String versionId = requireText(value, "questionVersionId");
            if (!unique.add(versionId)) {
                throw new IllegalArgumentException(
                        "questionVersionIds must not contain duplicates: " + versionId
                );
            }
        }
        return copy;
    }

    private static Optional<Duration> validateDuration(Optional<Duration> value) {
        Optional<Duration> duration = Objects.requireNonNull(value, "duration");
        duration.ifPresent(limit -> {
            if (limit.isZero() || limit.isNegative()) {
                throw new IllegalArgumentException("duration must be positive");
            }
        });
        return duration;
    }

    private static OptionalInt validatePassThreshold(OptionalInt value) {
        OptionalInt threshold = Objects.requireNonNull(value, "passThresholdPercent");
        if (threshold.isPresent()
                && (threshold.getAsInt() < 0 || threshold.getAsInt() > 100)) {
            throw new IllegalArgumentException(
                    "passThresholdPercent must be between 0 and 100"
            );
        }
        return threshold;
    }

    private static Optional<String> requireOptionalText(Optional<String> value, String name) {
        Optional<String> text = Objects.requireNonNull(value, name);
        text.ifPresent(candidate -> requireText(candidate, name));
        return text;
    }

    private static void requirePositive(long value, String name) {
        if (value <= 0) {
            throw new IllegalArgumentException(name + " must be positive");
        }
    }

    private static String requireText(String value, String name) {
        Objects.requireNonNull(value, name);
        if (value.isBlank()) {
            throw new IllegalArgumentException(name + " must not be blank");
        }
        return value;
    }
}
