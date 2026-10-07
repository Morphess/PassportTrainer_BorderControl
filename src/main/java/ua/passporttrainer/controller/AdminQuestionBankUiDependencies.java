package ua.passporttrainer.controller;

import java.util.Objects;

import ua.passporttrainer.service.AdminMediaService;
import ua.passporttrainer.service.AdminQuestionService;

/** Explicit non-global dependencies for the Question Bank Admin screens. */
public record AdminQuestionBankUiDependencies(
        AdminQuestionService questionService,
        AdminMediaService mediaService,
        MediaSourceChooser mediaSourceChooser,
        QuestionArchiveConfirmation archiveConfirmation
) {
    public AdminQuestionBankUiDependencies {
        questionService = Objects.requireNonNull(questionService, "questionService");
        mediaService = Objects.requireNonNull(mediaService, "mediaService");
        mediaSourceChooser = Objects.requireNonNull(mediaSourceChooser, "mediaSourceChooser");
        archiveConfirmation = Objects.requireNonNull(
                archiveConfirmation, "archiveConfirmation"
        );
    }
}
