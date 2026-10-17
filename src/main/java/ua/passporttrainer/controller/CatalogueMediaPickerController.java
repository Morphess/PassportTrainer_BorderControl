package ua.passporttrainer.controller;

import java.util.Objects;
import java.util.ResourceBundle;
import java.util.function.Consumer;
import java.util.function.Function;

import javafx.beans.value.ChangeListener;
import javafx.fxml.FXML;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.control.ListView;
import javafx.scene.control.ProgressIndicator;
import javafx.scene.control.Tooltip;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.util.StringConverter;
import ua.passporttrainer.media.InvalidManagedMediaException;
import ua.passporttrainer.model.ContinentCode;
import ua.passporttrainer.model.GeographicScope;
import ua.passporttrainer.model.MediaMetadata;
import ua.passporttrainer.navigation.NavigationService;
import ua.passporttrainer.presentation.CatalogueMediaPresentationMapper;
import ua.passporttrainer.presentation.ResponsivePresentation;
import ua.passporttrainer.presentation.ScopePresentation;
import ua.passporttrainer.service.AdminCatalogueMediaService;
import ua.passporttrainer.service.AdminCatalogueMediaService.Document;
import ua.passporttrainer.service.AdminCatalogueMediaService.ImageCandidate;
import ua.passporttrainer.service.AdminCatalogueMediaService.Issuer;
import ua.passporttrainer.service.AuthorizationException;
import ua.passporttrainer.service.CatalogueMediaSelectionException;

/** ADMIN selection state only: canonical lookup, validation and managed storage belong to services. */
public final class CatalogueMediaPickerController {
    private final NavigationService navigationService;
    private final AdminCatalogueMediaService catalogueMediaService;
    private final CatalogueMediaPresentationMapper presentationMapper;
    private final ResourceBundle resources;
    private Consumer<MediaMetadata> onImported;
    private Image preview;
    private boolean changingFilters;
    private boolean accessDenied;
    private final ChangeListener<Number> previewProgress = (observable, previous, current) -> updatePreviewState();
    private final ChangeListener<Boolean> previewError = (observable, previous, current) -> updatePreviewState();

    @FXML private BorderPane catalogueMediaRoot;
    @FXML private ComboBox<GeographicScope> scopeComboBox;
    @FXML private ComboBox<Issuer> issuerComboBox;
    @FXML private ComboBox<Document> documentComboBox;
    @FXML private ListView<ImageCandidate> imageList;
    @FXML private StackPane previewPane;
    @FXML private ImageView previewImageView;
    @FXML private ProgressIndicator previewLoadingIndicator;
    @FXML private Label selectionLabel;
    @FXML private Label terminologyLabel;
    @FXML private Label reviewLabel;
    @FXML private Label statusLabel;
    @FXML private Button importButton;
    @FXML private Button cancelButton;

    public CatalogueMediaPickerController(NavigationService navigationService,
            AdminCatalogueMediaService catalogueMediaService,
            CatalogueMediaPresentationMapper presentationMapper, ResourceBundle resources) {
        this.navigationService = Objects.requireNonNull(navigationService, "navigationService");
        this.catalogueMediaService = Objects.requireNonNull(catalogueMediaService, "catalogueMediaService");
        this.presentationMapper = Objects.requireNonNull(presentationMapper, "presentationMapper");
        this.resources = Objects.requireNonNull(resources, "resources");
        catalogueMediaService.requireAdminAccess();
    }

    @FXML private void initialize() {
        ScopePresentation scopes = new ScopePresentation(resources);
        scopeComboBox.setConverter(converter(scopes::label));
        issuerComboBox.setConverter(converter(Issuer::displayName));
        documentComboBox.setConverter(converter(presentationMapper::documentLabel));
        scopeComboBox.getItems().add(GeographicScope.world());
        for (ContinentCode code : ContinentCode.values()) {
            scopeComboBox.getItems().add(GeographicScope.continent(code));
        }
        scopeComboBox.getSelectionModel().selectFirst();
        imageList.setCellFactory(ignored -> new ImageCell());
        imageList.setPlaceholder(new Label(resources.getString("catalogueMedia.chooseDocument")));
        ResponsivePresentation.bindDocument(previewImageView, previewPane);
        terminologyLabel.managedProperty().bind(terminologyLabel.visibleProperty());
        terminologyLabel.visibleProperty().bind(terminologyLabel.textProperty().isNotEmpty());
        previewImageView.setAccessibleText(resources.getString("catalogueMedia.previewAccessible"));
        scopeComboBox.valueProperty().addListener((observable, previous, current) -> refreshIssuers());
        issuerComboBox.valueProperty().addListener((observable, previous, current) -> refreshDocuments());
        documentComboBox.valueProperty().addListener((observable, previous, current) -> refreshImages());
        imageList.getSelectionModel().selectedItemProperty().addListener(
                (observable, previous, current) -> showPreview(current));
        catalogueMediaRoot.sceneProperty().addListener((observable, previous, current) -> {
            if (current == null) {
                stopPreview();
            }
        });
        refreshIssuers();
    }

