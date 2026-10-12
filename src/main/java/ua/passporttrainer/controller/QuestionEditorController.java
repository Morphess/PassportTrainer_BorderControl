package ua.passporttrainer.controller;

import java.nio.file.Path;
import java.text.MessageFormat;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;
import java.util.ResourceBundle;
import java.util.UUID;

import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.RadioButton;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;
import javafx.scene.control.ToggleGroup;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.VBox;
import javafx.util.StringConverter;
import ua.passporttrainer.media.InvalidManagedMediaException;
import ua.passporttrainer.media.ManagedMediaResolutionException;
import ua.passporttrainer.model.AuthoredQuestionType;
import ua.passporttrainer.model.ContinentCode;
import ua.passporttrainer.model.QuestionApplicability;
import ua.passporttrainer.model.MediaMetadata;
import ua.passporttrainer.model.Question;
import ua.passporttrainer.model.QuestionLifecycleState;
import ua.passporttrainer.model.QuestionOption;
import ua.passporttrainer.model.QuestionVersion;
import ua.passporttrainer.navigation.NavigationService;
import ua.passporttrainer.navigation.View;
import ua.passporttrainer.service.AdminMediaService;
import ua.passporttrainer.service.AdminQuestionService;
import ua.passporttrainer.service.AuthorizationException;
import ua.passporttrainer.service.QuestionVersionInput;

/** ADMIN-only editor that creates immutable authored-question versions through Admin services. */
public final class QuestionEditorController {

    private final NavigationService navigationService;
    private final AdminQuestionService questionService;
    private final AdminMediaService mediaService;
    private final MediaSourceChooser mediaSourceChooser;
    private final ResourceBundle resources;
    private final Locale locale;
    private final ToggleGroup correctOptionGroup = new ToggleGroup();
    private final List<OptionRow> optionRows = new ArrayList<>();

    private String questionId;
    private Optional<String> questionMediaId = Optional.empty();
    private Runnable savedCallback = () -> {
    };
    private boolean readOnly;

    @FXML
    private BorderPane editorRoot;
    @FXML
    private Label editorTitleLabel;
    @FXML
    private Label lifecycleLabel;
    @FXML
    private Label versionLabel;
    @FXML
    private Label statusLabel;
    @FXML
    private ComboBox<AuthoredQuestionType> questionTypeComboBox;
    @FXML
    private ComboBox<QuestionApplicability> applicabilityComboBox;
    @FXML
    private TextArea promptField;
    @FXML
    private TextArea instructionsField;
    @FXML
    private TextArea explanationField;
    @FXML
    private TextField difficultyField;
    @FXML
    private ImageView questionMediaPreview;
    @FXML
    private Label questionMediaStatusLabel;
    @FXML
    private Button questionMediaImportButton;
    @FXML
    private Button questionMediaCatalogueButton;
    @FXML
    private Button questionMediaRemoveButton;
    @FXML
    private VBox optionsBox;
    @FXML
    private Button addOptionButton;
    @FXML
    private Button saveButton;

    public QuestionEditorController(
            NavigationService navigationService,
            AdminQuestionService questionService,
            AdminMediaService mediaService,
            MediaSourceChooser mediaSourceChooser,
            ResourceBundle resources
    ) {
        this.navigationService = Objects.requireNonNull(navigationService, "navigationService");
        this.questionService = Objects.requireNonNull(questionService, "questionService");
        this.mediaService = Objects.requireNonNull(mediaService, "mediaService");
        this.mediaSourceChooser = Objects.requireNonNull(
                mediaSourceChooser, "mediaSourceChooser"
        );
        this.resources = Objects.requireNonNull(resources, "resources");
        Locale bundleLocale = resources.getLocale();
        locale = bundleLocale == null || bundleLocale.equals(Locale.ROOT)
                ? Locale.forLanguageTag("uk")
                : bundleLocale;
        questionService.requireAdminAccess();
    }

