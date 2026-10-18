package ua.passporttrainer.controller;

import java.text.MessageFormat;
import java.util.Objects;
import java.util.Optional;
import java.util.ResourceBundle;

import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ToggleButton;
import javafx.scene.control.ToggleGroup;
import javafx.scene.control.Tooltip;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.StackPane;
import java.util.LinkedHashMap;
import java.util.Map;
import ua.passporttrainer.model.ContinentCode;
import ua.passporttrainer.model.GeographicScope;
import ua.passporttrainer.presentation.ScopePresentation;
import ua.passporttrainer.service.ScopeAvailabilityService;
import ua.passporttrainer.map.WorldMapDefinition;
import ua.passporttrainer.map.WorldMapPane;
import ua.passporttrainer.map.MapInteractionState;
import ua.passporttrainer.geography.GeographyRegistry;
import ua.passporttrainer.navigation.NavigationService;
import ua.passporttrainer.navigation.View;
import ua.passporttrainer.security.AuthenticatedUser;
import ua.passporttrainer.service.AccountSessionService;

/** Controller for the main application entry surface. */
public final class StartController {

    private static final System.Logger LOGGER = System.getLogger(StartController.class.getName());
    private final NavigationService navigationService;
    private final boolean catalogueAvailable;
    private final boolean mapAvailable;
    private final boolean questionBankAvailable;
    private final ResourceBundle resources;
    private final boolean assessmentBuilderAvailable;
    private final Optional<AccountSessionService> accountSessionService;

    private final Optional<ScopeAvailabilityService> availabilityService;
    private final Optional<WorldMapDefinition> definition;
    private GeographicScope selectedScope = GeographicScope.world();
    private final Map<GeographicScope, ToggleButton> scopeButtons = new LinkedHashMap<>();
    private final Map<GeographicScope, ScopeAvailabilityService.ScopeAvailability> snapshots = new LinkedHashMap<>();
    private WorldMapPane scopeMap;
    private final ScopePresentation scopePresentation;
    @FXML private BorderPane startRoot;
    @FXML private StackPane mapHost;
    @FXML private Label scopeNameLabel;
    @FXML private Label countsLabel;
    @FXML private Button learningButton;
    @FXML private Button trainingButton;
    @FXML private Button examinationButton;
    @FXML private ToggleButton scopeWORLD;
    @FXML private ToggleButton scopeEUROPE;
    @FXML private ToggleButton scopeASIA;
    @FXML private ToggleButton scopeAFRICA;
    @FXML private ToggleButton scopeNORTH_AMERICA;
    @FXML private ToggleButton scopeSOUTH_AMERICA;
    @FXML private ToggleButton scopeOCEANIA;

    @FXML
    private Label titleLabel;

    @FXML
    private Label statusLabel;
    @FXML
    private Label mapStatusLabel;
    @FXML
    private Label currentUserLabel;


    @FXML
    private Button catalogueButton;
    @FXML
    private Button mapButton;
    @FXML
    private Button modeSelectionButton;
    @FXML
    private Button resultsButton;
    @FXML
    private Button questionBankButton;
    @FXML
    private Button assessmentBuilderButton;
    @FXML
    private Button logoutButton;
    @FXML
    private Button switchUserButton;


    public StartController(
            NavigationService navigationService, boolean catalogueAvailable,
            boolean mapAvailable, boolean questionBankAvailable,
            boolean assessmentBuilderAvailable, ResourceBundle resources,
            Optional<AccountSessionService> accountSessionService,
            Optional<ScopeAvailabilityService> availabilityService,
            Optional<WorldMapDefinition> definition
    ) {
        this.navigationService = Objects.requireNonNull(navigationService, "navigationService");
        this.catalogueAvailable = catalogueAvailable;
        this.mapAvailable = mapAvailable;
        this.questionBankAvailable = questionBankAvailable;
        this.assessmentBuilderAvailable = assessmentBuilderAvailable;
        this.resources = Objects.requireNonNull(resources, "resources");
        this.accountSessionService = Objects.requireNonNull(
                accountSessionService, "accountSessionService"
        );
        this.scopePresentation = new ScopePresentation(resources);
        this.availabilityService = Objects.requireNonNull(availabilityService, "availabilityService");
        this.definition = Objects.requireNonNull(definition, "definition");
    }

