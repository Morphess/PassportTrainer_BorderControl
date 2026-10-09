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
import ua.passporttrainer.model.Question;
import ua.passporttrainer.model.QuestionLifecycleState;
import ua.passporttrainer.model.QuestionVersion;
import ua.passporttrainer.navigation.NavigationService;
import ua.passporttrainer.navigation.View;
import ua.passporttrainer.presentation.QuestionBankItemPresentation;
import ua.passporttrainer.presentation.QuestionBankPresentationMapper;
import ua.passporttrainer.service.AdminQuestionService;
import ua.passporttrainer.service.AuthorizationException;

/** ADMIN-only Question Bank list, filtering, and lifecycle actions. */
public final class QuestionBankController {

    private final NavigationService navigationService;
    private final AdminQuestionService questionService;
    private final QuestionArchiveConfirmation archiveConfirmation;
    private final QuestionBankPresentationMapper presentationMapper;
    private final ResourceBundle resources;
    private final List<QuestionBankItemPresentation> loadedRows = new ArrayList<>();

    @FXML
    private ComboBox<LifecycleFilter> lifecycleFilter;
    @FXML
    private Label statusLabel;
    @FXML
    private TableView<QuestionBankItemPresentation> questionsTable;
    @FXML
    private TableColumn<QuestionBankItemPresentation, String> lifecycleColumn;
    @FXML
    private TableColumn<QuestionBankItemPresentation, String> promptColumn;
    @FXML
    private TableColumn<QuestionBankItemPresentation, String> typeColumn;
    @FXML
    private TableColumn<QuestionBankItemPresentation, String> versionColumn;
    @FXML
    private TableColumn<QuestionBankItemPresentation, String> updatedColumn;
    @FXML
    private Button editButton;
    @FXML
    private Button activateButton;
    @FXML
    private Button archiveButton;

    public QuestionBankController(
            NavigationService navigationService,
            AdminQuestionService questionService,
            QuestionArchiveConfirmation archiveConfirmation,
            QuestionBankPresentationMapper presentationMapper,
            ResourceBundle resources
    ) {
        this.navigationService = Objects.requireNonNull(navigationService, "navigationService");
        this.questionService = Objects.requireNonNull(questionService, "questionService");
        this.archiveConfirmation = Objects.requireNonNull(
                archiveConfirmation, "archiveConfirmation"
        );
        this.presentationMapper = Objects.requireNonNull(
                presentationMapper, "presentationMapper"
        );
        this.resources = Objects.requireNonNull(resources, "resources");
        questionService.requireAdminAccess();
    }

    @FXML
    private void initialize() {
        requireInjectedFields();
        configureColumns();
        lifecycleFilter.setItems(FXCollections.observableArrayList(
                new LifecycleFilter(Optional.empty(), resources.getString("questionBank.filter.all")),
                lifecycleFilter(QuestionLifecycleState.DRAFT),
                lifecycleFilter(QuestionLifecycleState.ACTIVE),
                lifecycleFilter(QuestionLifecycleState.ARCHIVED)
        ));
        lifecycleFilter.getSelectionModel().selectFirst();
        lifecycleFilter.valueProperty().addListener((observable, previous, current) -> applyFilter());
        questionsTable.getSelectionModel().selectedItemProperty().addListener(
                (observable, previous, current) -> updateActionState()
        );
        questionsTable.setOnMouseClicked(event -> {
            if (event.getButton() == MouseButton.PRIMARY && event.getClickCount() == 2) {
                editSelected();
            }
        });
        loadQuestions(null);
    }

    private LifecycleFilter lifecycleFilter(QuestionLifecycleState lifecycleState) {
        return new LifecycleFilter(
                Optional.of(lifecycleState),
                resources.getString("questionBank.lifecycle." + lifecycleState.name())
        );
    }

