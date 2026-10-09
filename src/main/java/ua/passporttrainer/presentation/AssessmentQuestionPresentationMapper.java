package ua.passporttrainer.presentation;

import java.text.MessageFormat;
import java.util.Objects;
import java.util.ResourceBundle;

import ua.passporttrainer.model.QuestionVersion;

/** Localizes exact authored-question versions for assessment selection and snapshot views. */
public final class AssessmentQuestionPresentationMapper {

    private final ResourceBundle resources;

    public AssessmentQuestionPresentationMapper(ResourceBundle resources) {
        this.resources = Objects.requireNonNull(resources, "resources");
    }

    public AssessmentQuestionPresentation map(QuestionVersion version) {
        Objects.requireNonNull(version, "version");
        String type = resources.getString("questionBank.type." + version.questionType().name());
        return new AssessmentQuestionPresentation(
                version.versionId(),
                version.questionId(),
                version.versionNumber(),
                version.prompt(),
                type,
                MessageFormat.format(
                        resources.getString("assessmentBuilder.question.display"),
                        version.prompt(),
                        version.versionNumber(),
                        type
                )
        );
    }
}