    @FXML
    private void initialize() {
        Objects.requireNonNull(titleLabel, "titleLabel was not injected");
        Objects.requireNonNull(statusLabel, "statusLabel was not injected");
        Objects.requireNonNull(mapStatusLabel, "mapStatusLabel was not injected");
        Objects.requireNonNull(catalogueButton, "catalogueButton was not injected");
        Objects.requireNonNull(modeSelectionButton, "modeSelectionButton was not injected");
        Objects.requireNonNull(resultsButton, "resultsButton was not injected");
        Objects.requireNonNull(questionBankButton, "questionBankButton was not injected");
        Objects.requireNonNull(
                assessmentBuilderButton, "assessmentBuilderButton was not injected"
        );
        Objects.requireNonNull(mapButton, "mapButton was not injected");
        Objects.requireNonNull(currentUserLabel, "currentUserLabel was not injected");
        Objects.requireNonNull(logoutButton, "logoutButton was not injected");
        Objects.requireNonNull(switchUserButton, "switchUserButton was not injected");
        modeSelectionButton.setDisable(!catalogueAvailable);
        resultsButton.setDisable(accountSessionService.isEmpty());
        questionBankButton.setVisible(questionBankAvailable);
        questionBankButton.setManaged(questionBankAvailable);
        assessmentBuilderButton.setVisible(assessmentBuilderAvailable);
        assessmentBuilderButton.setManaged(assessmentBuilderAvailable);
        catalogueButton.setDisable(!catalogueAvailable);
        mapButton.setDisable(!mapAvailable);
        statusLabel.setText(resources.getString(
                catalogueAvailable ? "start.catalogueReady" : "error.catalogueUnavailable"
        ));
        mapStatusLabel.setText(mapAvailable ? "" : resources.getString("map.scopeMapUnavailable"));
        if (!catalogueAvailable) {
            statusLabel.getStyleClass().add("error-label");
        }
        if (!mapAvailable) {
            mapStatusLabel.getStyleClass().add("error-label");
        }
        showCurrentUser();
        initializeScopes();
        startRoot.sceneProperty().addListener((observable, previous, scene) -> {
            if (scene != null) {
                refreshAvailability();
                showCurrentUser();
            }
        });
    }

    private void initializeScopes() {
        scopeButtons.put(GeographicScope.world(), scopeWORLD);
        scopeButtons.put(GeographicScope.continent(ContinentCode.EUROPE), scopeEUROPE);
        scopeButtons.put(GeographicScope.continent(ContinentCode.ASIA), scopeASIA);
        scopeButtons.put(GeographicScope.continent(ContinentCode.AFRICA), scopeAFRICA);
        scopeButtons.put(GeographicScope.continent(ContinentCode.NORTH_AMERICA), scopeNORTH_AMERICA);
        scopeButtons.put(GeographicScope.continent(ContinentCode.SOUTH_AMERICA), scopeSOUTH_AMERICA);
        scopeButtons.put(GeographicScope.continent(ContinentCode.OCEANIA), scopeOCEANIA);
        ToggleGroup group = new ToggleGroup();
        scopeButtons.forEach((scope, button) -> {
            button.setToggleGroup(group);
            button.setOnAction(event -> selectScope(scope));
            button.setTooltip(new Tooltip());
        });
        try {
            if (definition.isPresent()) {
                WorldMapDefinition map = definition.orElseThrow();
                Map<String, MapInteractionState.RegionData> regions = new LinkedHashMap<>();
                map.regions().forEach((id, region) -> regions.put(id,
                        new MapInteractionState.RegionData(region.linked(), 0, false)));
                scopeMap = new WorldMapPane(map, new MapInteractionState(regions));
                scopeMap.setMinWidth(0);
                scopeMap.setMinHeight(0);
                scopeMap.enableScopeMode(GeographyRegistry.defaultRegistry(),
                        scopePresentation::label, resources.getString("map.scopeUnavailable"),
                        this::selectScope,
                        () -> mapStatusLabel.setText(resources.getString("map.scopeUnavailable")));
                mapHost.getChildren().setAll(scopeMap);
            } else {
                mapStatusLabel.setText(resources.getString("map.scopeMapUnavailable"));
            }
        } catch (RuntimeException failure) {
            LOGGER.log(System.Logger.Level.WARNING, "Cannot render primary world map", failure);
            scopeMap = null;
            mapHost.getChildren().clear();
            mapStatusLabel.setText(resources.getString("map.scopeMapUnavailable"));
        }
        selectScope(selectedScope);
    }

