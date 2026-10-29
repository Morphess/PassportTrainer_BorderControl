package ua.passporttrainer.controller;

import java.text.MessageFormat;
import java.util.EnumSet;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.ResourceBundle;
import java.util.Set;

import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.control.Spinner;
import javafx.scene.control.SpinnerValueFactory;
import javafx.scene.control.ListView;
import javafx.scene.control.RadioButton;
import javafx.scene.control.ToggleGroup;
import javafx.scene.layout.VBox;
import ua.passporttrainer.model.AdvancedAssessmentProfile;
import ua.passporttrainer.model.AssessmentVersion;
import ua.passporttrainer.model.QuizMode;
import ua.passporttrainer.presentation.PublishedAssessmentPresentation;
import ua.passporttrainer.presentation.QuestionSetProvisionFailureFormatter;
import ua.passporttrainer.repository.RepositoryAccessException;
import ua.passporttrainer.service.AuthoredAssessmentSelectionService;
import ua.passporttrainer.service.QuestionSetProvisionException;
import ua.passporttrainer.model.QuizExecutionConfiguration;
import ua.passporttrainer.model.QuizQuestionType;
import ua.passporttrainer.model.GeographicScope;
import ua.passporttrainer.presentation.ScopePresentation;
import ua.passporttrainer.navigation.NavigationService;
import ua.passporttrainer.navigation.View;
import ua.passporttrainer.presentation.LearningEntityPresentation;
import ua.passporttrainer.presentation.QuizGenerationFailureFormatter;
import ua.passporttrainer.presentation.TrainingScopePresentation;
import ua.passporttrainer.service.LearningService;
import ua.passporttrainer.service.QuizGenerationException;
import ua.passporttrainer.service.QuizSessionCoordinator;
import ua.passporttrainer.service.TrainingConfigurationFactory;

/** Collects editable Training settings and starts one coordinator-owned session. */
public final class TrainingConfigurationController {

    private final NavigationService navigationService;
    private final QuizSessionCoordinator sessionCoordinator;
    private final LearningService learningService;
    private final TrainingConfigurationFactory configurationFactory;
    private final QuizGenerationFailureFormatter failureFormatter;
    private final ResourceBundle resources;
    private final ScopePresentation scopePresentation;
    private final AuthoredAssessmentSelectionService authoredAssessments;
    private final PublishedAssessmentPresentation publicationPresentation;
    private final QuestionSetProvisionFailureFormatter provisionFailureFormatter;
    private boolean generatedAvailable;
    @FXML private RadioButton generatedSourceButton;
    @FXML private RadioButton authoredSourceButton;
    @FXML private VBox generatedSettings;
    @FXML private VBox publishedAssessmentPanel;
    @FXML private ComboBox<Boolean> profileComboBox;
    @FXML private ListView<AssessmentVersion> publishedAssessmentList;
    @FXML private Label selectedAssessmentLabel;
    private GeographicScope returnScope = GeographicScope.world();

    @FXML
    private Label scopeContextLabel;

    @FXML
    private Spinner<Integer> questionCountSpinner;
    @FXML
    private ComboBox<TrainingScopePresentation> scopeComboBox;
    @FXML
    private CheckBox passportToCountryCheckBox;
    @FXML
    private CheckBox countryToPassportCheckBox;
    @FXML
    private CheckBox documentTypeCheckBox;
    @FXML
    private CheckBox findOrdinaryPassportCheckBox;
    @FXML
    private Label capacityLabel;
    @FXML
    private Label errorLabel;
    @FXML
    private Button startTrainingButton;

    public TrainingConfigurationController(
            NavigationService navigationService,
            QuizSessionCoordinator sessionCoordinator,
            LearningService learningService,
            TrainingConfigurationFactory configurationFactory,
            QuizGenerationFailureFormatter failureFormatter,
            AuthoredAssessmentSelectionService authoredAssessments,
            ResourceBundle resources
    ) {
        this.navigationService = Objects.requireNonNull(navigationService, "navigationService");
        this.sessionCoordinator = Objects.requireNonNull(sessionCoordinator, "sessionCoordinator");
        this.learningService = Objects.requireNonNull(learningService, "learningService");
        this.configurationFactory = Objects.requireNonNull(configurationFactory, "configurationFactory");
        this.failureFormatter = Objects.requireNonNull(failureFormatter, "failureFormatter");
        this.resources = Objects.requireNonNull(resources, "resources");
        this.scopePresentation = new ScopePresentation(resources);
        this.authoredAssessments = Objects.requireNonNull(authoredAssessments, "authoredAssessments");
        this.publicationPresentation = new PublishedAssessmentPresentation(resources);
        this.provisionFailureFormatter = new QuestionSetProvisionFailureFormatter(resources);
    }

