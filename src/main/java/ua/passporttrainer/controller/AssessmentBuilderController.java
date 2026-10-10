package ua.passporttrainer.controller;

import java.text.MessageFormat;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.ResourceBundle;

import javafx.collections.FXCollections;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.ListView;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;
import javafx.util.StringConverter;
import ua.passporttrainer.model.AssessmentDefinition;
import ua.passporttrainer.model.AssessmentDraftDefinition;
import ua.passporttrainer.model.AssessmentOrderingPolicy;
import ua.passporttrainer.model.AssessmentState;
import ua.passporttrainer.model.AssessmentVersion;
import ua.passporttrainer.model.GeneratedComponentDefinition;
import ua.passporttrainer.model.ContinentCode;
import ua.passporttrainer.model.GeographicScope;
import ua.passporttrainer.model.QuestionVersion;
import ua.passporttrainer.navigation.NavigationService;
import ua.passporttrainer.presentation.AssessmentQuestionPresentation;
import ua.passporttrainer.presentation.AssessmentQuestionPresentationMapper;
import ua.passporttrainer.service.AdminAssessmentService;
import ua.passporttrainer.service.AssessmentPublicationException;
import ua.passporttrainer.service.AuthorizationException;

/** ADMIN-only assessment draft editor and immutable published-snapshot viewer. */
public final class AssessmentBuilderController {

    private final NavigationService navigationService;
    private final AdminAssessmentService assessmentService;
    private final AssessmentActionConfirmation actionConfirmation;
    private final AssessmentQuestionPresentationMapper questionMapper;
    private final ResourceBundle resources;

    private String assessmentId;
    private Runnable changedCallback = () -> {
    };
    private boolean readOnly;
    private boolean loading;
    private final List<QuestionVersion> selectedVersions = new ArrayList<>();

    @FXML
    private Label builderTitleLabel;
    @FXML
    private Label lifecycleValueLabel;
    @FXML
    private Label versionValueLabel;
    @FXML
    private Label statusLabel;
    @FXML
    private Label previewLabel;
    @FXML
    private ComboBox<GeographicScope> geographicScopeComboBox;
    @FXML
    private Label geographicCompatibilityLabel;
    @FXML
    private TextField titleField;
    @FXML
    private TextArea descriptionField;
    @FXML
    private ComboBox<AssessmentOrderingPolicy> orderingPolicyComboBox;
    @FXML
    private CheckBox randomizeOptionsCheckBox;
    @FXML
    private TextField durationField;
    @FXML
    private TextField passThresholdField;
    @FXML
    private CheckBox hybridCheckBox;
    @FXML
    private TextField generatedCountField;
    @FXML
    private ListView<AssessmentQuestionPresentation> availableQuestionsList;
    @FXML
    private ListView<AssessmentQuestionPresentation> selectedQuestionsList;
    @FXML
    private Button saveButton;
    @FXML
    private Button addQuestionButton;
    @FXML
    private Button removeQuestionButton;
    @FXML
    private Button moveUpButton;
    @FXML
    private Button moveDownButton;
    @FXML
    private Button publishButton;
    @FXML
    private Button newDraftButton;

    public AssessmentBuilderController(
            NavigationService navigationService,
            AdminAssessmentService assessmentService,
            AssessmentActionConfirmation actionConfirmation,
            AssessmentQuestionPresentationMapper questionMapper,
            ResourceBundle resources
    ) {
        this.navigationService = Objects.requireNonNull(navigationService, "navigationService");
        this.assessmentService = Objects.requireNonNull(
                assessmentService, "assessmentService"
        );
        this.actionConfirmation = Objects.requireNonNull(
                actionConfirmation, "actionConfirmation"
        );
        this.questionMapper = Objects.requireNonNull(questionMapper, "questionMapper");
        this.resources = Objects.requireNonNull(resources, "resources");
        assessmentService.requireAdminAccess();
    }

