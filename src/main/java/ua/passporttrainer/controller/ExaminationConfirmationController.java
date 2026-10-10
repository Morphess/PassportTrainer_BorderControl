package ua.passporttrainer.controller;

import java.text.MessageFormat;
import java.util.Objects;
import java.util.ResourceBundle;

import javafx.fxml.FXML;
import javafx.scene.control.Label;
import javafx.scene.control.Button;
import javafx.scene.control.ListCell;
import javafx.scene.control.ListView;
import javafx.scene.control.RadioButton;
import javafx.scene.control.ToggleGroup;
import javafx.scene.layout.VBox;
import ua.passporttrainer.model.AssessmentVersion;
import ua.passporttrainer.model.GeographicScope;
import ua.passporttrainer.model.GeographicScopePolicy;
import ua.passporttrainer.presentation.ScopePresentation;
import ua.passporttrainer.model.QuizExecutionConfiguration;
import ua.passporttrainer.model.QuizMode;
import ua.passporttrainer.navigation.NavigationService;
import ua.passporttrainer.navigation.View;
import ua.passporttrainer.presentation.QuizGenerationFailureFormatter;
import ua.passporttrainer.presentation.QuestionSetProvisionFailureFormatter;
import ua.passporttrainer.repository.RepositoryAccessException;
import ua.passporttrainer.service.ExaminationConfigurationFactory;
import ua.passporttrainer.service.QuizGenerationException;
import ua.passporttrainer.service.PublishedAssessmentQueryService;
import ua.passporttrainer.service.QuestionSetProvisionException;
import ua.passporttrainer.service.QuizSessionCoordinator;

/** Selects a source and confirms one generated or exact published Examination. */
public final class ExaminationConfirmationController {
    private final NavigationService navigationService;
    private final QuizSessionCoordinator sessionCoordinator;
    private final ExaminationConfigurationFactory configurationFactory;
    private final QuizGenerationFailureFormatter failureFormatter;
    private final PublishedAssessmentQueryService publishedAssessments;
    private final QuestionSetProvisionFailureFormatter provisionFailureFormatter;
    private final ResourceBundle resources;
    private final ScopePresentation scopePresentation;
    private GeographicScope returnScope = GeographicScope.world();

    @FXML private Label scopeContextLabel;

    public void showScope(GeographicScope scope) {
        returnScope = Objects.requireNonNull(scope, "scope");
        scopeContextLabel.setText(scopePresentation.label(scope));
        refreshAssessments();
    }

    @FXML private RadioButton generatedSourceButton;
    @FXML private RadioButton authoredSourceButton;
    @FXML private VBox publishedAssessmentPanel;
    @FXML private ListView<AssessmentVersion> publishedAssessmentList;
    @FXML private Label selectedAssessmentLabel;
    @FXML private Label selectedDescriptionLabel;
    @FXML private Label policySummaryLabel;
    @FXML private Label questionCountLabel;
    @FXML private Label optionCountHeading;
    @FXML private Label optionCountLabel;
    @FXML private Label errorLabel;
    @FXML private Button startExaminationButton;

    public ExaminationConfirmationController(
            NavigationService navigationService, QuizSessionCoordinator sessionCoordinator,
            ExaminationConfigurationFactory configurationFactory,
            QuizGenerationFailureFormatter failureFormatter,
            PublishedAssessmentQueryService publishedAssessments, ResourceBundle resources
    ) {
        this.navigationService = Objects.requireNonNull(navigationService, "navigationService");
        this.sessionCoordinator = Objects.requireNonNull(sessionCoordinator, "sessionCoordinator");
        this.configurationFactory = Objects.requireNonNull(configurationFactory, "configurationFactory");
        this.failureFormatter = Objects.requireNonNull(failureFormatter, "failureFormatter");
        this.publishedAssessments = Objects.requireNonNull(publishedAssessments, "publishedAssessments");
        this.resources = Objects.requireNonNull(resources, "resources");
        this.scopePresentation = new ScopePresentation(resources);
        provisionFailureFormatter = new QuestionSetProvisionFailureFormatter(resources);
    }

    @FXML
    private void initialize() {
        ToggleGroup sources = new ToggleGroup();
        generatedSourceButton.setToggleGroup(sources);
        authoredSourceButton.setToggleGroup(sources);
        generatedSourceButton.setSelected(true);
        sources.selectedToggleProperty().addListener((observable, previous, current) -> {
            setError(null);
            updateSelection();
        });
        publishedAssessmentList.setCellFactory(ignored -> new ListCell<>() {
            @Override
            protected void updateItem(AssessmentVersion version, boolean empty) {
                super.updateItem(version, empty);
                setText(empty || version == null ? null : publicationLabel(version));
                setWrapText(true);
            }
        });
        publishedAssessmentList.getSelectionModel().selectedItemProperty().addListener(
                (observable, previous, current) -> updateSelection());
        showScope(GeographicScope.world());
    }

