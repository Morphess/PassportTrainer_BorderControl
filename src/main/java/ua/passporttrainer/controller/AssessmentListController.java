package ua.passporttrainer.controller;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.ResourceBundle;

import javafx.beans.property.ReadOnlyStringWrapper;
import javafx.collections.FXCollections;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.input.MouseButton;
import ua.passporttrainer.model.AssessmentDefinition;
import ua.passporttrainer.model.AssessmentDraftDefinition;
import ua.passporttrainer.model.AssessmentState;
import ua.passporttrainer.model.AssessmentVersion;
import ua.passporttrainer.navigation.NavigationService;
import ua.passporttrainer.navigation.View;
import ua.passporttrainer.presentation.AssessmentListItemPresentation;
import ua.passporttrainer.presentation.AssessmentPresentationMapper;
import ua.passporttrainer.service.AdminAssessmentService;
import ua.passporttrainer.service.AuthorizationException;

/** ADMIN-only assessment list, lifecycle filters, and archive/new-version actions. */
public final class AssessmentListController {

    private final NavigationService navigationService;
    private final AdminAssessmentService assessmentService;
    private final AssessmentActionConfirmation actionConfirmation;
    private final AssessmentPresentationMapper presentationMapper;
    private final ResourceBundle resources;
    private final List<AssessmentListItemPresentation> loadedRows = new ArrayList<>();

    @FXML
    private ComboBox<LifecycleFilter> lifecycleFilter;
    @FXML
    private Label statusLabel;
    @FXML
    private TableView<AssessmentListItemPresentation> assessmentsTable;
    @FXML
    private TableColumn<AssessmentListItemPresentation, String> lifecycleColumn;
    @FXML
    private TableColumn<AssessmentListItemPresentation, String> titleColumn;
    @FXML
    private TableColumn<AssessmentListItemPresentation, String> versionColumn;
    @FXML
    private TableColumn<AssessmentListItemPresentation, String> updatedColumn;
    @FXML
    private Button openButton;
    @FXML
    private Button newDraftButton;
    @FXML
    private Button archiveButton;

    public AssessmentListController(
            NavigationService navigationService,
            AdminAssessmentService assessmentService,
            AssessmentActionConfirmation actionConfirmation,
            AssessmentPresentationMapper presentationMapper,
            ResourceBundle resources
    ) {
        this.navigationService = Objects.requireNonNull(navigationService, "navigationService");
        this.assessmentService = Objects.requireNonNull(
                assessmentService, "assessmentService"
        );
        this.actionConfirmation = Objects.requireNonNull(
                actionConfirmation, "actionConfirmation"
        );
        this.presentationMapper = Objects.requireNonNull(
                presentationMapper, "presentationMapper"
        );
        this.resources = Objects.requireNonNull(resources, "resources");
        assessmentService.requireAdminAccess();
    }

    @FXML
    private void initialize() {
        requireInjectedFields();
        configureColumns();
        lifecycleFilter.setItems(FXCollections.observableArrayList(
                new LifecycleFilter(
                        Optional.empty(), resources.getString("assessmentBuilder.filter.all")
                ),
                lifecycleFilter(AssessmentState.DRAFT),
                lifecycleFilter(AssessmentState.PUBLISHED),
                lifecycleFilter(AssessmentState.ARCHIVED)
        ));
        lifecycleFilter.getSelectionModel().selectFirst();
        lifecycleFilter.valueProperty().addListener(
                (observable, previous, current) -> applyFilter()
        );
        assessmentsTable.getSelectionModel().selectedItemProperty().addListener(
                (observable, previous, current) -> updateActionState()
        );
        assessmentsTable.setOnMouseClicked(event -> {
            if (event.getButton() == MouseButton.PRIMARY && event.getClickCount() == 2) {
                openSelected();
            }
        });
        loadAssessments(null);
    }

    private LifecycleFilter lifecycleFilter(AssessmentState state) {
        return new LifecycleFilter(
                Optional.of(state),
                resources.getString("assessmentBuilder.lifecycle." + state.name())
        );
    }