    @FXML
    private void refreshAvailability() {
        snapshots.clear();
        scopeButtons.forEach((scope, button) -> button.getTooltip().setText(
                resources.getString("map.scopeQueryFailure")));
        if (availabilityService.isPresent()) {
            ScopeAvailabilityService service = availabilityService.orElseThrow();
            for (GeographicScope scope : service.supportedScopes()) {
                try {
                    snapshots.put(scope, service.findAvailability(scope));
                    var availability = snapshots.get(scope);
                    scopeButtons.get(scope).getTooltip().setText(resources.getString(
                            availability.learningAvailable() || availability.training().available()
                                    || availability.examinationAvailable() ? "map.scopeChooseMode" : "map.scopeEmpty"));
                } catch (RuntimeException failure) {
                    LOGGER.log(System.Logger.Level.WARNING,
                            "Cannot load scope availability for {0} ({1})",
                            scope, failure.getClass().getSimpleName());
                    // A failed query is unknown, not an invented empty-content snapshot.
                }
            }
        }
        if (scopeMap != null) {
            var unavailableScopes = snapshots.entrySet().stream()
                    .filter(entry -> !entry.getValue().learningAvailable()
                            && !entry.getValue().training().available()
                            && !entry.getValue().examinationAvailable())
                    .map(Map.Entry::getKey).collect(java.util.stream.Collectors.toSet());
            scopeMap.setUnavailableScopes(unavailableScopes);
        }
        selectScope(selectedScope);
    }

    public void selectScope(GeographicScope scope) {
        Objects.requireNonNull(scope, "scope");
        if (!scopeButtons.isEmpty() && !scopeButtons.containsKey(scope)) {
            throw new IllegalArgumentException("Unsupported geographic scope: " + scope);
        }
        selectedScope = scope;
        scopeButtons.forEach((value, button) -> {
            boolean selected = value.equals(scope);
            String name = scopePresentation.label(value);
            button.setSelected(selected);
            button.setText(selected ? "✓ " + name : name);
            button.setAccessibleText(selected ? MessageFormat.format(
                    resources.getString("map.scopeSelected"), name) : name);
        });
        scopeNameLabel.setText(scopePresentation.label(scope));
        if (scopeMap != null) scopeMap.selectScope(scope);
        ScopeAvailabilityService.ScopeAvailability availability = snapshots.get(scope);
        learningButton.setDisable(availability == null || !availability.learningAvailable());
        trainingButton.setDisable(availability == null || !availability.training().available());
        examinationButton.setDisable(availability == null || !availability.examinationAvailable());
        countsLabel.setText(availability == null ? "" :
                MessageFormat.format(resources.getString("map.scopeCounts"),
                        availability.eligibleIssuerCount(), availability.eligibleDocumentCount(),
                        availability.launchablePublicationCount(), availability.learningImageCount()));
        statusLabel.setText(resources.getString(!catalogueAvailable ? "error.catalogueUnavailable"
                : availability == null ? "map.scopeQueryFailure"
                : (!availability.learningAvailable() && !availability.training().available()
                        && !availability.examinationAvailable() ? "map.scopeEmpty" : "map.scopeChooseMode")));
        explainMode(learningButton, "modes.learning", availability != null && availability.learningAvailable());
        explainMode(trainingButton, "modes.training", availability != null && availability.training().available());
        explainMode(examinationButton, "modes.examination", availability != null && availability.examinationAvailable());
    }

