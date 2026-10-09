package ua.passporttrainer.controller;

import java.util.Objects;

import ua.passporttrainer.service.AdminAssessmentService;

/** Explicit non-global dependencies for ADMIN Assessment Builder screens. */
public record AdminAssessmentUiDependencies(
        AdminAssessmentService assessmentService,
        AssessmentActionConfirmation actionConfirmation
) {
    public AdminAssessmentUiDependencies {
        assessmentService = Objects.requireNonNull(assessmentService, "assessmentService");
        actionConfirmation = Objects.requireNonNull(
                actionConfirmation, "actionConfirmation"
        );
    }
}