    public void selectFor(Consumer<MediaMetadata> onImported) {
        this.onImported = Objects.requireNonNull(onImported, "onImported");
        updatePreviewState();
    }

    private void refreshIssuers() {
        if (changingFilters || scopeComboBox.getValue() == null) return;
        changingFilters = true;
        try {
            clearImages();
            documentComboBox.getItems().clear();
            issuerComboBox.getItems().clear();
            issuerComboBox.getItems().setAll(catalogueMediaService.findIssuers(scopeComboBox.getValue()));
            showStatus(issuerComboBox.getItems().isEmpty() ? "catalogueMedia.emptyIssuers"
                    : "catalogueMedia.chooseIssuer", false);
        } catch (RuntimeException exception) {
            showQueryFailure(exception);
        } finally {
            changingFilters = false;
            updateFilters();
        }
    }

    private void refreshDocuments() {
        if (changingFilters) return;
        changingFilters = true;
        try {
            clearImages();
            documentComboBox.getItems().clear();
            Issuer issuer = issuerComboBox.getValue();
            if (issuer != null) {
                documentComboBox.getItems().setAll(catalogueMediaService.findDocuments(issuer.entityId()));
                showStatus(documentComboBox.getItems().isEmpty() ? "catalogueMedia.emptyDocuments"
                        : "catalogueMedia.chooseDocument", false);
            }
        } catch (RuntimeException exception) {
            showQueryFailure(exception);
        } finally {
            changingFilters = false;
            updateFilters();
        }
    }

    private void refreshImages() {
        if (changingFilters) return;
        clearImages();
        Issuer issuer = issuerComboBox.getValue();
        Document document = documentComboBox.getValue();
        if (issuer == null || document == null) return;
        try {
            imageList.getItems().setAll(catalogueMediaService.findImages(issuer.entityId(), document.documentId()));
            imageList.setPlaceholder(new Label(resources.getString("catalogueMedia.emptyImages")));
            showStatus(imageList.getItems().isEmpty() ? "catalogueMedia.emptyImages" : "catalogueMedia.chooseImage", false);
        } catch (RuntimeException exception) {
            showQueryFailure(exception);
        }
    }

    private void clearImages() {
        stopPreview();
        imageList.getSelectionModel().clearSelection();
        imageList.getItems().clear();
        selectionLabel.setText(resources.getString("catalogueMedia.previewPrompt"));
        reviewLabel.setText("");
        terminologyLabel.setText("");
        selectionLabel.setTooltip(null);
        importButton.setDisable(true);
    }

    private void showPreview(ImageCandidate candidate) {
        stopPreview();
        selectionLabel.setTooltip(null);
        terminologyLabel.setText("");
        if (candidate == null || catalogueMediaRoot.getScene() == null) {
            selectionLabel.setText(resources.getString("catalogueMedia.previewPrompt"));
            reviewLabel.setText("");
            return;
        }
        selectionLabel.setText(presentationMapper.candidateLabel(candidate));
        String source = presentationMapper.sourceReference(candidate);
        selectionLabel.setTooltip(source.isEmpty() ? null : new Tooltip(source));
        terminologyLabel.setText(presentationMapper.candidateDetails(candidate));
        reviewLabel.setText(presentationMapper.reviewLabel(candidate.reviewStatus()));
        try {
            preview = new Image(catalogueMediaService.previewImage(candidate.documentId(), candidate.imageId())
                    .toString(), 1100, 850, true, true, true);
            previewImageView.setImage(preview);
            preview.progressProperty().addListener(previewProgress);
            preview.errorProperty().addListener(previewError);
            updatePreviewState();
        } catch (RuntimeException exception) {
            showSourceFailure(exception);
        }
    }

    private void updatePreviewState() {
        boolean loading = preview != null && !preview.isError() && preview.getProgress() < 1;
        previewLoadingIndicator.setVisible(loading);
        previewLoadingIndicator.setManaged(loading);
        boolean ready = preview != null && !preview.isError() && preview.getProgress() >= 1;
        importButton.setDisable(accessDenied || onImported == null || !ready
                || imageList.getSelectionModel().getSelectedItem() == null);
        if (preview != null && preview.isError()) showStatus("catalogueMedia.sourceUnavailable", true);
    }

    private void stopPreview() {
        if (preview != null) {
            preview.progressProperty().removeListener(previewProgress);
            preview.errorProperty().removeListener(previewError);
            if (preview.getProgress() < 1) preview.cancel();
            preview = null;
        }
        previewImageView.setImage(null);
        previewLoadingIndicator.setVisible(false);
        previewLoadingIndicator.setManaged(false);
        importButton.setDisable(true);
    }