    @FXML
    private void initialize() {
        Objects.requireNonNull(questionCountSpinner, "questionCountSpinner was not injected");
        Objects.requireNonNull(scopeComboBox, "scopeComboBox was not injected");
        Objects.requireNonNull(passportToCountryCheckBox, "passportToCountryCheckBox was not injected");
        Objects.requireNonNull(countryToPassportCheckBox, "countryToPassportCheckBox was not injected");
        Objects.requireNonNull(documentTypeCheckBox, "documentTypeCheckBox was not injected");
        Objects.requireNonNull(findOrdinaryPassportCheckBox, "findOrdinaryPassportCheckBox was not injected");
        Objects.requireNonNull(capacityLabel, "capacityLabel was not injected");
        Objects.requireNonNull(errorLabel, "errorLabel was not injected");
        Objects.requireNonNull(startTrainingButton, "startTrainingButton was not injected");

        configureScopeCells();
        scopeComboBox.valueProperty().addListener((observable, previous, current) -> updateCapacity(current));
        ToggleGroup sources = new ToggleGroup();
        generatedSourceButton.setToggleGroup(sources);
        authoredSourceButton.setToggleGroup(sources);
        generatedSourceButton.setSelected(true);
        sources.selectedToggleProperty().addListener((observable, previous, current) -> {
            setError(null);
            updateSourceSelection();
        });
        publicationPresentation.configureProfileSelector(profileComboBox, QuizMode.TRAINING);
        profileComboBox.valueProperty().addListener((observable, previous, current) -> refreshAssessments());
        publishedAssessmentList.setCellFactory(ignored -> new ListCell<>() {
            @Override
            protected void updateItem(AssessmentVersion version, boolean empty) {
                super.updateItem(version, empty);
                setText(empty || version == null ? null : publicationPresentation.label(version));
                setWrapText(true);
            }
        });
        publishedAssessmentList.getSelectionModel().selectedItemProperty().addListener(
                (observable, previous, current) -> updateSourceSelection());
        showScope(GeographicScope.world());
    }

    public void showScope(GeographicScope scope) {
        returnScope = Objects.requireNonNull(scope, "scope");
        scopeContextLabel.setText(scopePresentation.label(scope));
        scopeComboBox.getSelectionModel().clearSelection();
        scopeComboBox.getItems().clear();
        capacityLabel.setText("");
        setError(null);
        refreshAssessments();
        try {
            List<LearningEntityPresentation> entities = learningService.findEligibleEntities(scope);
            int totalDocuments = entities.stream()
                    .mapToInt(LearningEntityPresentation::documentCount)
                    .sum();
            scopeComboBox.getItems().add(TrainingScopePresentation.all(
                    scope.equals(GeographicScope.world())
                            ? resources.getString("training.scope.all")
                            : scopePresentation.label(scope),
                    totalDocuments
            ));
            entities.stream()
                    .map(entity -> TrainingScopePresentation.entity(
                            entity.entityId(),
                            entity.displayName(),
                            entity.documentCount()
                    ))
                    .forEach(scopeComboBox.getItems()::add);
            scopeComboBox.getSelectionModel().selectFirst();
            generatedAvailable = totalDocuments > 0;
        } catch (RuntimeException exception) {
            generatedAvailable = false;
            capacityLabel.setText("");
            setError(resources.getString("training.failure.loadConfiguration"));
        }
    }

    public void showForEntity(String entityId) {
        showForEntity(entityId, GeographicScope.world());
    }

    public void showForEntity(String entityId, GeographicScope scope) {
        Objects.requireNonNull(entityId, "entityId");
        if (entityId.isBlank()) {
            throw new IllegalArgumentException("entityId must not be blank");
        }
        showScope(scope);
        TrainingScopePresentation matchingScope = scopeComboBox.getItems().stream()
                .filter(item -> item.entityId().filter(entityId::equals).isPresent())
                .findFirst()
                .orElse(null);
        if (matchingScope == null) {
            scopeComboBox.getSelectionModel().clearSelection();
            startTrainingButton.setDisable(true);
            setError(resources.getString("training.failure.preselectedEntityUnavailable"));
            return;
        }
        scopeComboBox.getSelectionModel().select(matchingScope);
        setError(null);
    }

    @FXML
    private void startTraining() {
        if (authoredSourceButton.isSelected()) {
            AssessmentVersion selected = publishedAssessmentList.getSelectionModel().getSelectedItem();
            if (selected == null) {
                setError(resources.getString("examination.authored.choose"));
                return;
            }
            try {
                launch(authoredAssessments.prepare(selected, returnScope, QuizMode.TRAINING, selectedProfile()));
            } catch (QuestionSetProvisionException failure) {
                setError(provisionFailureFormatter.format(failure));
            } catch (RepositoryAccessException failure) {
                setError(resources.getString("examination.authored.error.load"));
            }
            return;
        }
        TrainingScopePresentation scope = scopeComboBox.getValue();
        if (scope == null) {
            setError(resources.getString("training.validation.scopeRequired"));
            return;
        }
        Set<QuizQuestionType> questionTypes = selectedQuestionTypes();
        if (questionTypes.isEmpty()) {
            setError(resources.getString("training.validation.questionTypeRequired"));
            return;
        }

        QuizExecutionConfiguration configuration;
        try {
            configuration = configurationFactory.create(
                    questionCountSpinner.getValue(),
                    questionTypes,
                    scope.entityId(),
                    returnScope
            );
        } catch (IllegalArgumentException exception) {
            setError(resources.getString("training.validation.invalidConfiguration"));
            return;
        }
        launch(configuration);
    }