    private void configureColumns() {
        assessmentsTable.setColumnResizePolicy(
                TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN
        );
        lifecycleColumn.setCellValueFactory(cell ->
                new ReadOnlyStringWrapper(cell.getValue().lifecycle()));
        titleColumn.setCellValueFactory(cell ->
                new ReadOnlyStringWrapper(cell.getValue().title()));
        versionColumn.setCellValueFactory(cell ->
                new ReadOnlyStringWrapper(cell.getValue().version()));
        updatedColumn.setCellValueFactory(cell ->
                new ReadOnlyStringWrapper(cell.getValue().updatedAt()));
    }

    private void loadAssessments(String successKey) {
        loadedRows.clear();
        assessmentsTable.getItems().clear();
        try {
            for (AssessmentDefinition assessment : assessmentService.listAssessments()) {
                List<AssessmentVersion> versions = assessmentService.listVersions(
                        assessment.assessmentId()
                );
                Optional<AssessmentDraftDefinition> draft =
                        assessment.state() == AssessmentState.PUBLISHED
                                ? Optional.empty()
                                : assessmentService.findRetainedDraft(
                                        assessment.assessmentId()
                                );
                if (assessment.state() == AssessmentState.DRAFT && draft.isEmpty()) {
                    throw new IllegalStateException(
                            "Draft assessment has no retained definition"
                    );
                }
                loadedRows.add(presentationMapper.map(assessment, versions, draft));
            }
            applyFilter();
            if (successKey != null) {
                showStatus(successKey, false);
            }
        } catch (AuthorizationException exception) {
            loadedRows.clear();
            assessmentsTable.getItems().clear();
            showStatus("assessmentBuilder.error.accessDenied", true);
            setActionsDisabled(true);
        } catch (RuntimeException exception) {
            loadedRows.clear();
            assessmentsTable.getItems().clear();
            showStatus("assessmentBuilder.error.load", true);
            setActionsDisabled(true);
        }
    }

    private void applyFilter() {
        LifecycleFilter selected = lifecycleFilter.getValue();
        Optional<AssessmentState> state = selected == null
                ? Optional.empty()
                : selected.state();
        List<AssessmentListItemPresentation> filtered = loadedRows.stream()
                .filter(item -> state.isEmpty() || item.state() == state.orElseThrow())
                .toList();
        assessmentsTable.getItems().setAll(filtered);
        assessmentsTable.getSelectionModel().clearSelection();
        if (filtered.isEmpty()) {
            showStatus(
                    loadedRows.isEmpty()
                            ? "assessmentBuilder.empty"
                            : "assessmentBuilder.filter.empty",
                    false
            );
        } else {
            hideStatus();
        }
        updateActionState();
    }

    @FXML
    private void createAssessment() {
        navigationService.show(
                View.ASSESSMENT_BUILDER,
                AssessmentBuilderController.class,
                controller -> controller.createNew(this::assessmentChanged)
        );
    }

    @FXML
    private void openSelected() {
        AssessmentListItemPresentation selected = assessmentsTable.getSelectionModel()
                .getSelectedItem();
        if (selected == null) {
            return;
        }
        if (selected.state() == AssessmentState.DRAFT) {
            showDraft(selected.assessmentId());
            return;
        }
        if (selected.state() == AssessmentState.ARCHIVED && selected.retainedDraft()) {
            navigationService.show(
                    View.ASSESSMENT_BUILDER,
                    AssessmentBuilderController.class,
                    controller -> controller.viewArchivedDraft(
                            selected.assessmentId(), this::assessmentChanged
                    )
            );
            return;
        }
        List<AssessmentVersion> versions = assessmentService.listVersions(
                selected.assessmentId()
        );
        if (versions.isEmpty()) {
            showStatus("assessmentBuilder.error.noPublishedVersion", true);
            return;
        }
        navigationService.show(
                View.ASSESSMENT_BUILDER,
                AssessmentBuilderController.class,
                controller -> controller.viewPublished(
                        selected.assessmentId(), versions.getLast().versionId(),
                        this::assessmentChanged
                )
        );
    }

