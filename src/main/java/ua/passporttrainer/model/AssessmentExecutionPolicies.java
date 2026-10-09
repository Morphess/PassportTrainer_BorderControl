package ua.passporttrainer.model;

import java.time.Duration;
import java.util.Objects;
import java.util.Optional;
import java.util.OptionalInt;

/** Snapshot policies retained for later runtime enforcement; this stage does not enforce time/pass. */
public record AssessmentExecutionPolicies(
        AssessmentOrderingPolicy orderingPolicy,
        boolean randomizeOptions,
        Optional<Duration> duration,
        OptionalInt passThresholdPercent
) {
    private static final AssessmentExecutionPolicies GENERATED = new AssessmentExecutionPolicies(
            AssessmentOrderingPolicy.SEEDED_RANDOM, true, Optional.empty(), OptionalInt.empty()
    );

    public AssessmentExecutionPolicies {
        orderingPolicy = Objects.requireNonNull(orderingPolicy, "orderingPolicy");
        duration = Objects.requireNonNull(duration, "duration");
        passThresholdPercent = Objects.requireNonNull(passThresholdPercent, "passThresholdPercent");
        duration.ifPresent(limit -> {
            if (limit.isZero() || limit.isNegative()) {
                throw new IllegalArgumentException("duration must be positive");
            }
        });
        if (passThresholdPercent.isPresent()
                && (passThresholdPercent.getAsInt() < 0 || passThresholdPercent.getAsInt() > 100)) {
            throw new IllegalArgumentException("pass threshold must be between 0 and 100");
        }
    }

    public static AssessmentExecutionPolicies generated() {
        return GENERATED;
    }

    public static AssessmentExecutionPolicies fromVersion(AssessmentVersion version) {
        return new AssessmentExecutionPolicies(
                version.orderingPolicy(), version.randomizeOptions(),
                version.duration(), version.passThresholdPercent()
        );
    }
}