    @FXML
    private void initialize() {
        requireInjectedFields();
        configureQuestionTypes();
        configureApplicability();
        configureImageView(questionMediaPreview);
        editorTitleLabel.setText(resources.getString("questionBank.editor.createTitle"));
        lifecycleLabel.setText(resources.getString("questionBank.lifecycle.DRAFT"));
        versionLabel.setText(resources.getString("questionBank.editor.newVersion"));
        hideStatus();
        clearQuestionMedia();
        addOptionRow(newOptionId(), "", false, Optional.empty());
        addOptionRow(newOptionId(), "", false, Optional.empty());
        updateReadOnlyState(false);
    }

    public void createNew(Runnable savedCallback) {
        this.savedCallback = Objects.requireNonNull(savedCallback, "savedCallback");
    }

    public void edit(String questionId, Runnable savedCallback) {
        this.savedCallback = Objects.requireNonNull(savedCallback, "savedCallback");
        String selectedQuestionId = requireText(questionId, "questionId");
        try {
            Question question = questionService.findQuestion(selectedQuestionId).orElseThrow(() ->
                    new IllegalArgumentException("Unknown authored question ID: " + selectedQuestionId)
            );
            List<QuestionVersion> versions = questionService.listQuestionVersions(selectedQuestionId);
            if (versions.isEmpty()) {
                throw new IllegalStateException("Authored question has no initial version");
            }
            this.questionId = selectedQuestionId;
            showVersion(question, versions.getLast());
        } catch (AuthorizationException exception) {
            updateReadOnlyState(true);
            showStatus("questionBank.error.accessDenied", true);
        } catch (RuntimeException exception) {
            updateReadOnlyState(true);
            showStatus("questionBank.editor.loadFailure", true);
        }
    }

    private void configureQuestionTypes() {
        questionTypeComboBox.getItems().setAll(AuthoredQuestionType.values());
        questionTypeComboBox.setConverter(new StringConverter<>() {
            @Override
            public String toString(AuthoredQuestionType value) {
                return value == null
                        ? ""
                        : resources.getString("questionBank.type." + value.name());
            }

            @Override
            public AuthoredQuestionType fromString(String value) {
                throw new UnsupportedOperationException("Question type selection is not editable");
            }
        });
        questionTypeComboBox.getSelectionModel().select(AuthoredQuestionType.THEORETICAL);
    }

    private void configureApplicability() {
        applicabilityComboBox.getItems().addAll(
                QuestionApplicability.unclassified(),
                QuestionApplicability.globalNeutral(),
                QuestionApplicability.worldOnly()
        );
        for (ContinentCode code : ContinentCode.values()) {
            applicabilityComboBox.getItems().add(QuestionApplicability.continent(code));
        }
        applicabilityComboBox.setConverter(new StringConverter<>() {
            @Override
            public String toString(QuestionApplicability value) {
                if (value == null) {
                    return "";
                }
                return resources.getString(value.continentCode()
                        .map(code -> "geography.continent." + code.name())
                        .orElse("geography.applicability." + value.kind().name()));
            }

            @Override
            public QuestionApplicability fromString(String value) {
                throw new UnsupportedOperationException("Applicability is not editable text");
            }
        });
        applicabilityComboBox.getSelectionModel().clearSelection();
    }

    private void showVersion(Question question, QuestionVersion version) {
        boolean archived = question.lifecycleState() == QuestionLifecycleState.ARCHIVED;
        editorTitleLabel.setText(resources.getString(
                archived
                        ? "questionBank.editor.viewTitle"
                        : "questionBank.editor.editTitle"
        ));
        lifecycleLabel.setText(resources.getString(
                "questionBank.lifecycle." + question.lifecycleState().name()
        ));
        versionLabel.setText(format(
                "questionBank.editor.currentVersion", version.versionNumber()
        ));
        questionTypeComboBox.getSelectionModel().select(version.questionType());
        applicabilityComboBox.getSelectionModel().select(version.applicability());
        promptField.setText(version.prompt());
        instructionsField.setText(version.instructions().orElse(""));
        explanationField.setText(version.explanation().orElse(""));
        difficultyField.setText(version.difficulty().orElse(""));
        questionMediaId = version.mediaId();
        showMedia(questionMediaId, questionMediaPreview, questionMediaStatusLabel);

        optionRows.clear();
        optionsBox.getChildren().clear();
        correctOptionGroup.getToggles().clear();
        for (QuestionOption option : version.options()) {
            addOptionRow(
                    option.optionId(), option.text(), option.correct(), option.mediaId()
            );
        }
        updateReadOnlyState(question.lifecycleState() == QuestionLifecycleState.ARCHIVED);
        if (readOnly) {
            showStatus("questionBank.editor.archivedReadOnly", false);
        } else {
            hideStatus();
        }
    }