    @FXML
    private void initialize() {
        requireInjectedFields();
        configureOrderingPolicies();
        configureGeographicScopes();
        lifecycleValueLabel.setText(resources.getString("assessmentBuilder.lifecycle.DRAFT"));
        versionValueLabel.setText(resources.getString("assessmentBuilder.version.unsaved"));
        hideStatus();
        selectedQuestionsList.getSelectionModel().selectedItemProperty().addListener(
                (observable, previous, current) -> updateQuestionActions()
        );
        availableQuestionsList.getSelectionModel().selectedItemProperty().addListener(
                (observable, previous, current) -> updateQuestionActions()
        );
        orderingPolicyComboBox.valueProperty().addListener(
                (observable, previous, current) -> updatePreview()
        );
        randomizeOptionsCheckBox.selectedProperty().addListener(
                (observable, previous, current) -> updatePreview()
        );
        durationField.textProperty().addListener(
                (observable, previous, current) -> updatePreview()
        );
        passThresholdField.textProperty().addListener(
                (observable, previous, current) -> updatePreview()
        );
        hybridCheckBox.selectedProperty().addListener((observable, previous, current) -> {
            generatedCountField.setDisable(readOnly || !current);
            updatePreview();
        });
        generatedCountField.textProperty().addListener((observable, previous, current) -> updatePreview());
        updateReadOnlyState(false);
        updatePreview();
    }

    public void createNew(Runnable changedCallback) {
        this.changedCallback = Objects.requireNonNull(changedCallback, "changedCallback");
        builderTitleLabel.setText(resources.getString("assessmentBuilder.editor.createTitle"));
        refreshAvailableQuestions();
    }

    public void editDraft(String assessmentId, Runnable changedCallback) {
        this.changedCallback = Objects.requireNonNull(changedCallback, "changedCallback");
        this.assessmentId = requireText(assessmentId, "assessmentId");
        loadDraft();
    }

    public void viewPublished(
            String assessmentId,
            String versionId,
            Runnable changedCallback
    ) {
        this.changedCallback = Objects.requireNonNull(changedCallback, "changedCallback");
        this.assessmentId = requireText(assessmentId, "assessmentId");
        try {
            AssessmentDefinition assessment = assessmentService.findAssessment(assessmentId)
                    .orElseThrow(() -> new IllegalArgumentException(
                            "Unknown authored assessment ID: " + assessmentId
                    ));
            AssessmentVersion version = assessmentService.findVersion(versionId)
                    .orElseThrow(() -> new IllegalArgumentException(
                            "Unknown assessment version ID: " + versionId
                    ));
            if (!version.assessmentId().equals(assessmentId)) {
                throw new IllegalArgumentException(
                        "Assessment version does not belong to the selected assessment"
                );
            }
            showPublishedVersion(assessment, version);
        } catch (AuthorizationException exception) {
            updateReadOnlyState(true);
            showStatus("assessmentBuilder.error.accessDenied", true);
        } catch (RuntimeException exception) {
            updateReadOnlyState(true);
            showStatus("assessmentBuilder.error.load", true);
        }
    }
    public void viewArchivedDraft(String assessmentId, Runnable changedCallback) {
        this.changedCallback = Objects.requireNonNull(changedCallback, "changedCallback");
        this.assessmentId = requireText(assessmentId, "assessmentId");
        loading = true;
        try {
            AssessmentDraftDefinition definition = assessmentService.previewDraftDefinition(
                    assessmentId
            );
            geographicScopeComboBox.getSelectionModel().select(definition.draft().geographicScope());
            if (definition.assessment().state() != AssessmentState.ARCHIVED) {
                throw new IllegalStateException("Retained definition is not archived");
            }
            builderTitleLabel.setText(resources.getString(
                    "assessmentBuilder.editor.archivedDraftTitle"
            ));
            lifecycleValueLabel.setText(
                    resources.getString("assessmentBuilder.lifecycle.ARCHIVED")
            );
            versionValueLabel.setText(MessageFormat.format(
                    resources.getString("assessmentBuilder.editor.archivedDraftVersion"),
                    definition.draft().versionNumber()
            ));
            titleField.setText(definition.assessment().title());
            descriptionField.setText(definition.assessment().description().orElse(""));
            orderingPolicyComboBox.getSelectionModel().select(
                    definition.draft().orderingPolicy()
            );
            randomizeOptionsCheckBox.setSelected(definition.draft().randomizeOptions());
            durationField.setText(definition.draft().duration()
                    .map(duration -> Long.toString(duration.toMinutes()))
                    .orElse(""));
            passThresholdField.setText(
                    definition.draft().passThresholdPercent().isPresent()
                            ? Integer.toString(
                                    definition.draft().passThresholdPercent().getAsInt()
                            )
                            : ""
            );
            showSelectedQuestions(definition.draft().questionVersionIds());
            availableQuestionsList.getItems().clear();
            updateReadOnlyState(true);
            newDraftButton.setVisible(false);
            newDraftButton.setManaged(false);
            updatePreview();
        } catch (AuthorizationException exception) {
            updateReadOnlyState(true);
            showStatus("assessmentBuilder.error.accessDenied", true);
        } catch (RuntimeException exception) {
            updateReadOnlyState(true);
            showStatus("assessmentBuilder.error.load", true);
        } finally {
            loading = false;
        }
    }