    @FXML
    private void refreshAssessments() {
        setError(null);
        publishedAssessmentList.getSelectionModel().clearSelection();
        publishedAssessmentList.getItems().clear();
        try {
            publishedAssessmentList.getItems().setAll(publishedAssessments.listLaunchableAssessments(returnScope));
            publishedAssessmentList.setPlaceholder(new Label(resources.getString("examination.authored.empty")));
        } catch (RepositoryAccessException | QuestionSetProvisionException failure) {
            String message = resources.getString("examination.authored.error.load");
            publishedAssessmentList.setPlaceholder(new Label(message));
            setError(message);
        }
        updateSelection();
    }

    private void updateSelection() {
        boolean authored = authoredSourceButton.isSelected();
        setVisible(publishedAssessmentPanel, authored);
        setVisible(optionCountHeading, !authored);
        setVisible(optionCountLabel, !authored);
        AssessmentVersion selected = publishedAssessmentList.getSelectionModel().getSelectedItem();
        startExaminationButton.setDisable(authored && selected == null);
        if (!authored) {
            questionCountLabel.setText(Integer.toString(ExaminationConfigurationFactory.QUESTION_COUNT));
            setVisible(selectedAssessmentLabel, false);
            setVisible(selectedDescriptionLabel, false);
            setVisible(policySummaryLabel, false);
            return;
        }
        questionCountLabel.setText(selected == null ? "—" : Integer.toString(selected.totalQuestionCount()));
        setVisible(selectedAssessmentLabel, selected != null);
        setVisible(selectedDescriptionLabel, selected != null && selected.description().isPresent());
        setVisible(policySummaryLabel, selected != null);
        if (selected != null) {
            selectedAssessmentLabel.setText(MessageFormat.format(
                    resources.getString("examination.authored.selected"),
                    selected.title(), selected.versionNumber()));
            selectedDescriptionLabel.setText(selected.description().orElse(""));
            policySummaryLabel.setText(policyLabel(selected));
        }
    }

    private String publicationLabel(AssessmentVersion version) {
        return MessageFormat.format(resources.getString("examination.authored.item"),
                version.title(), version.versionNumber(), version.totalQuestionCount(), policyLabel(version))
                + " · " + scopePresentation.label(version.geographicScope());
    }

    private String policyLabel(AssessmentVersion version) {
        String duration = version.duration().map(value -> MessageFormat.format(
                resources.getString("examination.authored.duration"), value.toSeconds()))
                .orElseGet(() -> resources.getString("examination.authored.untimed"));
        String threshold = version.passThresholdPercent().isPresent()
                ? MessageFormat.format(resources.getString("examination.authored.threshold"),
                        version.passThresholdPercent().getAsInt())
                : resources.getString("examination.authored.noThreshold");
        return resources.getString("examination.source." + version.source().name()) + " · " + duration + " · " + threshold;
    }

    @FXML
    private void startExamination() {
        try {
            QuizExecutionConfiguration configuration;
            if (authoredSourceButton.isSelected()) {
                AssessmentVersion selected = publishedAssessmentList.getSelectionModel().getSelectedItem();
                if (selected == null) {
                    setError(resources.getString("examination.authored.choose"));
                    return;
                }
                configuration = new QuizExecutionConfiguration(QuizMode.EXAMINATION,
                        selected.executionDefinition());
            } else {
                configuration = QuizExecutionConfiguration.generated(configurationFactory.create(),
                        returnScope, GeographicScopePolicy.forScope(returnScope));
            }
            sessionCoordinator.configure(configuration);
            sessionCoordinator.start();
        } catch (QuestionSetProvisionException failure) {
            setError(provisionFailureFormatter.format(failure));
            return;
        } catch (QuizGenerationException failure) {
            setError(failureFormatter.format(failure));
            return;
        } catch (RuntimeException failure) {
            setError(resources.getString("examination.failure.unexpected"));
            return;
        }
        navigationService.show(View.QUESTION, QuestionController.class,
                controller -> controller.showScope(returnScope));
    }

    @FXML
    private void goBack() {
        navigationService.goBack();
    }

    private void setError(String message) {
        errorLabel.setText(message == null ? "" : message);
        setVisible(errorLabel, message != null && !message.isBlank());
    }

    private static void setVisible(javafx.scene.Node node, boolean visible) {
        node.setVisible(visible);
        node.setManaged(visible);
    }
}