    @FXML
    private void addOption() {
        if (!readOnly) {
            addOptionRow(newOptionId(), "", false, Optional.empty());
        }
    }

    private void addOptionRow(
            String optionId,
            String text,
            boolean correct,
            Optional<String> mediaId
    ) {
        OptionRow row = new OptionRow(optionId, text, correct, mediaId);
        optionRows.add(row);
        optionsBox.getChildren().add(row.container);
        reindexOptionRows();
    }

    private void removeOption(OptionRow row) {
        if (readOnly || optionRows.size() <= 2) {
            return;
        }
        optionRows.remove(row);
        optionsBox.getChildren().remove(row.container);
        reindexOptionRows();
    }

    private void reindexOptionRows() {
        for (int index = 0; index < optionRows.size(); index++) {
            OptionRow row = optionRows.get(index);
            row.setDisplayIndex(index);
            row.setReadOnly(readOnly);
        }
    }

    @FXML
    private void importQuestionMedia() {
        if (!readOnly) {
            chooseAndImportMedia(imported -> {
                questionMediaId = Optional.of(imported.mediaId());
                showMedia(questionMediaId, questionMediaPreview, questionMediaStatusLabel);
            });
        }
    }

    @FXML
    private void selectQuestionCatalogueMedia() {
        if (!readOnly) {
            selectCatalogueMedia(imported -> {
                questionMediaId = Optional.of(imported.mediaId());
                showMedia(questionMediaId, questionMediaPreview, questionMediaStatusLabel);
            });
        }
    }

    private void selectOptionCatalogueMedia(OptionRow row) {
        if (!readOnly) {
            selectCatalogueMedia(imported -> {
                row.mediaId = Optional.of(imported.mediaId());
                showMedia(row.mediaId, row.imageView, row.mediaStatusLabel);
                row.updateMediaActions();
            });
        }
    }

    private void selectCatalogueMedia(java.util.function.Consumer<MediaMetadata> onImported) {
        try {
            mediaService.requireAdminAccess();
            navigationService.show(View.CATALOGUE_MEDIA_PICKER, CatalogueMediaPickerController.class,
                    controller -> controller.selectFor(imported -> {
                        onImported.accept(imported);
                        showStatus("questionBank.media.importSuccess", false);
                    }));
        } catch (AuthorizationException exception) {
            updateReadOnlyState(true);
            showStatus("questionBank.error.accessDenied", true);
        } catch (RuntimeException exception) {
            showStatus("catalogueMedia.queryFailure", true);
        }
    }

    private void importOptionMedia(OptionRow row) {
        if (!readOnly) {
            chooseAndImportMedia(imported -> {
                row.mediaId = Optional.of(imported.mediaId());
                showMedia(row.mediaId, row.imageView, row.mediaStatusLabel);
                row.updateMediaActions();
            });
        }
    }

    private void chooseAndImportMedia(java.util.function.Consumer<MediaMetadata> onImported) {
        Optional<Path> source = mediaSourceChooser.chooseImage(
                editorRoot.getScene() == null ? null : editorRoot.getScene().getWindow()
        );
        if (source.isEmpty()) {
            return;
        }
        try {
            onImported.accept(mediaService.importImage(source.orElseThrow()));
            showStatus("questionBank.media.importSuccess", false);
        } catch (AuthorizationException exception) {
            updateReadOnlyState(true);
            showStatus("questionBank.error.accessDenied", true);
        } catch (InvalidManagedMediaException exception) {
            showStatus("questionBank.media.invalid", true);
        } catch (RuntimeException exception) {
            showStatus("questionBank.media.importFailure", true);
        }
    }

