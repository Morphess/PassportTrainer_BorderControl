package ua.passporttrainer.controller;

import java.net.URI;
import java.text.MessageFormat;
import java.util.List;
import java.util.Objects;
import java.util.ResourceBundle;

import javafx.beans.binding.Bindings;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ProgressIndicator;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.Tooltip;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.VBox;
import ua.passporttrainer.image.PassportImageLocator;
import ua.passporttrainer.navigation.NavigationService;
import ua.passporttrainer.navigation.View;
import ua.passporttrainer.presentation.LearningDocumentPresentation;
import ua.passporttrainer.presentation.DocumentTerminologyPresentation;
import ua.passporttrainer.model.GeographicScope;
import ua.passporttrainer.presentation.ScopePresentation;
import ua.passporttrainer.presentation.ResponsivePresentation;
import ua.passporttrainer.presentation.ImageInspection;
import ua.passporttrainer.service.LearningService;

/** Presents reviewed Learning documents as passive, non-scored study material. */
public final class LearningBrowserController {

    private final NavigationService navigationService;
    private final LearningService learningService;
    private final PassportImageLocator imageLocator;
    private final ResourceBundle resources;
    private final ScopePresentation scopePresentation;
    private final DocumentTerminologyPresentation terminology;
    private GeographicScope scope = GeographicScope.world();
    @FXML private Label scopeContextLabel;

    private List<LearningDocumentPresentation> documents = List.of();
    private int documentIndex = -1;

    @FXML private BorderPane learningRoot;
    @FXML private Button inspectImageButton;
    @FXML private ScrollPane learningHeaderScroll;
    @FXML private VBox learningHeading;
    @FXML
    private Label headingLabel;
    @FXML
    private Label documentTypeLabel;
    @FXML
    private Label documentTitleLabel;
    @FXML
    private Label variantLabel;
    @FXML
    private Label errorLabel;
    @FXML
    private Label documentCounterLabel;
    @FXML
    private StackPane imagePane;
    @FXML
    private ImageView passportImageView;
    @FXML
    private ProgressIndicator loadingIndicator;
    @FXML
    private Button previousButton;
    @FXML
    private Button nextButton;
    @FXML
    private Button practiceButton;

    public LearningBrowserController(
            NavigationService navigationService,
            LearningService learningService,
            PassportImageLocator imageLocator,
            DocumentTerminologyPresentation terminology,
            ResourceBundle resources
    ) {
        this.navigationService = Objects.requireNonNull(navigationService, "navigationService");
        this.learningService = Objects.requireNonNull(learningService, "learningService");
        this.imageLocator = Objects.requireNonNull(imageLocator, "imageLocator");
        this.resources = Objects.requireNonNull(resources, "resources");
        this.terminology = Objects.requireNonNull(terminology, "terminology");
        this.scopePresentation = new ScopePresentation(resources);
    }

    @FXML
    private void initialize() {
        Objects.requireNonNull(headingLabel, "headingLabel was not injected");
        Objects.requireNonNull(documentTypeLabel, "documentTypeLabel was not injected");
        Objects.requireNonNull(documentTitleLabel, "documentTitleLabel was not injected");
        Objects.requireNonNull(variantLabel, "variantLabel was not injected");
        Objects.requireNonNull(errorLabel, "errorLabel was not injected");
        Objects.requireNonNull(documentCounterLabel, "documentCounterLabel was not injected");
        Objects.requireNonNull(imagePane, "imagePane was not injected");
        Objects.requireNonNull(passportImageView, "passportImageView was not injected");
        Objects.requireNonNull(loadingIndicator, "loadingIndicator was not injected");
        Objects.requireNonNull(previousButton, "previousButton was not injected");
        Objects.requireNonNull(nextButton, "nextButton was not injected");
        Objects.requireNonNull(practiceButton, "practiceButton was not injected");

        ResponsivePresentation.attach(learningRoot);
        ResponsivePresentation.bindHeader(learningHeaderScroll, learningHeading, learningRoot);
        ResponsivePresentation.bindDocument(passportImageView, imagePane);
        inspectImageButton.disableProperty().bind(loadingIndicator.visibleProperty()
                .or(Bindings.isNull(passportImageView.imageProperty())));
        setError(null);
        updateNavigationControls();
    }

    public void showEntity(String entityId) {
        showEntity(entityId, GeographicScope.world());
    }

    public void showEntity(String entityId, GeographicScope scope) {
        this.scope = Objects.requireNonNull(scope, "scope");
        scopeContextLabel.setText(scopePresentation.label(scope));
        try {
            documents = learningService.findEligibleDocuments(entityId, scope);
            if (documents.isEmpty()) {
                showUnavailable("learning.entityUnavailable");
                return;
            }
            documentIndex = 0;
            showCurrentDocument();
        } catch (RuntimeException exception) {
            showUnavailable("error.learningLoad");
        }
    }

