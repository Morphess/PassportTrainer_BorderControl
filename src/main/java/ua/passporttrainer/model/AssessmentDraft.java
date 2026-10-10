package ua.passporttrainer.model;

import java.time.Duration;
import java.time.Instant;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.Set;

/** Editable definition for exactly one future immutable assessment version. */
public record AssessmentDraft(
        String assessmentId,
        int versionNumber,
        List<String> questionVersionIds,
        AssessmentOrderingPolicy orderingPolicy,
        boolean randomizeOptions,
        Optional<Duration> duration,
        OptionalInt passThresholdPercent,
        long createdBy,
        Instant createdAt,
        long updatedBy,
        Instant updatedAt,
        Optional<GeneratedComponentDefinition> generatedComponent,
        GeographicScope geographicScope,
        GeographicScopePolicy scopePolicy
) {
    public AssessmentDraft {
        assessmentId = requireText(assessmentId, "assessmentId");
        if (versionNumber <= 0) {
            throw new IllegalArgumentException("versionNumber must be positive");
        }
        questionVersionIds = validateQuestionVersionIds(questionVersionIds);
        orderingPolicy = Objects.requireNonNull(orderingPolicy, "orderingPolicy");
        duration = validateDuration(duration);
        passThresholdPercent = validatePassThreshold(passThresholdPercent);
        generatedComponent = Objects.requireNonNull(generatedComponent, "generatedComponent");
        geographicScope = Objects.requireNonNull(geographicScope, "geographicScope");
        scopePolicy = Objects.requireNonNull(scopePolicy, "scopePolicy");
        scopePolicy.validate(geographicScope);
        if (generatedComponent.isPresent()
                && (long) questionVersionIds.size() + generatedComponent.orElseThrow().questionCount() > Integer.MAX_VALUE) {
            throw new IllegalArgumentException("Total question count exceeds the supported range");
        }
        requirePositive(createdBy, "createdBy");
        createdAt = Objects.requireNonNull(createdAt, "createdAt");
        requirePositive(updatedBy, "updatedBy");
        updatedAt = Objects.requireNonNull(updatedAt, "updatedAt");
        if (updatedAt.isBefore(createdAt)) {
            throw new IllegalArgumentException("updatedAt must not precede createdAt");
        }
    }

    public AssessmentSource source() {
        return generatedComponent.isPresent() ? AssessmentSource.HYBRID : AssessmentSource.AUTHORED;
    }

    public int totalQuestionCount() {
        return questionVersionIds.size()
                + (generatedComponent.isPresent() ? generatedComponent.orElseThrow().questionCount() : 0);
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
            try {
                limit.toSeconds();
            } catch (ArithmeticException exception) {
                throw new IllegalArgumentException("duration is too large", exception);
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