    @FXML
    private void removeQuestionMedia() {
        if (!readOnly) {
            clearQuestionMedia();
        }
    }

    private void clearQuestionMedia() {
        questionMediaId = Optional.empty();
        questionMediaPreview.setImage(null);
        setMediaStatus(questionMediaStatusLabel, "questionBank.media.none", false);
        questionMediaRemoveButton.setDisable(true);
    }

    private void showMedia(
            Optional<String> mediaId,
            ImageView imageView,
            Label mediaStatusLabel
    ) {
        imageView.setImage(null);
        if (mediaId.isEmpty()) {
            setMediaStatus(mediaStatusLabel, "questionBank.media.none", false);
            if (imageView == questionMediaPreview) {
                questionMediaRemoveButton.setDisable(true);
            }
            return;
        }
        try {
            Path resolved = mediaService.resolveImage(mediaId.orElseThrow());
            Image image = new Image(resolved.toUri().toString(), false);
            if (image.isError() || image.getWidth() <= 0 || image.getHeight() <= 0) {
                throw new IllegalStateException("Managed image cannot be rendered");
            }
            imageView.setImage(image);
            setMediaStatus(mediaStatusLabel, "questionBank.media.linked", false);
        } catch (AuthorizationException exception) {
            updateReadOnlyState(true);
            setMediaStatus(mediaStatusLabel, "questionBank.error.accessDenied", true);
        } catch (ManagedMediaResolutionException | IllegalArgumentException exception) {
            setMediaStatus(mediaStatusLabel, "questionBank.media.previewMissing", true);
        } catch (RuntimeException exception) {
            setMediaStatus(mediaStatusLabel, "questionBank.media.previewFailure", true);
        }
        if (imageView == questionMediaPreview) {
            questionMediaRemoveButton.setDisable(readOnly);
        }
    }

    @FXML
    private void saveQuestion() {
        if (readOnly) {
            return;
        }
        if (applicabilityComboBox.getValue() == null) {
            showStatus("geography.applicability.required", true);
            return;
        }
        try {
            QuestionVersionInput input = buildInput();
            Question question;
            QuestionVersion savedVersion;
            if (questionId == null) {
                question = questionService.createDraftQuestion(input);
                questionId = question.questionId();
                savedVersion = questionService.listQuestionVersions(questionId).getLast();
            } else {
                savedVersion = questionService.createNextVersion(questionId, input);
                question = questionService.findQuestion(questionId).orElseThrow();
            }
            showVersion(question, savedVersion);
            showStatus("questionBank.saveSuccess", false);
            savedCallback.run();
        } catch (AuthorizationException exception) {
            updateReadOnlyState(true);
            showStatus("questionBank.error.accessDenied", true);
        } catch (IllegalArgumentException | IllegalStateException exception) {
            showStatus("questionBank.validation.invalid", true);
        } catch (RuntimeException exception) {
            showStatus("questionBank.saveFailure", true);
        }
    }

    private QuestionVersionInput buildInput() {
        List<QuestionOption> options = new ArrayList<>();
        for (int index = 0; index < optionRows.size(); index++) {
            OptionRow row = optionRows.get(index);
            options.add(new QuestionOption(
                    row.optionId,
                    index,
                    row.textField.getText().trim(),
                    row.correctButton.isSelected(),
                    row.mediaId
            ));
        }
        return new QuestionVersionInput(
                questionTypeComboBox.getValue(),
                promptField.getText().trim(),
                optionalText(instructionsField.getText()),
                optionalText(explanationField.getText()),
                optionalText(difficultyField.getText()),
                options,
                questionMediaId,
                Objects.requireNonNull(applicabilityComboBox.getValue(), "applicability")
        );
    }

