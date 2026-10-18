package ua.passporttrainer.controller;

import java.text.MessageFormat;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.ResourceBundle;
import java.util.Set;
import java.util.WeakHashMap;

import javafx.application.Platform;
import javafx.beans.binding.Bindings;
import javafx.beans.value.ChangeListener;
import javafx.fxml.FXML;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.control.ListView;
import javafx.scene.control.ProgressIndicator;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.TextField;
import javafx.scene.control.Tooltip;
import javafx.scene.image.ImageView;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.VBox;
import javafx.stage.Window;
import ua.passporttrainer.image.LearningImageLoader;
import ua.passporttrainer.image.PassportImageLocator;
import ua.passporttrainer.navigation.NavigationService;
import ua.passporttrainer.navigation.View;
import ua.passporttrainer.presentation.LearningDocumentPresentation;
import ua.passporttrainer.presentation.DocumentTerminologyPresentation;
import ua.passporttrainer.presentation.LearningCataloguePresentation;
import ua.passporttrainer.model.GeographicScope;
import ua.passporttrainer.presentation.ScopePresentation;
import ua.passporttrainer.presentation.ResponsivePresentation;
import ua.passporttrainer.presentation.ImageInspection;
import ua.passporttrainer.service.LearningService;

/** Passive full-catalogue browsing; scored generation still uses its own eligibility boundary. */
public final class LearningBrowserController {
    private final NavigationService navigationService;
    private final LearningService learningService;
    private final PassportImageLocator imageLocator;
    private final ResourceBundle resources;
    private final ScopePresentation scopePresentation;
    private final LearningCataloguePresentation presentation;
    private GeographicScope scope = GeographicScope.world();
    private List<LearningDocumentPresentation> documents = List.of();
    private LearningImageLoader loader;
    private LearningImageLoader.Ticket selectedLoad;
    private final Set<GalleryCell> cells = Collections.newSetFromMap(new WeakHashMap<>());
    private Window observedWindow;
    private Scene observedScene;
    private final ChangeListener<Window> windowListener = (observable, previous, current) -> observeWindow(current);
    private final ChangeListener<Boolean> showingListener = (observable, previous, showing) -> {
        if (showing) resumeImages(); else releaseImages();
    };

    @FXML private BorderPane learningRoot;
    @FXML private Button inspectImageButton;
    @FXML private ScrollPane learningHeaderScroll;
    @FXML private VBox learningHeading;
    @FXML private Label scopeContextLabel;
    @FXML private Label headingLabel;
    @FXML private Label documentTypeLabel;
    @FXML private Label documentTitleLabel;
    @FXML private Label variantLabel;
    @FXML private Label statusLabel;
    @FXML private Label geographyLabel;
    @FXML private Label identityLabel;
    @FXML private Label errorLabel;
    @FXML private Label documentCounterLabel;
    @FXML private Label galleryCountsLabel;
    @FXML private TextField imageFilter;
    @FXML private ListView<LearningDocumentPresentation> imageGallery;
    @FXML private StackPane imagePane;
    @FXML private ImageView passportImageView;
    @FXML private ProgressIndicator loadingIndicator;
    @FXML private Button previousButton;
    @FXML private Button nextButton;
    @FXML private Button practiceButton;
    @FXML private Button retryImageButton;

    public LearningBrowserController(NavigationService navigationService, LearningService learningService,
            PassportImageLocator imageLocator, DocumentTerminologyPresentation terminology, ResourceBundle resources) {
        this.navigationService = Objects.requireNonNull(navigationService, "navigationService");
        this.learningService = Objects.requireNonNull(learningService, "learningService");
        this.imageLocator = Objects.requireNonNull(imageLocator, "imageLocator");
        this.resources = Objects.requireNonNull(resources, "resources");
        this.scopePresentation = new ScopePresentation(resources);
        this.presentation = new LearningCataloguePresentation(resources, Objects.requireNonNull(terminology, "terminology"));
    }

    @FXML private void initialize() {
        ResponsivePresentation.attach(learningRoot);
        ResponsivePresentation.bindHeader(learningHeaderScroll, learningHeading, learningRoot);
        ResponsivePresentation.bindDocument(passportImageView, imagePane);
        inspectImageButton.disableProperty().bind(loadingIndicator.visibleProperty()
                .or(Bindings.isNull(passportImageView.imageProperty())));
        imageGallery.setCellFactory(ignored -> new GalleryCell());
        imageGallery.getSelectionModel().selectedItemProperty().addListener(
                (observable, previous, current) -> showCurrentDocument());
        imageFilter.textProperty().addListener((observable, previous, current) -> filterImages());
        learningRoot.sceneProperty().addListener((observable, previous, current) -> observeScene(current));
        setError(null);
        updateNavigationControls();
    }

