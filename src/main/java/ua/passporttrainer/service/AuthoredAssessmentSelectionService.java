package ua.passporttrainer.service;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Function;

import ua.passporttrainer.model.AdvancedAssessmentProfile;
import ua.passporttrainer.model.AssessmentSource;
import ua.passporttrainer.model.AssessmentVersion;
import ua.passporttrainer.model.GeographicScope;
import ua.passporttrainer.model.PublishedAssessmentExecutionDefinition;
import ua.passporttrainer.model.QuestionSet;
import ua.passporttrainer.model.QuizExecutionConfiguration;
import ua.passporttrainer.model.QuizMode;
import ua.passporttrainer.model.ScopedPublishedAssessmentExecutionDefinition;

/** Public read-only selection. Actual provider preflight never starts a session or consumes an attempt identity/seed. */
public final class AuthoredAssessmentSelectionService {
    private final PublishedAssessmentQueryService publications;
    private final Function<QuizExecutionConfiguration, QuestionSet> preflight;

    public AuthoredAssessmentSelectionService(PublishedAssessmentQueryService publications,
            Function<QuizExecutionConfiguration, QuestionSet> preflight) {
        this.publications = Objects.requireNonNull(publications, "publications");
        this.preflight = Objects.requireNonNull(preflight, "preflight");
    }

    public List<AssessmentVersion> list(GeographicScope scope, QuizMode mode,
            Optional<AdvancedAssessmentProfile> profile) {
        requireMode(mode, profile);
        var versions = publications.listLaunchableAssessments(scope);
        // Existing standard Examination retains AUTHORED/HYBRID selection and launch-time failure reporting.
        if (mode == QuizMode.EXAMINATION && profile.isEmpty()) return versions;
        List<AssessmentVersion> result = new ArrayList<>();
        for (AssessmentVersion version : versions) {
            if (!accepts(version, mode, profile)) continue;
            try {
                prepare(version, scope, mode, profile);
                result.add(version);
            } catch (QuestionSetProvisionException failure) {
                if (failure.reason() == QuestionSetProvisionException.Reason.REPOSITORY_FAILURE) throw failure;
                // A missing version/media or mismatched profile is not an available form; no substitution.
            }
        }
        return List.copyOf(result);
    }

    public QuizExecutionConfiguration prepare(AssessmentVersion selected, GeographicScope scope, QuizMode mode,
            Optional<AdvancedAssessmentProfile> profile) {
        requireMode(mode, profile);
        Objects.requireNonNull(selected, "selected");
        var version = publications.resolveLaunchableVersion(selected.assessmentId(), selected.versionId(), scope);
        if (!accepts(version, mode, profile)) {
            throw new QuestionSetProvisionException(QuestionSetProvisionException.Reason.INVALID_SNAPSHOT,
                    "Publication does not satisfy the selected authored profile");
        }
        var definition = version.source() == AssessmentSource.AUTHORED
                ? new ScopedPublishedAssessmentExecutionDefinition(
                        new PublishedAssessmentExecutionDefinition(version.assessmentId(), version.versionId()), scope, profile)
                : version.executionDefinition();
        var configuration = new QuizExecutionConfiguration(mode, definition);
        preflight.apply(configuration);
        return configuration;
    }

    private static boolean accepts(AssessmentVersion version, QuizMode mode, Optional<AdvancedAssessmentProfile> profile) {
        if (profile.isPresent()) return profile.orElseThrow().accepts(version);
        return mode == QuizMode.EXAMINATION || version.source() == AssessmentSource.AUTHORED && version.duration().isEmpty();
    }

    private static void requireMode(QuizMode mode, Optional<AdvancedAssessmentProfile> profile) {
        Objects.requireNonNull(mode, "mode");
        Objects.requireNonNull(profile, "profile");
        if (profile.isPresent() && profile.orElseThrow().mode() != mode) {
            throw new IllegalArgumentException("Advanced profile must match execution mode");
        }
    }
}