    private void configureGeographicScopes() {
        geographicScopeComboBox.getItems().add(GeographicScope.world());
        for (ContinentCode code : ContinentCode.values()) {
            geographicScopeComboBox.getItems().add(GeographicScope.continent(code));
        }
        geographicScopeComboBox.setConverter(new StringConverter<>() {
            @Override
            public String toString(GeographicScope value) {
                return value == null ? "" : resources.getString(value.continentCode()
                        .map(code -> "geography.continent." + code.name())
                        .orElse("geography.scope.WORLD"));
            }

            @Override
            public GeographicScope fromString(String value) {
                throw new UnsupportedOperationException("Geographic scope is not editable text");
            }
        });
        geographicScopeComboBox.getSelectionModel().select(GeographicScope.world());
        geographicScopeComboBox.valueProperty().addListener((observable, previous, current) -> {
            if (loading || readOnly || current == null) {
                return;
            }
            try {
                if (assessmentId != null) {
                    assessmentService.configureGeographicScope(assessmentId, current);
                    changedCallback.run();
                }
                updateGeographicCompatibility();
                refreshAvailableQuestions();
            } catch (AuthorizationException exception) {
                restoreGeographicScope(previous);
                updateReadOnlyState(true);
                showStatus("assessmentBuilder.error.accessDenied", true);
            } catch (IllegalArgumentException | IllegalStateException exception) {
                restoreGeographicScope(previous);
                showStatus("assessmentBuilder.validation.invalid", true);
            } catch (RuntimeException exception) {
                restoreGeographicScope(previous);
                showStatus("assessmentBuilder.save.failure", true);
            }
        });
        updateGeographicCompatibility();
    }

    private void restoreGeographicScope(GeographicScope scope) {
        loading = true;
        try {
            geographicScopeComboBox.getSelectionModel().select(scope);
            updateGeographicCompatibility();
        } finally {
            loading = false;
        }
    }

    private void updateGeographicCompatibility() {
        GeographicScope scope = geographicScopeComboBox.getValue();
        List<String> incompatible = selectedVersions.stream()
                .filter(version -> !version.applicability().compatibleWith(scope))
                .map(QuestionVersion::prompt)
                .toList();
        geographicCompatibilityLabel.setText(incompatible.isEmpty()
                ? resources.getString("geography.compatibility.all")
                : MessageFormat.format(resources.getString("geography.compatibility.incompatible"),
                        String.join(", ", incompatible)));
    }