    public void showEntity(String entityId) { showEntity(entityId, GeographicScope.world()); }

    public void showEntity(String entityId, GeographicScope scope) {
        this.scope = Objects.requireNonNull(scope, "scope");
        scopeContextLabel.setText(scopePresentation.label(scope));
        try {
            documents = learningService.findDocuments(entityId, scope);
            filterImages();
            if (documents.isEmpty()) setError(resources.getString("learning.entityUnavailable"));
        } catch (RuntimeException failure) {
            documents = List.of();
            filterImages();
            setError(resources.getString("error.learningLoad"));
        }
    }

    private void filterImages() {
        var selected = imageGallery.getSelectionModel().getSelectedItem();
        cells.forEach(GalleryCell::release);
        var filtered = presentation.filterImages(documents, imageFilter.getText());
        imageGallery.getItems().setAll(filtered);
        if (selected != null && filtered.contains(selected)) imageGallery.getSelectionModel().select(selected);
        else imageGallery.getSelectionModel().selectFirst();
        galleryCountsLabel.setText(MessageFormat.format(resources.getString("learning.full.imageCounts"),
                filtered.size(), documents.size()));
        imageGallery.refresh();
        showCurrentDocument();
    }

    @FXML private void showPreviousDocument() {
        int index = imageGallery.getSelectionModel().getSelectedIndex();
        if (index > 0) {
            imageGallery.getSelectionModel().select(index - 1);
            imageGallery.scrollTo(index - 1);
        }
    }

    @FXML private void showNextDocument() {
        int index = imageGallery.getSelectionModel().getSelectedIndex();
        if (index >= 0 && index + 1 < imageGallery.getItems().size()) {
            imageGallery.getSelectionModel().select(index + 1);
            imageGallery.scrollTo(index + 1);
        }
    }

    @FXML private void practiceCurrentEntity() {
        var selected = imageGallery.getSelectionModel().getSelectedItem();
        if (selected != null) navigationService.show(View.TRAINING_CONFIGURATION,
                TrainingConfigurationController.class, controller -> controller.showForEntity(selected.entityId(), scope));
    }

    @FXML private void goBack() { navigationService.goBack(); }
    @FXML private void inspectImage() { ImageInspection.show(passportImageView, resources); }
    @FXML private void retryImage() {
        loadSelectedImage();
        cells.forEach(GalleryCell::release);
        imageGallery.refresh();
    }

    private void showCurrentDocument() {
        var document = imageGallery.getSelectionModel().getSelectedItem();
        cancelSelected();
        updateNavigationControls();
        if (document == null) {
            headingLabel.setText(resources.getString("learning.unavailableHeading"));
            documentTypeLabel.setText("");
            for (Label label : List.of(documentTitleLabel, variantLabel, statusLabel, geographyLabel, identityLabel))
                label.setText("");
            documentCounterLabel.setText("");
            setError(documents.isEmpty() ? null : resources.getString("learning.full.noMatches"));
            return;
        }
        var label = presentation.label(document);
        headingLabel.setText(document.entityDisplayName());
        documentTypeLabel.setText(label.name());
        documentTypeLabel.setTooltip(label.sourceReference().isEmpty() ? null : new Tooltip(label.sourceReference()));
        documentTitleLabel.setText(label.category() + "\n" + label.detail());
        variantLabel.setText(presentation.variant(document));
        statusLabel.setText(presentation.status(document));
        geographyLabel.setText(resources.getString(document.geographyStatusKey()));
        identityLabel.setText(presentation.identity(document));
        documentCounterLabel.setText(MessageFormat.format(resources.getString("learning.documentCounter"),
                imageGallery.getSelectionModel().getSelectedIndex() + 1, imageGallery.getItems().size()));
        passportImageView.setAccessibleText(MessageFormat.format(resources.getString("learning.imageAccessible"),
                document.entityDisplayName(), label.name(), presentation.status(document)));
        loadSelectedImage();
    }

