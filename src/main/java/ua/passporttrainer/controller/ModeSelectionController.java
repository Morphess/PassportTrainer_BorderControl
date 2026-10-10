package ua.passporttrainer.controller;

import java.util.Objects;

import javafx.fxml.FXML;
import javafx.scene.control.Label;
import ua.passporttrainer.model.GeographicScope;
import ua.passporttrainer.navigation.NavigationService;
import java.util.ResourceBundle;
import ua.passporttrainer.presentation.ScopePresentation;
import ua.passporttrainer.navigation.View;

/** Navigation-only controller for choosing an available product mode. */
public final class ModeSelectionController {

    private final NavigationService navigationService;
    private final ScopePresentation scopePresentation;
    private GeographicScope scope = GeographicScope.world();
    @FXML private Label scopeContextLabel;

    public void showScope(GeographicScope scope) {
        this.scope = Objects.requireNonNull(scope, "scope");
        scopeContextLabel.setText(scopePresentation.label(scope));
    }

    public ModeSelectionController(NavigationService navigationService, ResourceBundle resources) {
        this.navigationService = Objects.requireNonNull(navigationService, "navigationService");
        this.scopePresentation = new ScopePresentation(resources);
    }

    @FXML
    private void openLearning() {
        navigationService.show(View.LEARNING_ENTITIES, LearningEntitySelectionController.class,
                controller -> controller.showScope(scope));
    }

    @FXML
    private void openTraining() {
        navigationService.show(View.TRAINING_CONFIGURATION, TrainingConfigurationController.class,
                controller -> controller.showScope(scope));
    }
    @FXML
    private void openExamination() {
        navigationService.show(View.EXAMINATION_CONFIRMATION, ExaminationConfirmationController.class,
                controller -> controller.showScope(scope));
    }


    @FXML
    private void goBack() {
        navigationService.goBack();
    }
}