    private void explainMode(Button button, String key, boolean available) {
        String explanation = resources.getString(available ? "map.scopeChooseMode" : "map.scopeModeUnavailable");
        if (button.getTooltip() == null) button.setTooltip(new Tooltip(explanation));
        else button.getTooltip().setText(explanation);
        button.setAccessibleText(resources.getString(key) + ": " + scopePresentation.label(selectedScope)
                + ". " + explanation);
    }

    @FXML private void openLearning() {
        if (!learningButton.isDisabled()) {
            GeographicScope scope = selectedScope;
            navigationService.show(View.LEARNING_ENTITIES,
                    LearningEntitySelectionController.class, controller -> controller.showScope(scope));
        }
    }

    @FXML private void openTraining() {
        if (!trainingButton.isDisabled()) {
            GeographicScope scope = selectedScope;
            navigationService.show(View.TRAINING_CONFIGURATION,
                    TrainingConfigurationController.class, controller -> controller.showScope(scope));
        }
    }

    @FXML private void openExamination() {
        if (!examinationButton.isDisabled()) {
            GeographicScope scope = selectedScope;
            navigationService.show(View.EXAMINATION_CONFIRMATION,
                    ExaminationConfirmationController.class, controller -> controller.showScope(scope));
        }
    }

    @FXML
    private void logout() {
        accountSessionService.ifPresent(service -> {
            service.logout();
            navigationService.resetTo(View.LOGIN);
        });
    }

    @FXML
    private void switchUser() {
        accountSessionService.ifPresent(service -> {
            service.switchUser();
            navigationService.resetTo(View.LOGIN);
        });
    }

    private void showCurrentUser() {
        if (accountSessionService.isEmpty()) {
            currentUserLabel.setText(resources.getString("account.currentUnavailable"));
            logoutButton.setDisable(true);
            switchUserButton.setDisable(true);
            return;
        }
        Optional<AuthenticatedUser> current = accountSessionService.orElseThrow().currentUser();
        if (current.isEmpty()) {
            currentUserLabel.setText(resources.getString("account.currentAnonymous"));
            logoutButton.setDisable(true);
            return;
        }
        AuthenticatedUser user = current.orElseThrow();
        currentUserLabel.setText(MessageFormat.format(
                resources.getString("account.currentUser"),
                user.displayName(),
                resources.getString("account.role." + user.role().name())
        ));
    }

    @FXML
    private void openResults() {
        if (accountSessionService.isPresent()) {
            navigationService.show(View.MY_RESULTS);
        }
    }

    @FXML
    private void openQuestionBank() {
        if (questionBankAvailable) {
            navigationService.show(View.QUESTION_BANK);
        }
    }
    @FXML
    private void openAssessmentBuilder() {
        if (assessmentBuilderAvailable) {
            navigationService.show(View.ASSESSMENT_LIST);
        }
    }


    @FXML
    private void openModeSelection() {
        if (catalogueAvailable) {
            GeographicScope scope = selectedScope;
            navigationService.show(View.MODE_SELECTION, ModeSelectionController.class,
                    controller -> controller.showScope(scope));
        }
    }

    @FXML
    private void openWorldMap() {
        if (mapAvailable) {
            navigationService.show(View.WORLD_MAP);
        }
    }


    @FXML
    private void openCatalogue() {
        if (catalogueAvailable) {
            navigationService.show(View.CATALOGUE);
        }
    }
}