    private void configureOrderingPolicies() {
        orderingPolicyComboBox.setItems(FXCollections.observableArrayList(
                AssessmentOrderingPolicy.values()
        ));
        orderingPolicyComboBox.setConverter(new StringConverter<>() {
            @Override
            public String toString(AssessmentOrderingPolicy value) {
                return value == null
                        ? ""
                        : resources.getString("assessmentBuilder.ordering." + value.name());
            }

            @Override
            public AssessmentOrderingPolicy fromString(String value) {
                throw new UnsupportedOperationException("Ordering policy is not editable text");
            }
        });
        orderingPolicyComboBox.getSelectionModel().select(AssessmentOrderingPolicy.FIXED);
    }

    @FXML
    private void saveDraft() {
        saveDraftInternal();
    }

    private boolean saveDraftInternal() {
        if (readOnly) {
            return false;
        }
        try {
            Optional<GeneratedComponentDefinition> generated = hybridCheckBox.isSelected()
                    ? Optional.of(GeneratedComponentDefinition.global(Integer.parseInt(generatedCountField.getText().trim())))
                    : Optional.empty();
            Optional<String> description = optionalText(descriptionField.getText());
            if (assessmentId == null) {
                AssessmentDraftDefinition created = assessmentService.createDraftAssessment(
                        titleField.getText().trim(), description
                );
                assessmentId = created.assessment().assessmentId();
            } else {
                assessmentService.updateDraftMetadata(
                        assessmentId, titleField.getText().trim(), description
                );
            }
            assessmentService.configureGeographicScope(
                    assessmentId,
                    Objects.requireNonNull(geographicScopeComboBox.getValue(), "geographicScope")
            );
            assessmentService.configurePolicies(
                    assessmentId,
                    Objects.requireNonNull(
                            orderingPolicyComboBox.getValue(), "orderingPolicy"
                    ),
                    randomizeOptionsCheckBox.isSelected(),
                    parseDuration(),
                    parsePassThreshold()
            );
            assessmentService.configureGeneratedComponent(assessmentId, generated);
            loadDraft();
            showStatus("assessmentBuilder.save.success", false);
            changedCallback.run();
            return true;
        } catch (AuthorizationException exception) {
            updateReadOnlyState(true);
            showStatus("assessmentBuilder.error.accessDenied", true);
        } catch (IllegalArgumentException | IllegalStateException exception) {
            showStatus("assessmentBuilder.validation.invalid", true);
        } catch (RuntimeException exception) {
            showStatus("assessmentBuilder.save.failure", true);
        }
        return false;
    }

    @FXML
    private void addQuestion() {
        if (readOnly || assessmentId == null) {
            showStatus("assessmentBuilder.validation.saveFirst", true);
            return;
        }
        AssessmentQuestionPresentation selected = availableQuestionsList
                .getSelectionModel().getSelectedItem();
        if (selected == null) {
            return;
        }
        try {
            assessmentService.selectQuestion(assessmentId, selected.versionId());
            refreshQuestionSelections();
            showStatus("assessmentBuilder.question.added", false);
            changedCallback.run();
        } catch (AuthorizationException exception) {
            updateReadOnlyState(true);
            showStatus("assessmentBuilder.error.accessDenied", true);
        } catch (RuntimeException exception) {
            showStatus("assessmentBuilder.question.failure", true);
        }
    }

    @FXML
    private void removeQuestion() {
        AssessmentQuestionPresentation selected = selectedQuestionsList
                .getSelectionModel().getSelectedItem();
        if (readOnly || selected == null) {
            return;
        }
        try {
            assessmentService.removeQuestion(assessmentId, selected.versionId());
            refreshQuestionSelections();
            showStatus("assessmentBuilder.question.removed", false);
            changedCallback.run();
        } catch (AuthorizationException exception) {
            updateReadOnlyState(true);
            showStatus("assessmentBuilder.error.accessDenied", true);
        } catch (RuntimeException exception) {
            showStatus("assessmentBuilder.question.failure", true);
        }
    }