    @FXML
    private void createNextDraft() {
        AssessmentListItemPresentation selected = assessmentsTable.getSelectionModel()
                .getSelectedItem();
        if (selected == null || selected.state() != AssessmentState.PUBLISHED) {
            return;
        }
        try {
            assessmentService.createNextDraft(selected.assessmentId());
            showDraft(selected.assessmentId());
        } catch (AuthorizationException exception) {
            showStatus("assessmentBuilder.error.accessDenied", true);
            setActionsDisabled(true);
        } catch (RuntimeException exception) {
            showStatus("assessmentBuilder.error.action", true);
        }
    }

    private void showDraft(String assessmentId) {
        navigationService.show(
                View.ASSESSMENT_BUILDER,
                AssessmentBuilderController.class,
                controller -> controller.editDraft(assessmentId, this::assessmentChanged)
        );
    }

    @FXML
    private void archiveSelected() {
        AssessmentListItemPresentation selected = assessmentsTable.getSelectionModel()
                .getSelectedItem();
        if (selected == null || selected.state() == AssessmentState.ARCHIVED
                || !actionConfirmation.confirmArchive(selected.title())) {
            return;
        }
        try {
            assessmentService.archiveAssessment(selected.assessmentId());
            loadAssessments("assessmentBuilder.archive.success");
        } catch (AuthorizationException exception) {
            showStatus("assessmentBuilder.error.accessDenied", true);
            setActionsDisabled(true);
        } catch (RuntimeException exception) {
            showStatus("assessmentBuilder.error.action", true);
        }
    }

    private void assessmentChanged() {
        loadAssessments("assessmentBuilder.save.success");
    }

    @FXML
    private void goBack() {
        navigationService.goBack();
    }

    private void updateActionState() {
        AssessmentListItemPresentation selected = assessmentsTable.getSelectionModel()
                .getSelectedItem();
        openButton.setDisable(selected == null);
        newDraftButton.setDisable(
                selected == null || selected.state() != AssessmentState.PUBLISHED
        );
        archiveButton.setDisable(
                selected == null || selected.state() == AssessmentState.ARCHIVED
        );
    }

    private void setActionsDisabled(boolean disabled) {
        openButton.setDisable(disabled);
        newDraftButton.setDisable(disabled);
        archiveButton.setDisable(disabled);
    }

    private void showStatus(String resourceKey, boolean error) {
        statusLabel.setText(resources.getString(resourceKey));
        statusLabel.getStyleClass().removeAll("support-label", "error-label", "success-label");
        statusLabel.getStyleClass().add(error ? "error-label" : "support-label");
        if (!error && resourceKey.endsWith("success")) {
            statusLabel.getStyleClass().setAll("success-label");
        }
        statusLabel.setVisible(true);
        statusLabel.setManaged(true);
    }

    private void hideStatus() {
        statusLabel.setVisible(false);
        statusLabel.setManaged(false);
    }

    private void requireInjectedFields() {
        Objects.requireNonNull(lifecycleFilter, "lifecycleFilter was not injected");
        Objects.requireNonNull(statusLabel, "statusLabel was not injected");
        Objects.requireNonNull(assessmentsTable, "assessmentsTable was not injected");
        Objects.requireNonNull(lifecycleColumn, "lifecycleColumn was not injected");
        Objects.requireNonNull(titleColumn, "titleColumn was not injected");
        Objects.requireNonNull(versionColumn, "versionColumn was not injected");
        Objects.requireNonNull(updatedColumn, "updatedColumn was not injected");
        Objects.requireNonNull(openButton, "openButton was not injected");
        Objects.requireNonNull(newDraftButton, "newDraftButton was not injected");
        Objects.requireNonNull(archiveButton, "archiveButton was not injected");
    }

    private record LifecycleFilter(Optional<AssessmentState> state, String label) {
        private LifecycleFilter {
            state = Objects.requireNonNull(state, "state");
            label = Objects.requireNonNull(label, "label");
        }

        @Override
        public String toString() {
            return label;
        }
    }
}
