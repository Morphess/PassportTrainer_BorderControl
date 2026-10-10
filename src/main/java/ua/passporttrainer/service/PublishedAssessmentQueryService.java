package ua.passporttrainer.service;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;

import ua.passporttrainer.model.AssessmentDefinition;
import ua.passporttrainer.model.AssessmentState;
import ua.passporttrainer.model.AssessmentVersion;
import ua.passporttrainer.model.QuestionVersion;
import ua.passporttrainer.repository.AssessmentRepository;
import ua.passporttrainer.repository.QuestionVersionRepository;

import static ua.passporttrainer.service.QuestionSetProvisionException.Reason.*;

/** Read-only public runtime boundary: publication availability is independent of later drafts. */
public final class PublishedAssessmentQueryService {
    private final AssessmentRepository assessments;
    private final QuestionVersionRepository questions;

    public PublishedAssessmentQueryService(
            AssessmentRepository assessments, QuestionVersionRepository questions
    ) {
        this.assessments = Objects.requireNonNull(assessments, "assessments");
        this.questions = Objects.requireNonNull(questions, "questions");
    }

    public List<AssessmentVersion> listLaunchableAssessments() {
        List<AssessmentVersion> result = new ArrayList<>();
        for (AssessmentDefinition assessment : assessments.findAll()) {
            if (assessment.state() != AssessmentState.ARCHIVED) {
                latest(assessment.assessmentId()).ifPresent(result::add);
            }
        }
        result.sort(Comparator.comparing(AssessmentVersion::title)
                .thenComparing(AssessmentVersion::assessmentId));
        return List.copyOf(result);
    }

    public List<AssessmentVersion> listLaunchableAssessments(ua.passporttrainer.model.GeographicScope scope) {
        Objects.requireNonNull(scope, "scope");
        List<AssessmentVersion> versions = listLaunchableAssessments();
        if (scope.continentCode().isEmpty()) {
            return versions;
        }
        return versions.stream().filter(version -> version.geographicScope().equals(scope)).toList();
    }

    public AssessmentVersion resolveLatestLaunchableVersion(String assessmentId,
            ua.passporttrainer.model.GeographicScope scope) {
        return requireScope(resolveLatestLaunchableVersion(assessmentId), scope);
    }

    public AssessmentVersion resolveLaunchableVersion(String assessmentId, String versionId,
            ua.passporttrainer.model.GeographicScope scope) {
        return requireScope(resolveLaunchableVersion(assessmentId, versionId), scope);
    }

    public AssessmentVersion resolveHistoricalVersion(String assessmentId, String versionId,
            ua.passporttrainer.model.GeographicScope scope) {
        return requireScope(resolveHistoricalVersion(assessmentId, versionId), scope);
    }

    private static AssessmentVersion requireScope(AssessmentVersion version,
            ua.passporttrainer.model.GeographicScope scope) {
        Objects.requireNonNull(scope, "scope");
        if (scope.continentCode().isPresent() && !version.geographicScope().equals(scope)) {
            throw new QuestionSetProvisionException(GEOGRAPHIC_SCOPE_FAILURE,
                    "Publication does not match the selected geographic scope");
        }
        return version;
    }

    public AssessmentVersion resolveLatestLaunchableVersion(String assessmentId) {
        requireLaunchableAggregate(assessmentId);
        return latest(assessmentId).orElseThrow(() -> new QuestionSetProvisionException(
                NO_PUBLISHED_VERSION, "Assessment has no published version: " + assessmentId
        ));
    }

    public AssessmentVersion resolveLaunchableVersion(String assessmentId, String versionId) {
        AssessmentVersion requested = requireVersion(assessmentId, versionId);
        AssessmentVersion latest = resolveLatestLaunchableVersion(assessmentId);
        if (!requested.versionId().equals(latest.versionId())) {
            throw new QuestionSetProvisionException(
                    VERSION_MISMATCH, "Only the latest publication is selectable for a new launch"
            );
        }
        return requested;
    }

    public AssessmentVersion resolveHistoricalVersion(String assessmentId, String versionId) {
        requireAggregate(assessmentId);
        return requireVersion(assessmentId, versionId);
    }

    public List<QuestionVersion> loadQuestionVersions(AssessmentVersion version) {
        Objects.requireNonNull(version, "version");
        List<QuestionVersion> result = new ArrayList<>(version.questionCount());
        for (String id : version.questionVersionIds()) {
            QuestionVersion question = questions.findById(id).orElseThrow(() ->
                    new QuestionSetProvisionException(
                            MISSING_QUESTION_VERSION, "Published question version is missing: " + id
                    ));
            if (!question.versionId().equals(id)) {
                throw new QuestionSetProvisionException(INVALID_SNAPSHOT, "Question identity mismatch");
            }
            result.add(question);
        }
        return List.copyOf(result);
    }

    private java.util.Optional<AssessmentVersion> latest(String assessmentId) {
        return assessments.findVersionsByAssessmentId(assessmentId).stream()
                .peek(version -> requireMembership(assessmentId, version))
                .max(Comparator.comparingInt(AssessmentVersion::versionNumber));
    }

    private AssessmentDefinition requireAggregate(String id) {
        Objects.requireNonNull(id, "assessmentId");
        return assessments.findById(id).orElseThrow(() -> new QuestionSetProvisionException(
                ASSESSMENT_NOT_FOUND, "Assessment does not exist: " + id
        ));
    }

    private void requireLaunchableAggregate(String id) {
        if (requireAggregate(id).state() == AssessmentState.ARCHIVED) {
            throw new QuestionSetProvisionException(
                    ASSESSMENT_ARCHIVED, "Archived assessment cannot start a new session: " + id
            );
        }
    }

    private AssessmentVersion requireVersion(String assessmentId, String versionId) {
        Objects.requireNonNull(versionId, "versionId");
        AssessmentVersion version = assessments.findVersionById(versionId).orElseThrow(() ->
                new QuestionSetProvisionException(VERSION_NOT_FOUND, "Publication does not exist: " + versionId));
        requireMembership(assessmentId, version);
        if (!version.versionId().equals(versionId)) {
            throw new QuestionSetProvisionException(VERSION_MISMATCH, "Publication identity mismatch");
        }
        return version;
    }

    private static void requireMembership(String assessmentId, AssessmentVersion version) {
        if (!version.assessmentId().equals(assessmentId)) {
            throw new QuestionSetProvisionException(VERSION_MISMATCH, "Publication belongs to another assessment");
        }
    }
}
