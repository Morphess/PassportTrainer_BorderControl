package ua.passporttrainer.controller;

import java.util.Objects;

import javafx.fxml.FXML;
import javafx.scene.control.Button;
import ua.passporttrainer.navigation.NavigationService;
import ua.passporttrainer.navigation.View;

/** Navigation-only controller for choosing an available product mode. */
public final class ModeSelectionController {

    private final NavigationService navigationService;
    private final boolean borderControlAvailable;

    @FXML
    private Button borderControlButton;

    public ModeSelectionController(
            NavigationService navigationService,
            boolean borderControlAvailable
    ) {
        this.navigationService = Objects.requireNonNull(navigationService, "navigationService");
        this.borderControlAvailable = borderControlAvailable;
    }

    @FXML
    private void initialize() {
        Objects.requireNonNull(borderControlButton, "borderControlButton was not injected");
        borderControlButton.setDisable(!borderControlAvailable);
    }

    @FXML
    private void openLearning() {
        navigationService.show(View.LEARNING_ENTITIES);
    }

    @FXML
    private void openTraining() {
        navigationService.show(View.TRAINING_CONFIGURATION);
    }
    @FXML
    private void openExamination() {
        navigationService.show(View.EXAMINATION_CONFIRMATION);
    }

    @FXML
    private void openBorderControl() {
        if (borderControlAvailable) {
            navigationService.show(View.BORDER_CONTROL_SELECTION);
        }
    }

    @FXML
    private void goBack() {
        navigationService.goBack();
    }
}
