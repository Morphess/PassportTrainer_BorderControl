package ua.passporttrainer.controller;

import java.text.MessageFormat;
import java.util.Objects;
import java.util.ResourceBundle;

import javafx.fxml.FXML;
import javafx.scene.control.Label;
import ua.passporttrainer.model.Continent;
import ua.passporttrainer.navigation.NavigationService;
import ua.passporttrainer.navigation.View;
import ua.passporttrainer.service.BorderControlTestService;
import ua.passporttrainer.service.BorderControlTestSession;
import ua.passporttrainer.service.ContinentService;

/** Shows the in-memory summary of a completed border-control test. */
public final class BorderControlResultController {

    private final NavigationService navigationService;
    private final BorderControlTestService testService;
    private final ContinentService continentService;
    private final ResourceBundle resources;

    @FXML
    private Label scopeLabel;
    @FXML
    private Label correctCountLabel;
    @FXML
    private Label incorrectCountLabel;
    @FXML
    private Label totalCountLabel;
    @FXML
    private Label percentageLabel;

    public BorderControlResultController(
            NavigationService navigationService,
            BorderControlTestService testService,
            ContinentService continentService,
            ResourceBundle resources
    ) {
        this.navigationService = Objects.requireNonNull(navigationService, "navigationService");
        this.testService = Objects.requireNonNull(testService, "testService");
        this.continentService = Objects.requireNonNull(continentService, "continentService");
        this.resources = Objects.requireNonNull(resources, "resources");
    }

    @FXML
    private void initialize() {
        Objects.requireNonNull(scopeLabel, "scopeLabel was not injected");
        Objects.requireNonNull(correctCountLabel, "correctCountLabel was not injected");
        Objects.requireNonNull(incorrectCountLabel, "incorrectCountLabel was not injected");
        Objects.requireNonNull(totalCountLabel, "totalCountLabel was not injected");
        Objects.requireNonNull(percentageLabel, "percentageLabel was not injected");
        BorderControlTestSession session = testService.currentSession()
                .filter(BorderControlTestSession::completed)
                .orElseThrow(() -> new IllegalStateException(
                        "Border-control result view requires a completed test"
                ));
        String scope = session.continentScope()
                .flatMap(continentId -> continentService.findAll().stream()
                        .filter(continent -> continent.id().equals(continentId))
                        .map(Continent::displayName)
                        .findFirst())
                .orElse(resources.getString("borderControl.result.allContinents"));
        scopeLabel.setText(MessageFormat.format(resources.getString("borderControl.result.scope"), scope));
        int total = session.totalQuestions();
        int correct = session.correctCount();
        correctCountLabel.setText(Integer.toString(correct));
        incorrectCountLabel.setText(Integer.toString(total - correct));
        totalCountLabel.setText(Integer.toString(total));
        percentageLabel.setText(MessageFormat.format(
                resources.getString("borderControl.result.percentageValue"),
                Math.round(correct * 100.0 / total)
        ));
    }

    @FXML
    private void repeatTest() {
        testService.restart();
        navigationService.replace(View.BORDER_CONTROL_QUESTION);
    }

    @FXML
    private void chooseScope() {
        testService.abandon();
        navigationService.goBack();
    }

    @FXML
    private void openMainMenu() {
        testService.abandon();
        navigationService.resetTo(View.START);
    }
}