    private static Optional<String> optionalText(String value) {
        String normalized = Objects.requireNonNull(value, "value").trim();
        return normalized.isEmpty() ? Optional.empty() : Optional.of(normalized);
    }

    private void updateReadOnlyState(boolean readOnly) {
        this.readOnly = readOnly;
        questionTypeComboBox.setDisable(readOnly);
        applicabilityComboBox.setDisable(readOnly);
        promptField.setEditable(!readOnly);
        instructionsField.setEditable(!readOnly);
        explanationField.setEditable(!readOnly);
        difficultyField.setEditable(!readOnly);
        questionMediaImportButton.setDisable(readOnly);
        questionMediaCatalogueButton.setDisable(readOnly);
        questionMediaRemoveButton.setDisable(readOnly || questionMediaId.isEmpty());
        addOptionButton.setDisable(readOnly);
        saveButton.setDisable(readOnly);
        optionRows.forEach(row -> row.setReadOnly(readOnly));
    }

    @FXML
    private void goBack() {
        navigationService.goBack();
    }

    private void showStatus(String resourceKey, boolean error) {
        statusLabel.setText(resources.getString(resourceKey));
        statusLabel.getStyleClass().removeAll("support-label", "error-label", "success-label");
        boolean success = resourceKey.endsWith("Success");
        statusLabel.getStyleClass().add(
                error ? "error-label" : success ? "success-label" : "support-label"
        );
        statusLabel.setVisible(true);
        statusLabel.setManaged(true);
    }

    private void hideStatus() {
        statusLabel.setVisible(false);
        statusLabel.setManaged(false);
    }

    private void setMediaStatus(Label label, String resourceKey, boolean error) {
        label.setText(resources.getString(resourceKey));
        label.getStyleClass().removeAll("support-label", "error-label");
        label.getStyleClass().add(error ? "error-label" : "support-label");
    }

    private String format(String key, Object... arguments) {
        return new MessageFormat(resources.getString(key), locale).format(arguments);
    }

    private static void configureImageView(ImageView imageView) {
        imageView.setFitWidth(190.0);
        imageView.setFitHeight(120.0);
        imageView.setPreserveRatio(true);
        imageView.setSmooth(true);
    }

    private static String newOptionId() {
        return "option:" + UUID.randomUUID();
    }

    private static String requireText(String value, String name) {
        Objects.requireNonNull(value, name);
        if (value.isBlank()) {
            throw new IllegalArgumentException(name + " must not be blank");
        }
        return value;
    }

    private void requireInjectedFields() {
        Objects.requireNonNull(editorRoot, "editorRoot was not injected");
        Objects.requireNonNull(editorTitleLabel, "editorTitleLabel was not injected");
        Objects.requireNonNull(lifecycleLabel, "lifecycleLabel was not injected");
        Objects.requireNonNull(versionLabel, "versionLabel was not injected");
        Objects.requireNonNull(statusLabel, "statusLabel was not injected");
        Objects.requireNonNull(questionTypeComboBox, "questionTypeComboBox was not injected");
        Objects.requireNonNull(applicabilityComboBox, "applicabilityComboBox was not injected");
        Objects.requireNonNull(promptField, "promptField was not injected");
        Objects.requireNonNull(instructionsField, "instructionsField was not injected");
        Objects.requireNonNull(explanationField, "explanationField was not injected");
        Objects.requireNonNull(difficultyField, "difficultyField was not injected");
        Objects.requireNonNull(questionMediaPreview, "questionMediaPreview was not injected");
        Objects.requireNonNull(
                questionMediaStatusLabel, "questionMediaStatusLabel was not injected"
        );
        Objects.requireNonNull(
                questionMediaImportButton, "questionMediaImportButton was not injected"
        );
        Objects.requireNonNull(questionMediaCatalogueButton, "questionMediaCatalogueButton was not injected");
        Objects.requireNonNull(
                questionMediaRemoveButton, "questionMediaRemoveButton was not injected"
        );
        Objects.requireNonNull(optionsBox, "optionsBox was not injected");
        Objects.requireNonNull(addOptionButton, "addOptionButton was not injected");
        Objects.requireNonNull(saveButton, "saveButton was not injected");
    }