    @FXML private void importSelection() {
        ImageCandidate candidate = imageList.getSelectionModel().getSelectedItem();
        if (candidate == null || importButton.isDisabled()) return;
        try {
            MediaMetadata imported = catalogueMediaService.importImage(candidate.documentId(), candidate.imageId());
            navigationService.goBack();
            onImported.accept(imported);
        } catch (AuthorizationException exception) {
            denyAccess();
        } catch (InvalidManagedMediaException exception) {
            showStatus("catalogueMedia.invalidImage", true);
        } catch (CatalogueMediaSelectionException exception) {
            showSourceFailure(exception);
        } catch (RuntimeException exception) {
            showStatus("catalogueMedia.importFailure", true);
        }
    }

    @FXML private void cancel() { navigationService.goBack(); }

    private void updateFilters() {
        scopeComboBox.setDisable(accessDenied);
        issuerComboBox.setDisable(accessDenied || issuerComboBox.getItems().isEmpty());
        documentComboBox.setDisable(accessDenied || documentComboBox.getItems().isEmpty());
        imageList.setDisable(accessDenied);
    }

    private void denyAccess() {
        accessDenied = true;
        stopPreview();
        updateFilters();
        showStatus("catalogueMedia.accessDenied", true);
    }

    private void showQueryFailure(RuntimeException exception) {
        if (exception instanceof AuthorizationException) denyAccess();
        else showStatus("catalogueMedia.queryFailure", true);
    }

    private void showSourceFailure(RuntimeException exception) {
        if (exception instanceof AuthorizationException) denyAccess();
        else showStatus(exception instanceof CatalogueMediaSelectionException selection
                && selection.reason() == CatalogueMediaSelectionException.Reason.INVALID_REFERENCE
                ? "catalogueMedia.invalidReference" : "catalogueMedia.sourceUnavailable", true);
    }

    private void showStatus(String key, boolean error) {
        statusLabel.setText(resources.getString(key));
        statusLabel.getStyleClass().removeAll("support-label", "error-label");
        statusLabel.getStyleClass().add(error ? "error-label" : "support-label");
    }

    private static <T> StringConverter<T> converter(Function<T, String> label) {
        return new StringConverter<>() {
            @Override public String toString(T value) { return value == null ? "" : label.apply(value); }
            @Override public T fromString(String value) { throw new UnsupportedOperationException("Non-editable selection"); }
        };
    }

    /** Only realized virtual cells decode bounded thumbnails; recycled/detached cells cancel loading. */
    private final class ImageCell extends ListCell<ImageCandidate> {
        private final ImageView thumbnailView = new ImageView();
        private final Label caption = new Label();
        private final Label failure = new Label();
        private final VBox text = new VBox(8, caption, failure);
        private final HBox card = new HBox(14, thumbnailView, text);
        private Image thumbnail;
        private final ChangeListener<Boolean> error = (observable, previous, current) -> {
            if (current) showFailure();
        };

        ImageCell() {
            thumbnailView.setFitWidth(220);
            thumbnailView.setFitHeight(160);
            thumbnailView.setPreserveRatio(true);
            thumbnailView.setSmooth(true);
            thumbnailView.setAccessibleText(resources.getString("catalogueMedia.previewAccessible"));
            caption.setWrapText(true);
            caption.maxWidthProperty().bind(javafx.beans.binding.Bindings.max(1, widthProperty().subtract(270)));
            failure.setWrapText(true);
            failure.getStyleClass().add("error-label");
            card.setAlignment(Pos.CENTER_LEFT);
            getStyleClass().add("catalogue-media-card");
            sceneProperty().addListener((observable, previous, current) -> {
                if (current == null) release();
            });
        }

        @Override protected void updateItem(ImageCandidate candidate, boolean empty) {
            super.updateItem(candidate, empty);
            release();
            if (empty || candidate == null) {
                setGraphic(null);
                setAccessibleText(null);
                return;
            }
            caption.setText(presentationMapper.candidateLabel(candidate));
            setAccessibleText(caption.getText());
            failure.setVisible(false);
            failure.setManaged(false);
            setGraphic(card);
            if (catalogueMediaRoot.getScene() == null) return;
            try {
                thumbnail = new Image(catalogueMediaService.previewImage(candidate.documentId(), candidate.imageId())
                        .toString(), 220, 160, true, true, true);
                thumbnailView.setImage(thumbnail);
                thumbnail.errorProperty().addListener(error);
                if (thumbnail.isError()) showFailure();
            } catch (RuntimeException exception) {
                showFailure();
                if (exception instanceof AuthorizationException) denyAccess();
            }
        }

        private void showFailure() {
            failure.setText(resources.getString("catalogueMedia.sourceUnavailable"));
            failure.setVisible(true);
            failure.setManaged(true);
        }

        private void release() {
            if (thumbnail != null) {
                thumbnail.errorProperty().removeListener(error);
                if (thumbnail.getProgress() < 1) thumbnail.cancel();
                thumbnail = null;
            }
            thumbnailView.setImage(null);
        }
    }
}