    private void launch(QuizExecutionConfiguration configuration) {

        sessionCoordinator.configure(configuration);
        try {
            sessionCoordinator.start();
        } catch (QuizGenerationException failure) {
            setError(failureFormatter.format(failure));
            return;
        } catch (QuestionSetProvisionException failure) {
            setError(provisionFailureFormatter.format(failure));
            return;
        } catch (RuntimeException failure) {
            setError(resources.getString("training.failure.unexpected"));
            return;
        }
        navigationService.show(View.QUESTION, QuestionController.class,
                controller -> controller.showScope(returnScope));
    }

    @FXML
    private void goBack() {
        navigationService.goBack();
    }

    @FXML
    private void refreshAssessments() {
        setError(null);
        publishedAssessmentList.getItems().clear();
        try {
            publishedAssessmentList.getItems().setAll(
                    authoredAssessments.list(returnScope, QuizMode.TRAINING, selectedProfile()));
            publishedAssessmentList.setPlaceholder(publicationPresentation.placeholder(
                    selectedProfile().isPresent() ? "assessment.profile.empty" : "training.authored.empty"));
        } catch (RepositoryAccessException | QuestionSetProvisionException failure) {
            String message = resources.getString("examination.authored.error.load");
            publishedAssessmentList.setPlaceholder(new Label(message));
            setError(message);
        }
        updateSourceSelection();
    }

    private Optional<AdvancedAssessmentProfile> selectedProfile() {
        return Boolean.TRUE.equals(profileComboBox.getValue())
                ? Optional.of(AdvancedAssessmentProfile.TRAINING_20) : Optional.empty();
    }

    private void updateSourceSelection() {
        boolean authored = authoredSourceButton.isSelected();
        generatedSettings.setVisible(!authored);
        generatedSettings.setManaged(!authored);
        publishedAssessmentPanel.setVisible(authored);
        publishedAssessmentPanel.setManaged(authored);
        AssessmentVersion selected = publishedAssessmentList.getSelectionModel().getSelectedItem();
        startTrainingButton.setDisable(authored ? selected == null : !generatedAvailable);
        selectedAssessmentLabel.setText(selected == null ? "" : publicationPresentation.label(selected));
        selectedAssessmentLabel.setVisible(selected != null);
        selectedAssessmentLabel.setManaged(selected != null);
    }

    private void updateCapacity(TrainingScopePresentation scope) {
        if (scope == null) {
            capacityLabel.setText("");
            generatedAvailable = false;
            updateSourceSelection();
            return;
        }
        int maximum = scope.documentCount();
        if (maximum <= 0) {
            generatedAvailable = false;
            updateSourceSelection();
            capacityLabel.setText(resources.getString("training.failure.noEligibleData"));
            return;
        }
        int current = questionCountSpinner.getValue() == null
                ? TrainingConfigurationFactory.DEFAULT_QUESTION_COUNT
                : questionCountSpinner.getValue();
        int selected = Math.min(current, maximum);
        questionCountSpinner.setValueFactory(
                new SpinnerValueFactory.IntegerSpinnerValueFactory(1, maximum, selected)
        );
        capacityLabel.setText(MessageFormat.format(
                resources.getString("training.capacity"),
                maximum
        ));
        generatedAvailable = true;
        updateSourceSelection();
    }

    private Set<QuizQuestionType> selectedQuestionTypes() {
        EnumSet<QuizQuestionType> selected = EnumSet.noneOf(QuizQuestionType.class);
        addIfSelected(selected, passportToCountryCheckBox, QuizQuestionType.PASSPORT_TO_COUNTRY);
        addIfSelected(selected, countryToPassportCheckBox, QuizQuestionType.COUNTRY_TO_PASSPORT);
        addIfSelected(selected, documentTypeCheckBox, QuizQuestionType.DOCUMENT_TYPE);
        addIfSelected(selected, findOrdinaryPassportCheckBox, QuizQuestionType.FIND_ORDINARY_PASSPORT);
        return Set.copyOf(selected);
    }

    private static void addIfSelected(
            Set<QuizQuestionType> selected,
            CheckBox checkBox,
            QuizQuestionType questionType
    ) {
        if (checkBox.isSelected()) {
            selected.add(questionType);
        }
    }

    private void configureScopeCells() {
        scopeComboBox.setCellFactory(ignored -> scopeCell());
        scopeComboBox.setButtonCell(scopeCell());
    }

    private ListCell<TrainingScopePresentation> scopeCell() {
        return new ListCell<>() {
            @Override
            protected void updateItem(TrainingScopePresentation scope, boolean empty) {
                super.updateItem(scope, empty);
                setText(empty || scope == null ? null : MessageFormat.format(
                        resources.getString("training.scope.item"),
                        scope.displayName(),
                        scope.documentCount()
                ));
            }
        };
    }

    private void setError(String message) {
        boolean visible = message != null && !message.isBlank();
        errorLabel.setText(visible ? message : "");
        errorLabel.setVisible(visible);
        errorLabel.setManaged(visible);
    }
}
