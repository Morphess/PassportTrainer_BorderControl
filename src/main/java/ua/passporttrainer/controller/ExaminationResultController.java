package ua.passporttrainer.controller;

import java.text.MessageFormat;
import java.util.Objects;
import java.util.ResourceBundle;

import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import ua.passporttrainer.model.QuestionSetExecutionDescriptor;
import ua.passporttrainer.model.GeographicScope;
import ua.passporttrainer.presentation.ScopePresentation;
import ua.passporttrainer.model.QuizSessionCompletion;
import ua.passporttrainer.model.QuizSessionLifecycle;
import ua.passporttrainer.navigation.NavigationService;
import ua.passporttrainer.navigation.View;
import ua.passporttrainer.presentation.ExaminationResultPresentation;
import ua.passporttrainer.repository.RepositoryAccessException;
import ua.passporttrainer.service.ExamResultService;
import ua.passporttrainer.service.QuizSessionCoordinator;

/** Presents and persists one completed Examination result. */
public final class ExaminationResultController {

    private final NavigationService navigationService;
    private final QuizSessionCoordinator sessionCoordinator;
    private final ExamResultService examResultService;
    private final ResourceBundle resources;
    private QuizSessionCompletion completedAttempt;
    private QuestionSetExecutionDescriptor executionDescriptor;
    private final ScopePresentation scopePresentation;
    private GeographicScope returnScope = GeographicScope.world();
    @FXML private Label scopeContextLabel;

    public void showScope(GeographicScope scope) {
        returnScope = Objects.requireNonNull(scope, "scope");
        scopeContextLabel.setText(scopePresentation.label(executionDescriptor.geographicScope()));
        mainMenuButton.setText(MessageFormat.format(
                resources.getString("map.backToScope"), scopePresentation.label(scope)));
    }

    @FXML private Label assessmentTitleLabel;
    @FXML private Label passThresholdLabel;
    @FXML private Label passOutcomeLabel;
    @FXML private Label timeoutLabel;
    @FXML
    private Label correctCountLabel;
    @FXML
    private Label incorrectCountLabel;
    @FXML
    private Label totalCountLabel;
    @FXML
    private Label percentageLabel;
    @FXML
    private Label durationLabel;
    @FXML
    private Label persistenceStatusLabel;
    @FXML
    private Button retrySaveButton;
    @FXML
    private Button newExaminationButton;
    @FXML
    private Button mainMenuButton;

    public ExaminationResultController(
            NavigationService navigationService,
            QuizSessionCoordinator sessionCoordinator,
            ExamResultService examResultService,
            ResourceBundle resources
    ) {
        this.navigationService = Objects.requireNonNull(navigationService, "navigationService");
        this.sessionCoordinator = Objects.requireNonNull(sessionCoordinator, "sessionCoordinator");
        this.examResultService = Objects.requireNonNull(examResultService, "examResultService");
        this.resources = Objects.requireNonNull(resources, "resources");
        this.scopePresentation = new ScopePresentation(resources);
    }

    @FXML
    private void initialize() {
        Objects.requireNonNull(correctCountLabel, "correctCountLabel was not injected");
        Objects.requireNonNull(incorrectCountLabel, "incorrectCountLabel was not injected");
        Objects.requireNonNull(totalCountLabel, "totalCountLabel was not injected");
        Objects.requireNonNull(percentageLabel, "percentageLabel was not injected");
        Objects.requireNonNull(durationLabel, "durationLabel was not injected");
        Objects.requireNonNull(persistenceStatusLabel, "persistenceStatusLabel was not injected");
        Objects.requireNonNull(retrySaveButton, "retrySaveButton was not injected");
        Objects.requireNonNull(newExaminationButton, "newExaminationButton was not injected");
        Objects.requireNonNull(mainMenuButton, "mainMenuButton was not injected");
        if (sessionCoordinator.lifecycle().orElseThrow() != QuizSessionLifecycle.COMPLETED) {
            throw new IllegalStateException("Examination result requires a completed session");
        }

        completedAttempt = sessionCoordinator.completion().orElseThrow();
        executionDescriptor = sessionCoordinator.executionDescriptor().orElseThrow();
        ExaminationResultPresentation result = ExaminationResultPresentation.fromCompletion(
                completedAttempt, executionDescriptor);
        correctCountLabel.setText(Integer.toString(result.correctCount()));
        incorrectCountLabel.setText(Integer.toString(result.incorrectCount()));
        totalCountLabel.setText(Integer.toString(result.totalCount()));
        percentageLabel.setText(MessageFormat.format(
                resources.getString(result.publishedAssessmentDetails().isPresent()
                        ? "examination.result.authoredPercentageValue" : "examination.result.percentageValue"),
                result.publishedAssessmentDetails().isPresent() ? result.exactPercentage() : result.percentage()
        ));
        durationLabel.setText(MessageFormat.format(
                resources.getString("examination.result.durationValue"),
                result.durationSeconds()
        ));
        setVisible(assessmentTitleLabel, result.publishedAssessmentDetails().isPresent());
        result.publishedAssessmentDetails().ifPresent(details -> assessmentTitleLabel.setText(
                MessageFormat.format(resources.getString("examination.authored.selected"),
                        details.title(), details.versionNumber())));
        setVisible(passThresholdLabel, result.passResult().isPresent());
        setVisible(passOutcomeLabel, result.passResult().isPresent());
        result.passResult().ifPresent(pass -> {
            passThresholdLabel.setText(MessageFormat.format(
                    resources.getString("examination.authored.threshold"), pass.thresholdPercent()));
            passOutcomeLabel.setText(resources.getString(
                    pass.passed() ? "examination.result.passed" : "examination.result.failed"));
            passOutcomeLabel.getStyleClass().add(pass.passed() ? "feedback-correct" : "feedback-incorrect");
        });
        timeoutLabel.setText(resources.getString("examination.result.timedOut"));
        setVisible(timeoutLabel, result.timedOut());
        persistResult();
    }

    @FXML
    private void retrySave() {
        persistResult();
    }

    private void persistResult() {
        try {
            examResultService.saveExamResult(
                    completedAttempt.session().id(),
                    completedAttempt,
                    executionDescriptor
            );
            showPersistenceState("examination.result.saveSuccess", false);
            retrySaveButton.setVisible(false);
            retrySaveButton.setManaged(false);
            newExaminationButton.setDisable(false);
            mainMenuButton.setDisable(false);
        } catch (RepositoryAccessException exception) {
            showPersistenceState("examination.result.saveFailure", true);
            retrySaveButton.setVisible(true);
            retrySaveButton.setManaged(true);
            newExaminationButton.setDisable(true);
            mainMenuButton.setDisable(true);
        }
    }

    private void showPersistenceState(String resourceKey, boolean failure) {
        persistenceStatusLabel.setText(resources.getString(resourceKey));
        persistenceStatusLabel.getStyleClass().removeAll("support-label", "error-label");
        persistenceStatusLabel.getStyleClass().add(failure ? "error-label" : "support-label");
        persistenceStatusLabel.setVisible(true);
        persistenceStatusLabel.setManaged(true);
    }

    private static void setVisible(javafx.scene.Node node, boolean visible) {
        node.setVisible(visible);
        node.setManaged(visible);
    }

    @FXML
    private void newExamination() {
        sessionCoordinator.abandon();
        navigationService.goBack();
    }

    @FXML
    private void openMainMenu() {
        sessionCoordinator.abandon();
        navigationService.resetTo(View.START, StartController.class,
                controller -> controller.selectScope(returnScope));
    }
}