    @FXML
    private void moveQuestionUp() {
        moveSelectedQuestion(-1);
    }

    @FXML
    private void moveQuestionDown() {
        moveSelectedQuestion(1);
    }

    private void moveSelectedQuestion(int offset) {
        if (readOnly) {
            return;
        }
        int selectedIndex = selectedQuestionsList.getSelectionModel().getSelectedIndex();
        int targetIndex = selectedIndex + offset;
        if (selectedIndex < 0 || targetIndex < 0
                || targetIndex >= selectedQuestionsList.getItems().size()) {
            return;
        }
        List<String> orderedIds = selectedQuestionsList.getItems().stream()
                .map(AssessmentQuestionPresentation::versionId)
                .collect(java.util.stream.Collectors.toCollection(ArrayList::new));
        String moved = orderedIds.remove(selectedIndex);
        orderedIds.add(targetIndex, moved);
        try {
            assessmentService.reorderQuestions(assessmentId, orderedIds);
            refreshQuestionSelections();
            selectedQuestionsList.getSelectionModel().select(targetIndex);
            showStatus("assessmentBuilder.question.reordered", false);
            changedCallback.run();
        } catch (AuthorizationException exception) {
            updateReadOnlyState(true);
            showStatus("assessmentBuilder.error.accessDenied", true);
        } catch (RuntimeException exception) {
            showStatus("assessmentBuilder.question.failure", true);
        }
    }

    @FXML
    private void publishAssessment() {
        if (readOnly || !saveDraftInternal()) {
            return;
        }
        AssessmentDraftDefinition draft = assessmentService.previewDraftDefinition(assessmentId);
        if (!actionConfirmation.confirmPublish(
                draft.assessment().title(), draft.draft().totalQuestionCount()
        )) {
            showStatus("assessmentBuilder.publish.cancelled", false);
            return;
        }
        try {
            AssessmentVersion published = assessmentService.publish(assessmentId);
            AssessmentDefinition assessment = assessmentService.findAssessment(assessmentId)
                    .orElseThrow();
            showPublishedVersion(assessment, published);
            showStatus("assessmentBuilder.publish.success", false);
            changedCallback.run();
        } catch (AuthorizationException exception) {
            updateReadOnlyState(true);
            showStatus("assessmentBuilder.error.accessDenied", true);
        } catch (AssessmentPublicationException exception) {
            showStatus("assessmentBuilder.preflight." + exception.reason().name(), true);
        } catch (IllegalArgumentException | IllegalStateException exception) {
            showStatus("assessmentBuilder.validation.invalid", true);
        } catch (RuntimeException exception) {
            showStatus("assessmentBuilder.publish.failure", true);
        }
    }

    @FXML
    private void startNextDraft() {
        if (assessmentId == null) {
            return;
        }
        try {
            assessmentService.createNextDraft(assessmentId);
            loadDraft();
            showStatus("assessmentBuilder.nextDraft.success", false);
            changedCallback.run();
        } catch (AuthorizationException exception) {
            updateReadOnlyState(true);
            showStatus("assessmentBuilder.error.accessDenied", true);
        } catch (RuntimeException exception) {
            showStatus("assessmentBuilder.error.action", true);
        }
    }

    private void refreshQuestionSelections() {
        AssessmentDraftDefinition definition = assessmentService.previewDraftDefinition(
                assessmentId
        );
        showSelectedQuestions(definition.draft().questionVersionIds());
        refreshAvailableQuestions();
        updatePreview();
    }