    private void configureColumns() {
        questionsTable.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);
        lifecycleColumn.setCellValueFactory(cell ->
                new ReadOnlyStringWrapper(cell.getValue().lifecycle()));
        promptColumn.setCellValueFactory(cell ->
                new ReadOnlyStringWrapper(cell.getValue().prompt()));
        typeColumn.setCellValueFactory(cell ->
                new ReadOnlyStringWrapper(cell.getValue().questionType()));
        versionColumn.setCellValueFactory(cell ->
                new ReadOnlyStringWrapper(cell.getValue().version()));
        updatedColumn.setCellValueFactory(cell ->
                new ReadOnlyStringWrapper(cell.getValue().updatedAt()));
    }

    private void loadQuestions(String successKey) {
        loadedRows.clear();
        questionsTable.getItems().clear();
        try {
            for (Question question : questionService.listQuestions()) {
                List<QuestionVersion> versions = questionService.listQuestionVersions(
                        question.questionId()
                );
                if (versions.isEmpty()) {
                    throw new IllegalStateException(
                            "Authored question has no persisted version: " + question.questionId()
                    );
                }
                loadedRows.add(presentationMapper.map(
                        question, versions.getLast(), versions.size()
                ));
            }
            applyFilter();
            if (successKey != null) {
                showStatus(successKey, false);
            }
        } catch (AuthorizationException exception) {
            loadedRows.clear();
            questionsTable.getItems().clear();
            showStatus("questionBank.error.accessDenied", true);
            setActionsDisabled(true);
        } catch (RuntimeException exception) {
            loadedRows.clear();
            questionsTable.getItems().clear();
            showStatus("questionBank.error.load", true);
            setActionsDisabled(true);
        }
    }

    private void applyFilter() {
        LifecycleFilter selected = lifecycleFilter.getValue();
        Optional<QuestionLifecycleState> state = selected == null
                ? Optional.empty()
                : selected.state();
        List<QuestionBankItemPresentation> filtered = loadedRows.stream()
                .filter(item -> state.isEmpty() || item.lifecycleState() == state.orElseThrow())
                .toList();
        questionsTable.getItems().setAll(filtered);
        questionsTable.getSelectionModel().clearSelection();
        if (filtered.isEmpty()) {
            showStatus(
                    loadedRows.isEmpty() ? "questionBank.empty" : "questionBank.filter.empty",
                    false
            );
        } else {
            hideStatus();
        }
        updateActionState();
    }

    @FXML
    private void createQuestion() {
        navigationService.show(
                View.QUESTION_EDITOR,
                QuestionEditorController.class,
                controller -> controller.createNew(this::questionSaved)
        );
    }

    @FXML
    private void editSelected() {
        QuestionBankItemPresentation selected = questionsTable.getSelectionModel().getSelectedItem();
        if (selected == null) {
            return;
        }
        navigationService.show(
                View.QUESTION_EDITOR,
                QuestionEditorController.class,
                controller -> controller.edit(selected.questionId(), this::questionSaved)
        );
    }

    private void questionSaved() {
        loadQuestions("questionBank.saveSuccess");
    }

    @FXML
    private void activateSelected() {
        QuestionBankItemPresentation selected = questionsTable.getSelectionModel().getSelectedItem();
        if (selected == null || selected.lifecycleState() != QuestionLifecycleState.DRAFT) {
            return;
        }
        try {
            questionService.activateQuestion(selected.questionId());
            loadQuestions("questionBank.activateSuccess");
        } catch (AuthorizationException exception) {
            showStatus("questionBank.error.accessDenied", true);
            setActionsDisabled(true);
        } catch (RuntimeException exception) {
            showStatus("questionBank.error.action", true);
        }
    }

    @FXML
    private void archiveSelected() {
        QuestionBankItemPresentation selected = questionsTable.getSelectionModel().getSelectedItem();
        if (selected == null || selected.lifecycleState() == QuestionLifecycleState.ARCHIVED
                || !archiveConfirmation.confirmArchive(selected.prompt())) {
            return;
        }
        try {
            questionService.archiveQuestion(selected.questionId());
            loadQuestions("questionBank.archiveSuccess");
        } catch (AuthorizationException exception) {
            showStatus("questionBank.error.accessDenied", true);
            setActionsDisabled(true);
        } catch (RuntimeException exception) {
            showStatus("questionBank.error.action", true);
        }
    }

    @FXML
    private void goBack() {
        navigationService.goBack();
    }

    private void updateActionState() {
        QuestionBankItemPresentation selected = questionsTable.getSelectionModel().getSelectedItem();
        boolean archived = selected != null
                && selected.lifecycleState() == QuestionLifecycleState.ARCHIVED;
        editButton.setText(resources.getString(
                archived ? "questionBank.view" : "questionBank.edit"
        ));
        editButton.setDisable(selected == null);
        activateButton.setDisable(
                selected == null || selected.lifecycleState() != QuestionLifecycleState.DRAFT
        );
        archiveButton.setDisable(selected == null || archived);
    }

    private void setActionsDisabled(boolean disabled) {
        editButton.setDisable(disabled);
        activateButton.setDisable(disabled);
        archiveButton.setDisable(disabled);
    }

    private void showStatus(String resourceKey, boolean error) {
        statusLabel.setText(resources.getString(resourceKey));
        statusLabel.getStyleClass().removeAll("support-label", "error-label", "success-label");
        statusLabel.getStyleClass().add(error ? "error-label" : "support-label");
        if (!error && (resourceKey.endsWith("Success"))) {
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
        Objects.requireNonNull(questionsTable, "questionsTable was not injected");
        Objects.requireNonNull(lifecycleColumn, "lifecycleColumn was not injected");
        Objects.requireNonNull(promptColumn, "promptColumn was not injected");
        Objects.requireNonNull(typeColumn, "typeColumn was not injected");
        Objects.requireNonNull(versionColumn, "versionColumn was not injected");
        Objects.requireNonNull(updatedColumn, "updatedColumn was not injected");
        Objects.requireNonNull(editButton, "editButton was not injected");
        Objects.requireNonNull(activateButton, "activateButton was not injected");
        Objects.requireNonNull(archiveButton, "archiveButton was not injected");
    }

    private record LifecycleFilter(Optional<QuestionLifecycleState> state, String label) {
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
