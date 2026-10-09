package ua.passporttrainer.repository;

import java.util.List;
import java.util.Optional;

import ua.passporttrainer.model.AssessmentDefinition;
import ua.passporttrainer.model.AssessmentDraftDefinition;
import ua.passporttrainer.model.AssessmentVersion;

/** Atomic persistence boundary for assessment drafts and immutable published versions. */
public interface AssessmentRepository {

    AssessmentDraftDefinition createDraft(AssessmentDraftDefinition definition);

    AssessmentDraftDefinition updateDraft(
            AssessmentDraftDefinition expected,
            AssessmentDraftDefinition updated
    );

    AssessmentDraftDefinition createNextDraft(
            AssessmentDefinition expectedPublished,
            AssessmentDraftDefinition nextDraft
    );

    AssessmentVersion publish(
            AssessmentDraftDefinition expectedDraft,
            AssessmentDefinition publishedAssessment,
            AssessmentVersion version
    );

    AssessmentDefinition archive(
            AssessmentDefinition expected,
            AssessmentDefinition archived
    );

    Optional<AssessmentDefinition> findById(String assessmentId);

    List<AssessmentDefinition> findAll();

    Optional<AssessmentDraftDefinition> findDraftByAssessmentId(String assessmentId);

    Optional<AssessmentVersion> findVersionById(String versionId);

    List<AssessmentVersion> findVersionsByAssessmentId(String assessmentId);
}