    private void loadDraft() {
        loading = true;
        try {
            AssessmentDraftDefinition definition = assessmentService.previewDraftDefinition(
                    assessmentId
            );
            geographicScopeComboBox.getSelectionModel().select(definition.draft().geographicScope());
            builderTitleLabel.setText(resources.getString("assessmentBuilder.editor.editTitle"));
            lifecycleValueLabel.setText(resources.getString("assessmentBuilder.lifecycle.DRAFT"));
            versionValueLabel.setText(MessageFormat.format(
                    resources.getString("assessmentBuilder.editor.draftVersion"),
                    definition.draft().versionNumber()
            ));
            titleField.setText(definition.assessment().title());
            descriptionField.setText(definition.assessment().description().orElse(""));
            orderingPolicyComboBox.getSelectionModel().select(
                    definition.draft().orderingPolicy()
            );
            randomizeOptionsCheckBox.setSelected(definition.draft().randomizeOptions());
            durationField.setText(definition.draft().duration()
                    .map(duration -> Long.toString(duration.toMinutes()))
                    .orElse(""));
            passThresholdField.setText(
                    definition.draft().passThresholdPercent().isPresent()
                            ? Integer.toString(
                                    definition.draft().passThresholdPercent().getAsInt()
                            )
                            : ""
            );
            showGeneratedComponent(definition.draft().generatedComponent());
            showSelectedQuestions(definition.draft().questionVersionIds());
            updateReadOnlyState(false);
            refreshAvailableQuestions();
            updatePreview();
        } catch (AuthorizationException exception) {
            updateReadOnlyState(true);
            showStatus("assessmentBuilder.error.accessDenied", true);
        } catch (RuntimeException exception) {
            updateReadOnlyState(true);
            showStatus("assessmentBuilder.error.load", true);
        } finally {
            loading = false;
        }
    }

    private void showPublishedVersion(
            AssessmentDefinition assessment,
            AssessmentVersion version
    ) {
        loading = true;
        try {
            geographicScopeComboBox.getSelectionModel().select(version.geographicScope());
            builderTitleLabel.setText(resources.getString("assessmentBuilder.editor.viewTitle"));
            lifecycleValueLabel.setText(resources.getString(
                    "assessmentBuilder.lifecycle." + assessment.state().name()
            ));
            versionValueLabel.setText(MessageFormat.format(
                    resources.getString("assessmentBuilder.editor.publishedVersion"),
                    version.versionNumber()
            ));
            titleField.setText(version.title());
            descriptionField.setText(version.description().orElse(""));
            orderingPolicyComboBox.getSelectionModel().select(version.orderingPolicy());
            randomizeOptionsCheckBox.setSelected(version.randomizeOptions());
            durationField.setText(version.duration()
                    .map(duration -> Long.toString(duration.toMinutes()))
                    .orElse(""));
            passThresholdField.setText(
                    version.passThresholdPercent().isPresent()
                            ? Integer.toString(version.passThresholdPercent().getAsInt())
                            : ""
            );
            showGeneratedComponent(version.generatedComponent());
            showSelectedQuestions(version.questionVersionIds());
            availableQuestionsList.getItems().clear();
            updateReadOnlyState(true);
            newDraftButton.setVisible(assessment.state() == AssessmentState.PUBLISHED);
            newDraftButton.setManaged(assessment.state() == AssessmentState.PUBLISHED);
            newDraftButton.setDisable(assessment.state() != AssessmentState.PUBLISHED);
            updatePreview();
        } finally {
            loading = false;
        }
    }

    private void showGeneratedComponent(Optional<GeneratedComponentDefinition> component) {
        hybridCheckBox.setSelected(component.isPresent());
        generatedCountField.setText(component.map(value -> Integer.toString(value.questionCount())).orElse(""));
    }