    private void loadSelectedImage() {
        cancelSelected();
        var selected = imageGallery.getSelectionModel().getSelectedItem();
        if (selected == null || !imagesVisible()) return;
        ensureLoader();
        setError(null);
        loadingIndicator.setVisible(true);
        selectedLoad = loader.load(selected.imageRelativePath(), false, result -> {
            loadingIndicator.setVisible(false);
            passportImageView.setImage(result.image());
            setError(result.failed() ? resources.getString("learning.full.imageFailure") : null);
        });
    }

    private void ensureLoader() {
        if (loader == null) loader = new LearningImageLoader(imageLocator);
    }

    private void cancelSelected() {
        if (selectedLoad != null) selectedLoad.close();
        selectedLoad = null;
        passportImageView.setImage(null);
        loadingIndicator.setVisible(false);
    }

    private void observeScene(Scene scene) {
        if (observedScene != null) observedScene.windowProperty().removeListener(windowListener);
        observedScene = scene;
        if (scene != null) scene.windowProperty().addListener(windowListener);
        observeWindow(scene == null ? null : scene.getWindow());
    }

    private void observeWindow(Window window) {
        if (observedWindow != null) observedWindow.showingProperty().removeListener(showingListener);
        observedWindow = window;
        releaseImages();
        if (window != null) window.showingProperty().addListener(showingListener);
        if (imagesVisible()) resumeImages();
    }

    private boolean imagesVisible() {
        return learningRoot.getScene() != null && observedWindow != null && observedWindow.isShowing();
    }

    private void resumeImages() {
        if (!imagesVisible()) return;
        ensureLoader();
        imageGallery.refresh();
        loadSelectedImage();
    }

    private void releaseImages() {
        cancelSelected();
        cells.forEach(GalleryCell::release);
        if (loader != null) loader.close();
        loader = null;
    }

    private void updateNavigationControls() {
        int index = imageGallery.getSelectionModel().getSelectedIndex();
        previousButton.setDisable(index <= 0);
        nextButton.setDisable(index < 0 || index + 1 >= imageGallery.getItems().size());
        practiceButton.setDisable(index < 0);
        retryImageButton.setDisable(index < 0);
    }

    private void setError(String message) {
        boolean visible = message != null && !message.isBlank();
        errorLabel.setText(visible ? message : "");
        errorLabel.setVisible(visible);
        errorLabel.setManaged(visible);
    }

    private final class GalleryCell extends ListCell<LearningDocumentPresentation> {
        private final ImageView thumbnail = new ImageView();
        private LearningImageLoader.Ticket request;
        private String previewFor;

        GalleryCell() {
            cells.add(this);
            setWrapText(true);
            prefWidthProperty().bind(imageGallery.widthProperty().subtract(24));
            setMaxWidth(USE_PREF_SIZE);
            thumbnail.setFitWidth(112);
            thumbnail.setFitHeight(84);
            thumbnail.setPreserveRatio(true);
            thumbnail.setSmooth(true);
            sceneProperty().addListener((observable, previous, current) -> {
                if (current == null) release(); else Platform.runLater(this::refreshPreview);
            });
            boundsInParentProperty().addListener(observable -> refreshPreview());
        }

        @Override protected void updateItem(LearningDocumentPresentation image, boolean empty) {
            var previous = getItem();
            super.updateItem(image, empty);
            if (previous != image || empty) release();
            setText(empty || image == null ? null : presentation.galleryText(image));
            setGraphic(empty || image == null ? null : thumbnail);
            setTooltip(empty || image == null ? null : new Tooltip(presentation.identity(image)));
            // VirtualFlow also updates measurement cells. Decode only after layout establishes visibility.
            if (!empty && image != null) Platform.runLater(this::refreshPreview);
        }

        private void refreshPreview() {
            var image = getItem();
            boolean visible = imagesVisible() && isVisible() && !isEmpty() && image != null
                    && getWidth() > 0 && getHeight() > 0 && getScene() != null
                    && localToScene(getBoundsInLocal()).intersects(imageGallery.localToScene(imageGallery.getBoundsInLocal()));
            if (!visible) {
                release();
                return;
            }
            if (image.imageId().equals(previewFor)) return;
            release();
            ensureLoader();
            previewFor = image.imageId();
            request = loader.load(image.imageRelativePath(), true, result -> {
                thumbnail.setImage(result.image());
                if (result.failed()) setText(presentation.galleryText(image) + "\n" + resources.getString("learning.full.previewFailure"));
            });
        }

        private void release() {
            if (request != null) request.close();
            request = null;
            thumbnail.setImage(null);
            previewFor = null;
        }
    }
}