    private final class OptionRow {

        private final String optionId;
        private final VBox container = new VBox(8.0);
        private final Label headingLabel = new Label();
        private final TextField textField = new TextField();
        private final RadioButton correctButton = new RadioButton();
        private final Button importMediaButton = new Button();
        private final Button catalogueMediaButton = new Button();
        private final Button removeMediaButton = new Button();
        private final Button removeOptionButton = new Button();
        private final ImageView imageView = new ImageView();
        private final Label mediaStatusLabel = new Label();
        private Optional<String> mediaId;

        private OptionRow(
                String optionId,
                String text,
                boolean correct,
                Optional<String> mediaId
        ) {
            this.optionId = requireText(optionId, "optionId");
            this.mediaId = Objects.requireNonNull(mediaId, "mediaId");
            container.getStyleClass().addAll("content-panel", "question-bank-option-row");
            headingLabel.getStyleClass().add("section-title");
            textField.setText(Objects.requireNonNull(text, "text"));
            textField.setPromptText(resources.getString("questionBank.editor.optionTextPrompt"));
            correctButton.setText(resources.getString("questionBank.editor.correctOption"));
            correctButton.setToggleGroup(correctOptionGroup);
            correctButton.setSelected(correct);
            importMediaButton.setText(resources.getString("questionBank.media.pc"));
            importMediaButton.setOnAction(event -> importOptionMedia(this));
            catalogueMediaButton.setText(resources.getString("questionBank.media.catalogue"));
            catalogueMediaButton.setOnAction(event -> selectOptionCatalogueMedia(this));
            removeMediaButton.setText(resources.getString("questionBank.media.removeLink"));
            removeMediaButton.setOnAction(event -> {
                this.mediaId = Optional.empty();
                imageView.setImage(null);
                setMediaStatus(mediaStatusLabel, "questionBank.media.none", false);
                updateMediaActions();
            });
            removeOptionButton.setText(resources.getString("questionBank.editor.removeOption"));
            removeOptionButton.setOnAction(event -> removeOption(this));
            configureImageView(imageView);
            imageView.setAccessibleText(resources.getString("questionBank.media.optionPreview"));
            HBox optionHeader = new HBox(10.0, headingLabel, correctButton, removeOptionButton);
            FlowPane mediaActions = new FlowPane(10.0, 8.0,
                    catalogueMediaButton, importMediaButton, removeMediaButton);
            container.getChildren().addAll(
                    optionHeader, textField, mediaActions, imageView, mediaStatusLabel
            );
            showMedia(this.mediaId, imageView, mediaStatusLabel);
            updateMediaActions();
        }

        private void setDisplayIndex(int index) {
            int number = index + 1;
            headingLabel.setText(format("questionBank.editor.optionNumber", number));
            container.setId("optionRow-" + index);
            textField.setId("optionText-" + index);
            correctButton.setId("optionCorrect-" + index);
            importMediaButton.setId("optionMediaImport-" + index);
            catalogueMediaButton.setId("optionMediaCatalogue-" + index);
            removeMediaButton.setId("optionMediaRemove-" + index);
            imageView.setId("optionMediaPreview-" + index);
            mediaStatusLabel.setId("optionMediaStatus-" + index);
            removeOptionButton.setId("optionRemove-" + index);
        }

        private void setReadOnly(boolean readOnly) {
            textField.setEditable(!readOnly);
            correctButton.setDisable(readOnly);
            importMediaButton.setDisable(readOnly);
            catalogueMediaButton.setDisable(readOnly);
            removeOptionButton.setDisable(readOnly || optionRows.size() <= 2);
            updateMediaActions();
        }

        private void updateMediaActions() {
            removeMediaButton.setDisable(readOnly || mediaId.isEmpty());
        }
    }
}