    private void showSelectedQuestions(List<String> versionIds) {
        List<AssessmentQuestionPresentation> selected = new ArrayList<>();
        List<QuestionVersion> exactVersions = new ArrayList<>();
        for (String versionId : versionIds) {
            QuestionVersion version = assessmentService.findQuestionVersion(versionId)
                    .orElseThrow(() -> new IllegalStateException(
                            "Missing selected question version: " + versionId
                    ));
            selected.add(questionMapper.map(version));
            exactVersions.add(version);
        }
        selectedVersions.clear();
        selectedVersions.addAll(exactVersions);
        selectedQuestionsList.getItems().setAll(selected);
        updateGeographicCompatibility();
    }

    private void refreshAvailableQuestions() {
        if (readOnly) {
            availableQuestionsList.getItems().clear();
            return;
        }
        List<String> selectedIds = selectedQuestionsList.getItems().stream()
                .map(AssessmentQuestionPresentation::versionId)
                .toList();
        List<AssessmentQuestionPresentation> available = assessmentService
                .listSelectableQuestionVersions(geographicScopeComboBox.getValue()).stream()
                .filter(version -> !selectedIds.contains(version.versionId()))
                .map(questionMapper::map)
                .toList();
        availableQuestionsList.getItems().setAll(available);
        updateQuestionActions();
    }

    private void updateReadOnlyState(boolean readOnly) {
        this.readOnly = readOnly;
        titleField.setEditable(!readOnly);
        descriptionField.setEditable(!readOnly);
        orderingPolicyComboBox.setDisable(readOnly);
        geographicScopeComboBox.setDisable(readOnly);
        randomizeOptionsCheckBox.setDisable(readOnly);
        durationField.setEditable(!readOnly);
        passThresholdField.setEditable(!readOnly);
        hybridCheckBox.setDisable(readOnly);
        generatedCountField.setDisable(readOnly || !hybridCheckBox.isSelected());
        saveButton.setDisable(readOnly);
        addQuestionButton.setDisable(readOnly);
        removeQuestionButton.setDisable(readOnly);
        moveUpButton.setDisable(readOnly);
        moveDownButton.setDisable(readOnly);
        publishButton.setDisable(readOnly);
        newDraftButton.setVisible(readOnly);
        newDraftButton.setManaged(readOnly);
        newDraftButton.setDisable(true);
        updateQuestionActions();
    }

    private void updateQuestionActions() {
        AssessmentQuestionPresentation available = availableQuestionsList
                .getSelectionModel().getSelectedItem();
        int selectedIndex = selectedQuestionsList.getSelectionModel().getSelectedIndex();
        addQuestionButton.setDisable(readOnly || assessmentId == null || available == null);
        removeQuestionButton.setDisable(readOnly || selectedIndex < 0);
        moveUpButton.setDisable(readOnly || selectedIndex <= 0);
        moveDownButton.setDisable(
                readOnly || selectedIndex < 0
                        || selectedIndex >= selectedQuestionsList.getItems().size() - 1
        );
    }

    private void updatePreview() {
        AssessmentOrderingPolicy policy = orderingPolicyComboBox.getValue();
        String policyLabel = policy == null
                ? resources.getString("assessmentBuilder.ordering.FIXED")
                : resources.getString("assessmentBuilder.ordering." + policy.name());
        previewLabel.setText(MessageFormat.format(
                resources.getString("assessmentBuilder.preview.summary"),
                selectedQuestionsList.getItems().size(),
                policyLabel,
                randomizeOptionsCheckBox.isSelected()
                        ? resources.getString("common.yes")
                        : resources.getString("common.no"),
                durationField.getText().isBlank()
                        ? resources.getString("assessmentBuilder.policy.none")
                        : durationField.getText().trim(),
                passThresholdField.getText().isBlank()
                        ? resources.getString("assessmentBuilder.policy.none")
                        : passThresholdField.getText().trim()
        ) + " " + (hybridCheckBox.isSelected()
                ? MessageFormat.format(resources.getString("assessmentBuilder.preview.hybrid"), generatedCountField.getText().trim())
                : resources.getString("assessmentBuilder.preview.authored")));
    }