    @FXML
    private void showPreviousDocument() {
        if (documentIndex > 0) {
            documentIndex--;
            showCurrentDocument();
        }
    }

    @FXML
    private void showNextDocument() {
        if (documentIndex >= 0 && documentIndex + 1 < documents.size()) {
            documentIndex++;
            showCurrentDocument();
        }
    }

    @FXML
    private void practiceCurrentEntity() {
        if (documentIndex < 0 || documentIndex >= documents.size()) {
            return;
        }
        String entityId = documents.get(documentIndex).entityId();
        navigationService.show(
                View.TRAINING_CONFIGURATION,
                TrainingConfigurationController.class,
                controller -> controller.showForEntity(entityId, scope)
        );
    }

    @FXML
    private void goBack() {
        navigationService.goBack();
    }

    @FXML
    private void inspectImage() {
        ImageInspection.show(passportImageView, resources);
    }

    private void showCurrentDocument() {
        LearningDocumentPresentation document = documents.get(documentIndex);
        var label = terminology.document(document.documentId());
        headingLabel.setText(document.entityDisplayName());
        documentTypeLabel.setText(label.name());
        documentTypeLabel.setTooltip(label.sourceReference().isEmpty() ? null : new Tooltip(label.sourceReference()));
        setOptionalText(documentTitleLabel, label.detail());
        setOptionalText(variantLabel, document.hasMeaningfulVariant()
                ? MessageFormat.format(resources.getString("learning.variant"), document.variant())
                : "");
        documentCounterLabel.setText(MessageFormat.format(
                resources.getString("learning.documentCounter"), documentIndex + 1, documents.size()
        ));
        passportImageView.setAccessibleText(MessageFormat.format(
                resources.getString("learning.imageAccessible"),
                document.entityDisplayName(),
                label.name(),
                label.detail()
        ));
        setError(null);
        updateNavigationControls();
        loadImage(document);
    }

    private void loadImage(LearningDocumentPresentation document) {
        loadingIndicator.progressProperty().unbind();
        loadingIndicator.setProgress(ProgressIndicator.INDETERMINATE_PROGRESS);
        loadingIndicator.setVisible(true);
        passportImageView.setImage(null);

        URI location;
        try {
            location = imageLocator.locate(document.imageRelativePath());
        } catch (RuntimeException exception) {
            loadingIndicator.setVisible(false);
            setError(resources.getString("error.imageMissing"));
            return;
        }

        Image image = new Image(location.toString(), true);
        passportImageView.setImage(image);
        loadingIndicator.progressProperty().bind(image.progressProperty());
        image.progressProperty().addListener((observable, previous, current) -> {
            if (passportImageView.getImage() == image && current.doubleValue() >= 1.0) {
                loadingIndicator.progressProperty().unbind();
                loadingIndicator.setVisible(false);
            }
        });
        image.errorProperty().addListener((observable, previous, failed) -> {
            if (failed) {
                showImageFailure(image);
            }
        });
        if (image.isError()) {
            showImageFailure(image);
        } else if (!image.isBackgroundLoading() || image.getProgress() >= 1.0) {
            loadingIndicator.progressProperty().unbind();
            loadingIndicator.setVisible(false);
        }
    }

    private void showImageFailure(Image image) {
        if (passportImageView.getImage() != image) {
            return;
        }
        loadingIndicator.progressProperty().unbind();
        loadingIndicator.setVisible(false);
        passportImageView.setImage(null);
        setError(resources.getString("error.imageUnreadable"));
    }

    private void showUnavailable(String errorKey) {
        documents = List.of();
        documentIndex = -1;
        passportImageView.setImage(null);
        passportImageView.setAccessibleText(resources.getString("learning.imageUnavailableAccessible"));
        loadingIndicator.progressProperty().unbind();
        loadingIndicator.setVisible(false);
        headingLabel.setText(resources.getString("learning.unavailableHeading"));
        documentTypeLabel.setText("");
        setOptionalText(documentTitleLabel, "");
        setOptionalText(variantLabel, "");
        documentCounterLabel.setText("");
        setError(resources.getString(errorKey));
        updateNavigationControls();
    }

    private void updateNavigationControls() {
        previousButton.setDisable(documentIndex <= 0);
        nextButton.setDisable(documentIndex < 0 || documentIndex + 1 >= documents.size());
        practiceButton.setDisable(documentIndex < 0 || documentIndex >= documents.size());
    }

    private static void setOptionalText(Label label, String text) {
        boolean visible = text != null && !text.isBlank();
        label.setText(visible ? text : "");
        label.setVisible(visible);
        label.setManaged(visible);
    }

    private void setError(String message) {
        boolean visible = message != null && !message.isBlank();
        errorLabel.setText(visible ? message : "");
        errorLabel.setVisible(visible);
        errorLabel.setManaged(visible);
    }
}
