package ua.passporttrainer.controller;

import java.text.MessageFormat;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.ResourceBundle;

import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.RadioButton;
import javafx.scene.control.ToggleGroup;
import javafx.scene.layout.VBox;
import ua.passporttrainer.model.Continent;
import ua.passporttrainer.navigation.NavigationService;
import ua.passporttrainer.navigation.View;
import ua.passporttrainer.service.BorderControlTestService;
import ua.passporttrainer.service.ContinentService;

/** Lets the user choose all continents or one continent for a border-control test. */
public final class BorderControlSelectionController {

    /** User data of the scope option that covers every continent. */
    static final String ALL_CONTINENTS = "";

    private final NavigationService navigationService;
    private final BorderControlTestService testService;
    private final ContinentService continentService;
    private final ResourceBundle resources;
    private final ToggleGroup scopeGroup = new ToggleGroup();

    @FXML
    private VBox scopeOptionsBox;
    @FXML
    private Label errorLabel;
    @FXML
    private Button startButton;

    public BorderControlSelectionController(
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
        Objects.requireNonNull(scopeOptionsBox, "scopeOptionsBox was not injected");
        Objects.requireNonNull(errorLabel, "errorLabel was not injected");
        Objects.requireNonNull(startButton, "startButton was not injected");
        setError(null);

        RadioButton all = scopeOption(
                MessageFormat.format(
                        resources.getString("borderControl.selection.all"),
                        testService.totalQuestionCount()
                ),
                ALL_CONTINENTS
        );
        all.setId("scope-all");
        all.setSelected(true);

        Map<String, Integer> counts = testService.questionCountsByContinent();
        List<Continent> continents = continentService.findAll().stream()
                .filter(continent -> counts.containsKey(continent.id()))
                .toList();
        for (Continent continent : continents) {
            RadioButton option = scopeOption(
                    MessageFormat.format(
                            resources.getString("borderControl.selection.continent"),
                            continent.displayName(),
                            counts.get(continent.id())
                    ),
                    continent.id()
            );
            option.setId("scope-" + continent.code());
        }
    }

    @FXML
    private void startTest() {
        if (scopeGroup.getSelectedToggle() == null) {
            return;
        }
        String scope = (String) scopeGroup.getSelectedToggle().getUserData();
        try {
            testService.start(ALL_CONTINENTS.equals(scope) ? Optional.empty() : Optional.of(scope));
        } catch (IllegalArgumentException | IllegalStateException failure) {
            setError(resources.getString("borderControl.selection.startFailed"));
            return;
        }
        navigationService.show(View.BORDER_CONTROL_QUESTION);
    }

    @FXML
    private void goBack() {
        navigationService.goBack();
    }

    private RadioButton scopeOption(String label, String scope) {
        RadioButton option = new RadioButton(label);
        option.setToggleGroup(scopeGroup);
        option.setUserData(scope);
        option.setWrapText(true);
        option.getStyleClass().add("border-control-scope-option");
        scopeOptionsBox.getChildren().add(option);
        return option;
    }

    private void setError(String message) {
        boolean visible = message != null && !message.isBlank();
        errorLabel.setText(visible ? message : "");
        errorLabel.setVisible(visible);
        errorLabel.setManaged(visible);
    }
}