    private Optional<Duration> parseDuration() {
        String value = durationField.getText().trim();
        if (value.isEmpty()) {
            return Optional.empty();
        }
        try {
            return Optional.of(Duration.ofMinutes(Long.parseLong(value)));
        } catch (NumberFormatException | ArithmeticException exception) {
            throw new IllegalArgumentException("Duration must be whole minutes", exception);
        }
    }

    private OptionalInt parsePassThreshold() {
        String value = passThresholdField.getText().trim();
        if (value.isEmpty()) {
            return OptionalInt.empty();
        }
        try {
            return OptionalInt.of(Integer.parseInt(value));
        } catch (NumberFormatException exception) {
            throw new IllegalArgumentException("Pass threshold must be a whole percentage", exception);
        }
    }

    private static Optional<String> optionalText(String value) {
        String normalized = Objects.requireNonNull(value, "value").trim();
        return normalized.isEmpty() ? Optional.empty() : Optional.of(normalized);
    }

    @FXML
    private void goBack() {
        navigationService.goBack();
    }

    private void showStatus(String resourceKey, boolean error) {
        statusLabel.setText(resources.getString(resourceKey));
        statusLabel.getStyleClass().removeAll("support-label", "error-label", "success-label");
        statusLabel.getStyleClass().add(error ? "error-label" : "success-label");
        statusLabel.setVisible(true);
        statusLabel.setManaged(true);
    }

    private void hideStatus() {
        statusLabel.setVisible(false);
        statusLabel.setManaged(false);
    }

    private void requireInjectedFields() {
        Objects.requireNonNull(builderTitleLabel, "builderTitleLabel was not injected");
        Objects.requireNonNull(lifecycleValueLabel, "lifecycleValueLabel was not injected");
        Objects.requireNonNull(versionValueLabel, "versionValueLabel was not injected");
        Objects.requireNonNull(statusLabel, "statusLabel was not injected");
        Objects.requireNonNull(previewLabel, "previewLabel was not injected");
        Objects.requireNonNull(geographicScopeComboBox, "geographicScopeComboBox was not injected");
        Objects.requireNonNull(geographicCompatibilityLabel, "geographicCompatibilityLabel was not injected");
        Objects.requireNonNull(titleField, "titleField was not injected");
        Objects.requireNonNull(descriptionField, "descriptionField was not injected");
        Objects.requireNonNull(orderingPolicyComboBox,
                "orderingPolicyComboBox was not injected");
        Objects.requireNonNull(randomizeOptionsCheckBox,
                "randomizeOptionsCheckBox was not injected");
        Objects.requireNonNull(durationField, "durationField was not injected");
        Objects.requireNonNull(passThresholdField, "passThresholdField was not injected");
        Objects.requireNonNull(hybridCheckBox, "hybridCheckBox was not injected");
        Objects.requireNonNull(generatedCountField, "generatedCountField was not injected");
        Objects.requireNonNull(availableQuestionsList,
                "availableQuestionsList was not injected");
        Objects.requireNonNull(selectedQuestionsList,
                "selectedQuestionsList was not injected");
        Objects.requireNonNull(saveButton, "saveButton was not injected");
        Objects.requireNonNull(addQuestionButton, "addQuestionButton was not injected");
        Objects.requireNonNull(removeQuestionButton, "removeQuestionButton was not injected");
        Objects.requireNonNull(moveUpButton, "moveUpButton was not injected");
        Objects.requireNonNull(moveDownButton, "moveDownButton was not injected");
        Objects.requireNonNull(publishButton, "publishButton was not injected");
        Objects.requireNonNull(newDraftButton, "newDraftButton was not injected");
    }

    private static String requireText(String value, String name) {
        Objects.requireNonNull(value, name);
        if (value.isBlank()) {
            throw new IllegalArgumentException(name + " must not be blank");
        }
        return value;
    }
}
