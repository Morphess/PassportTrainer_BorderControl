package ua.passporttrainer.ui;

import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.SQLException;
import java.sql.Statement;
import java.text.MessageFormat;
import java.text.Normalizer;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.Enumeration;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.ResourceBundle;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.BooleanSupplier;
import java.util.function.LongSupplier;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.logging.SimpleFormatter;
import java.util.logging.StreamHandler;

import javax.imageio.ImageIO;

import javafx.application.Platform;
import javafx.css.PseudoClass;
import javafx.geometry.Bounds;
import javafx.geometry.Point2D;
import javafx.scene.Parent;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.ListView;
import javafx.scene.control.PasswordField;
import javafx.scene.control.RadioButton;
import javafx.scene.control.Spinner;
import javafx.scene.control.TableView;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;
import javafx.scene.control.ToggleButton;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.input.MouseButton;
import javafx.scene.input.MouseEvent;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.Region;
import javafx.scene.control.ScrollPane;
import javafx.stage.Window;
import javafx.scene.shape.SVGPath;
import javafx.stage.Stage;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import ua.passporttrainer.CatalogueTestSupport;
import ua.passporttrainer.catalogue.CatalogueApplicationContext;
import ua.passporttrainer.controller.AdminAssessmentUiDependencies;
import ua.passporttrainer.controller.AdminQuestionBankUiDependencies;
import ua.passporttrainer.controller.AssessmentActionConfirmation;
import ua.passporttrainer.controller.AssessmentBuilderController;
import ua.passporttrainer.controller.AssessmentListController;
import ua.passporttrainer.controller.ApplicationControllerFactory;
import ua.passporttrainer.controller.LearningBrowserController;
import ua.passporttrainer.controller.MediaSourceChooser;
import ua.passporttrainer.controller.PassportDetailsController;
import ua.passporttrainer.controller.PassportListController;
import ua.passporttrainer.controller.QuestionArchiveConfirmation;
import ua.passporttrainer.controller.QuestionBankController;
import ua.passporttrainer.controller.QuestionEditorController;
import ua.passporttrainer.controller.QuestionController;
import ua.passporttrainer.controller.SessionAbandonmentConfirmation;
import ua.passporttrainer.controller.StartController;
import ua.passporttrainer.database.ApplicationDatabaseContext;
import ua.passporttrainer.database.SQLiteConnectionProvider;
import ua.passporttrainer.image.FileSystemPassportImageLocator;
import ua.passporttrainer.image.PassportImageLocator;
import ua.passporttrainer.map.WorldMapPane;
import ua.passporttrainer.model.AssessmentDefinition;
import ua.passporttrainer.model.AssessmentDraftDefinition;
import ua.passporttrainer.model.AssessmentOrderingPolicy;
import ua.passporttrainer.model.AssessmentState;
import ua.passporttrainer.model.AssessmentVersion;
import ua.passporttrainer.model.AuthoredQuestionType;
import ua.passporttrainer.model.Country;
import ua.passporttrainer.model.ContinentCode;
import ua.passporttrainer.model.GeographicScope;
import ua.passporttrainer.model.QuestionApplicability;
import ua.passporttrainer.model.ExamResult;
import ua.passporttrainer.model.NewUser;
import ua.passporttrainer.model.PassportDocument;
import ua.passporttrainer.model.PassportImage;
import ua.passporttrainer.model.Question;
import ua.passporttrainer.model.QuestionLifecycleState;
import ua.passporttrainer.model.QuestionOption;
import ua.passporttrainer.model.QuestionVersion;
import ua.passporttrainer.model.QuizCandidate;
import ua.passporttrainer.model.QuizMode;
import ua.passporttrainer.model.QuizQuestionType;
import ua.passporttrainer.model.QuizSessionLifecycle;
import ua.passporttrainer.model.User;
import ua.passporttrainer.model.UserRole;
import ua.passporttrainer.navigation.NavigationException;
import ua.passporttrainer.navigation.NavigationService;
import ua.passporttrainer.navigation.View;
import ua.passporttrainer.presentation.LearningEntityPresentation;
import ua.passporttrainer.presentation.AssessmentListItemPresentation;
import ua.passporttrainer.presentation.AssessmentQuestionPresentation;
import ua.passporttrainer.presentation.QuestionBankItemPresentation;
import ua.passporttrainer.presentation.ResultHistoryItemPresentation;
import ua.passporttrainer.presentation.TrainingScopePresentation;
import ua.passporttrainer.repository.PassportRepository;
import ua.passporttrainer.repository.RepositoryAccessException;
import ua.passporttrainer.repository.ResultRepository;
import ua.passporttrainer.repository.UserRepository;
import ua.passporttrainer.security.AuthenticatedUser;
import ua.passporttrainer.security.CurrentUserSession;
import ua.passporttrainer.security.PasswordHasher;
import ua.passporttrainer.service.AccountSessionService;
import ua.passporttrainer.service.AuthenticationService;
import ua.passporttrainer.service.AuthorizationException;
import ua.passporttrainer.service.AuthorizationService;
import ua.passporttrainer.service.CurrentUserResultsService;
import ua.passporttrainer.service.ExamResultService;
import ua.passporttrainer.service.ExaminationConfigurationFactory;
import ua.passporttrainer.service.GeneratedQuestionSetProvider;
import ua.passporttrainer.service.PassportService;
import ua.passporttrainer.service.QuestionVersionInput;
import ua.passporttrainer.service.QuizGenerationService;
import ua.passporttrainer.service.QuizSessionCoordinator;
import ua.passporttrainer.service.QuizSessionLifecycleService;
import ua.passporttrainer.service.StatisticsService;
import ua.passporttrainer.service.UserAccountService;
import ua.passporttrainer.service.AuthoredQuestionSetProvider;
import ua.passporttrainer.service.AuthoredRuntimeTestSupport;
import ua.passporttrainer.service.MutableClock;
import ua.passporttrainer.service.PublishedAssessmentQueryService;
import ua.passporttrainer.service.RoutingQuestionSetProvider;
import ua.passporttrainer.terminology.TerminologyRegistry;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CatalogueUiSmokeTest {

    private static final ResourceBundle RESOURCES = ResourceBundle.getBundle("i18n.messages");
    private static final Pattern SVG_NUMBER = Pattern.compile(
            "-?(?:\\d+(?:\\.\\d*)?|\\.\\d+)(?:[eE][+-]?\\d+)?"
    );

    @TempDir
    Path temporaryDirectory;

    @BeforeAll
    static void startJavaFx() throws InterruptedException {
        CountDownLatch started = new CountDownLatch(1);
        Platform.startup(started::countDown);
        assertTrue(started.await(10, TimeUnit.SECONDS), "JavaFX toolkit did not start");
        Platform.setImplicitExit(false);
    }

    @AfterAll
    static void stopJavaFx() {
        Platform.exit();
    }

    @Test
    void cataloguePickerCreatesPromptAndFourOptionMediaThenImmutablePcReplacement() throws Exception {
        Path root = temporaryDirectory.resolve("catalogue-picker-vertical");
        Path cataloguePath = root.resolve("catalogue.sqlite");
        Files.createDirectories(root);
        CatalogueTestSupport.importCatalogue(cataloguePath);
        var catalogue = CatalogueApplicationContext.openReadOnly(cataloguePath);
        var application = AuthoredRuntimeTestSupport.open(root.resolve("application"));
        Path assets = root.resolve("assets");
        var choices = catalogueImageChoices(catalogue, assets);
        Path pcImage = writeUiImage(root.resolve("pc.png"), 8, 6);
        AtomicReference<Stage> stage = new AtomicReference<>();
        AtomicReference<Parent> editor = new AtomicReference<>();
        AtomicReference<Parent> picker = new AtomicReference<>();
        AtomicInteger pcSelections = new AtomicInteger();
        try {
            onFxThread(() -> {
                stage.set(new Stage());
                var factory = questionBankFactory(catalogue, application,
                        owner -> { pcSelections.incrementAndGet(); return Optional.of(pcImage); },
                        ignored -> true, assets);
                var navigation = new NavigationService(stage.get(), RESOURCES, factory);
                navigation.show(View.START);
                stage.get().show();
                control(stage.get().getScene().getRoot(), "#questionBankButton", Button.class).fire();
                control(stage.get().getScene().getRoot(), "#createQuestionButton", Button.class).fire();
                editor.set(stage.get().getScene().getRoot());
                editor.get().applyCss();
                control(editor.get(), "#promptField", TextArea.class).setText("Оберіть відповідний документ.");
                control(editor.get(), "#questionTypeComboBox", ComboBox.class)
                        .getSelectionModel().select(AuthoredQuestionType.IMAGE_BASED);
                control(editor.get(), "#applicabilityComboBox", ComboBox.class)
                        .getSelectionModel().select(QuestionApplicability.globalNeutral());
                control(editor.get(), "#addOptionButton", Button.class).fire();
                control(editor.get(), "#addOptionButton", Button.class).fire();
                for (int index = 0; index < 4; index++) {
                    control(editor.get(), "#optionText-" + index, TextField.class).setText("Варіант " + (index + 1));
                }
                control(editor.get(), "#optionCorrect-2", RadioButton.class).fire();
                control(editor.get(), "#questionMediaCatalogueButton", Button.class).fire();
                picker.set(stage.get().getScene().getRoot());
                chooseCatalogueImage(picker.get(), choices.getFirst(), true);
                assertTrue(application.mediaRepository().findAll().isEmpty());
            });
            awaitFxCondition(() -> !control(picker.get(), "#importButton", Button.class).isDisabled());
            onFxThread(() -> {
                layoutAt(picker.get(), 1366, 768);
                ImageView preview = control(picker.get(), "#previewImageView", ImageView.class);
                assertDocumentFits(preview, control(picker.get(), "#previewPane", StackPane.class));
                assertTrue(preview.getFitHeight() >= 300);
                Label selectedDescription = control(picker.get(), "#selectionLabel", Label.class);
                assertTrue(selectedDescription.getHeight() >= selectedDescription.prefHeight(selectedDescription.getWidth()) - 1,
                        "The selected document description must remain readable rather than ellipsized");
                assertSafeCataloguePickerLabels(picker.get(), choices.getFirst());
                assertTrue(application.mediaRepository().findAll().isEmpty());
                control(picker.get(), "#importButton", Button.class).fire();
                assertSame(editor.get(), stage.get().getScene().getRoot());
                assertNotNull(control(editor.get(), "#questionMediaPreview", ImageView.class).getImage());
                assertEquals("Оберіть відповідний документ.", control(editor.get(), "#promptField", TextArea.class).getText());
            });
            for (int index = 0; index < 4; index++) {
                int optionIndex = index;
                onFxThread(() -> {
                    control(editor.get(), "#optionMediaCatalogue-" + optionIndex, Button.class).fire();
                    picker.set(stage.get().getScene().getRoot());
                    chooseCatalogueImage(picker.get(), choices.get(optionIndex), false);
                });
                awaitFxCondition(() -> !control(picker.get(), "#importButton", Button.class).isDisabled());
                onFxThread(() -> {
                    control(picker.get(), "#importButton", Button.class).fire();
                    assertSame(editor.get(), stage.get().getScene().getRoot());
                    assertNotNull(control(editor.get(), "#optionMediaPreview-" + optionIndex, ImageView.class).getImage());
                });
            }
            onFxThread(() -> {
                control(editor.get(), "#saveButton", Button.class).fire();
                var question = application.adminQuestionService().listQuestions().getFirst();
                var first = application.adminQuestionService().listQuestionVersions(question.questionId()).getFirst();
                assertTrue(first.mediaId().isPresent());
                assertEquals(4, first.options().stream().map(option -> option.mediaId().orElseThrow()).distinct().count());
                for (int index = 0; index < 4; index++) {
                    var media = application.adminMediaService().findMetadata(first.options().get(index).mediaId().orElseThrow()).orElseThrow();
                    assertEquals(Optional.of(choices.get(index).image().sha256()), media.sha256());
                    assertEquals(ua.passporttrainer.model.MediaReferenceType.UPLOADED_FILE, media.referenceType());
                }
                control(editor.get(), "#questionMediaImportButton", Button.class).fire();
                control(editor.get(), "#saveButton", Button.class).fire();
                var versions = application.adminQuestionService().listQuestionVersions(question.questionId());
                assertEquals(2, versions.size());
                assertEquals(first, versions.getFirst());
                assertNotEquals(first.mediaId(), versions.getLast().mediaId());
                var replacement = application.adminMediaService().findMetadata(versions.getLast().mediaId().orElseThrow()).orElseThrow();
                assertEquals(8, replacement.widthPixels().orElseThrow());
                assertEquals(6, replacement.heightPixels().orElseThrow());
                assertEquals(1, pcSelections.get());
                for (var choice : choices) {
                    assertEquals(-1L, Files.mismatch(Path.of("Зразки паспортних документів").resolve(choice.image().relativePath()),
                            assets.resolve(choice.image().relativePath())));
                }
            });
        } finally {
            if (stage.get() != null) onFxThread(stage.get()::close);
        }
    }

    @Test
    void cataloguePickerCancelMissingSourceChecksumAndQueryFailuresDoNotChangeEditorMedia() throws Exception {
        Path root = temporaryDirectory.resolve("catalogue-picker-failures");
        Files.createDirectories(root);
        Path cataloguePath = root.resolve("catalogue.sqlite");
        CatalogueTestSupport.importCatalogue(cataloguePath);
        var catalogue = CatalogueApplicationContext.openReadOnly(cataloguePath);
        var application = AuthoredRuntimeTestSupport.open(root.resolve("application"));
        Path assets = root.resolve("assets");
        var choice = catalogueImageChoices(catalogue, assets).getFirst();
        AtomicReference<Stage> stage = new AtomicReference<>();
        AtomicReference<NavigationService> navigation = new AtomicReference<>();
        AtomicReference<Parent> editor = new AtomicReference<>();
        AtomicReference<Parent> picker = new AtomicReference<>();
        try {
            onFxThread(() -> {
                stage.set(new Stage());
                navigation.set(new NavigationService(stage.get(), RESOURCES,
                        questionBankFactory(catalogue, application, owner -> Optional.empty(), ignored -> true, assets)));
                navigation.get().show(View.QUESTION_BANK);
                stage.get().show();
                control(stage.get().getScene().getRoot(), "#createQuestionButton", Button.class).fire();
                editor.set(stage.get().getScene().getRoot());
                editor.get().applyCss();
                control(editor.get(), "#questionMediaCatalogueButton", Button.class).fire();
                picker.set(stage.get().getScene().getRoot());
                chooseCatalogueImage(picker.get(), choice, false);
                control(picker.get(), "#cancelButton", Button.class).fire();
                assertSame(editor.get(), stage.get().getScene().getRoot());
                assertNull(control(editor.get(), "#questionMediaPreview", ImageView.class).getImage());
                assertTrue(application.mediaRepository().findAll().isEmpty());
            });
            Path copiedSource = assets.resolve(choice.image().relativePath());
            Files.delete(copiedSource);
            onFxThread(() -> {
                control(editor.get(), "#questionMediaCatalogueButton", Button.class).fire();
                picker.set(stage.get().getScene().getRoot());
                chooseCatalogueImage(picker.get(), choice, false);
                assertTrue(control(picker.get(), "#importButton", Button.class).isDisabled());
                assertEquals(RESOURCES.getString("catalogueMedia.sourceUnavailable"),
                        control(picker.get(), "#statusLabel", Label.class).getText());
                control(picker.get(), "#cancelButton", Button.class).fire();
            });
            writeUiImage(copiedSource, 7, 5); // A valid image, but no longer the registered catalogue bytes.
            onFxThread(() -> {
                control(editor.get(), "#questionMediaCatalogueButton", Button.class).fire();
                picker.set(stage.get().getScene().getRoot());
                chooseCatalogueImage(picker.get(), choice, false);
            });
            awaitFxCondition(() -> !control(picker.get(), "#importButton", Button.class).isDisabled());
            onFxThread(() -> {
                control(picker.get(), "#importButton", Button.class).fire();
                assertSame(picker.get(), stage.get().getScene().getRoot());
                assertEquals(RESOURCES.getString("catalogueMedia.invalidImage"),
                        control(picker.get(), "#statusLabel", Label.class).getText());
                assertTrue(application.mediaRepository().findAll().isEmpty());
                assertNull(control(editor.get(), "#questionMediaPreview", ImageView.class).getImage());
                control(picker.get(), "#cancelButton", Button.class).fire();
            });
            Files.delete(cataloguePath);
            onFxThread(() -> {
                control(editor.get(), "#questionMediaCatalogueButton", Button.class).fire();
                picker.set(stage.get().getScene().getRoot());
                assertEquals(RESOURCES.getString("catalogueMedia.queryFailure"),
                        control(picker.get(), "#statusLabel", Label.class).getText());
                assertTrue(control(picker.get(), "#importButton", Button.class).isDisabled());
                control(picker.get(), "#cancelButton", Button.class).fire();
                assertSame(editor.get(), stage.get().getScene().getRoot());
                assertTrue(application.mediaRepository().findAll().isEmpty());
                application.currentUserSession().logout();
                control(editor.get(), "#questionMediaCatalogueButton", Button.class).fire();
                assertSame(editor.get(), stage.get().getScene().getRoot());
                assertEquals(RESOURCES.getString("questionBank.error.accessDenied"),
                        control(editor.get(), "#statusLabel", Label.class).getText());
                assertTrue(control(editor.get(), "#questionMediaCatalogueButton", Button.class).isDisabled());
            });
            try (var files = Files.walk(root.resolve("application/media"))) {
                assertEquals(0L, files.filter(Files::isRegularFile).count());
            }
        } finally {
            if (stage.get() != null) onFxThread(stage.get()::close);
        }
    }

    private record CatalogueChoice(String issuerId, String documentId, PassportImage image) { }

    private static List<CatalogueChoice> catalogueImageChoices(CatalogueApplicationContext catalogue, Path assets)
            throws Exception {
        List<CatalogueChoice> choices = new ArrayList<>();
        for (var entity : catalogue.learningService().findEligibleEntities()) {
            var document = catalogue.passportService().findByCountryId(entity.entityId()).stream()
                    .filter(value -> value.reviewStatus() == ua.passporttrainer.model.ReviewStatus.VERIFIED
                            && value.imageCount() > 0).findFirst().orElseThrow();
            var image = catalogue.passportService().findImages(document.id()).getFirst();
            Path destination = assets.resolve(image.relativePath());
            Files.createDirectories(destination.getParent());
            Files.copy(Path.of("Зразки паспортних документів").resolve(image.relativePath()), destination);
            choices.add(new CatalogueChoice(entity.entityId(), document.id(), image));
        }
        return List.copyOf(choices);
    }

    @SuppressWarnings("unchecked")
    private static void chooseCatalogueImage(Parent picker, CatalogueChoice choice, boolean keyboard) {
        picker.applyCss();
        ComboBox<GeographicScope> scopes = control(picker, "#scopeComboBox", ComboBox.class);
        assertEquals(GeographicScope.world(), scopes.getValue());
        var continent = ua.passporttrainer.geography.GeographyRegistry.defaultRegistry()
                .entry(choice.issuerId()).orElseThrow().continent().orElseThrow();
        scopes.getSelectionModel().select(GeographicScope.continent(continent));
        ComboBox<ua.passporttrainer.service.AdminCatalogueMediaService.Issuer> issuers =
                control(picker, "#issuerComboBox", ComboBox.class);
        assertTrue(issuers.getItems().stream().allMatch(value ->
                ua.passporttrainer.geography.GeographyRegistry.defaultRegistry()
                        .entityIds(continent).contains(value.entityId())));
        issuers.getSelectionModel().select(issuers.getItems().stream()
                .filter(value -> value.entityId().equals(choice.issuerId())).findFirst().orElseThrow());
        ComboBox<ua.passporttrainer.service.AdminCatalogueMediaService.Document> documents =
                control(picker, "#documentComboBox", ComboBox.class);
        documents.getSelectionModel().select(documents.getItems().stream()
                .filter(value -> value.documentId().equals(choice.documentId())).findFirst().orElseThrow());
        ListView<ua.passporttrainer.service.AdminCatalogueMediaService.ImageCandidate> images =
                control(picker, "#imageList", ListView.class);
        assertNull(control(picker, "#previewImageView", ImageView.class).getImage());
        if (keyboard) {
            images.applyCss();
            images.layout();
            images.requestFocus();
            images.fireEvent(new KeyEvent(KeyEvent.KEY_PRESSED, "", "", KeyCode.HOME, false, false, false, false));
            images.fireEvent(new KeyEvent(KeyEvent.KEY_RELEASED, "", "", KeyCode.HOME, false, false, false, false));
            assertEquals(0, images.getSelectionModel().getSelectedIndex());
        } else {
            images.getSelectionModel().select(0);
        }
    }

    private static void assertSafeCataloguePickerLabels(Parent picker, CatalogueChoice choice) {
        for (var node : picker.lookupAll(".label")) {
            String text = ((Label) node).getText();
            assertFalse(text.toLowerCase(java.util.Locale.ROOT).contains("звичайний паспорт"));
            assertFalse(text.contains("ORDINARY_PASSPORT"));
            assertFalse(text.contains(choice.documentId()) || text.contains(choice.image().id()));
            assertFalse(text.contains(choice.image().relativePath()) || text.contains("/home/") || text.contains("C:\\"));
        }
    }

    @Test
    void responsivePrimaryImageAndKeyboardSelectionSurviveDesktopResize() throws Exception {
        Path database = temporaryDirectory.resolve("responsive-primary.sqlite");
        CatalogueTestSupport.importCatalogue(database);
        var catalogue = CatalogueApplicationContext.openReadOnly(database);
        var coordinator = sessionCoordinator(catalogue);
        AtomicReference<TrainingUi> ui = new AtomicReference<>();
        AtomicReference<Parent> root = new AtomicReference<>();
        try {
            onFxThread(() -> {
                ui.set(openTrainingConfiguration(catalogue, coordinator,
                        new FileSystemPassportImageLocator(Path.of("Зразки паспортних документів")),
                        ignored -> true));
                configureQuestionType(ui.get().configurationRoot(), QuizQuestionType.PASSPORT_TO_COUNTRY, 1);
                control(ui.get().configurationRoot(), "#startTrainingButton", Button.class).fire();
                root.set(ui.get().stage().getScene().getRoot());
                selectQuestionOption(root.get(), coordinator.currentQuestion().correctAnswerId());
            });
            awaitFxCondition(() -> !control(root.get(), "#submitButton", Button.class).isDisabled());
            onFxThread(() -> {
                var session = coordinator.session().orElseThrow();
                var descriptor = coordinator.executionDescriptor().orElseThrow();
                ToggleButton selected = questionOptions(root.get()).stream()
                        .filter(ToggleButton::isSelected).findFirst().orElseThrow();
                ImageView image = control(root.get(), "#subjectImageView", ImageView.class);
                double smallFont = 0;
                for (int[] size : List.of(new int[]{1366, 768}, new int[]{1920, 1080},
                        new int[]{2560, 1440})) {
                    layoutAt(root.get(), size[0], size[1]);
                    assertDocumentFits(image, control(root.get(), "#subjectImagePane", StackPane.class));
                    assertPrimaryGrowth(image);
                    assertActionsReachable(root.get(), size[0], size[1]);
                    double font = control(root.get(), "#promptLabel", Label.class).getFont().getSize();
                    assertTrue(font >= 22 && font <= 36);
                    if (smallFont != 0) assertTrue(font > smallFont);
                    smallFont = font;
                    assertTrue(selected.isSelected());
                    assertEquals(session, coordinator.session().orElseThrow());
                    assertEquals(descriptor, coordinator.executionDescriptor().orElseThrow());
                }
                selected.requestFocus();
                selected.fireEvent(new KeyEvent(KeyEvent.KEY_PRESSED, " ", " ", KeyCode.SPACE,
                        false, false, false, false));
                selected.fireEvent(new KeyEvent(KeyEvent.KEY_RELEASED, " ", " ", KeyCode.SPACE,
                        false, false, false, false));
                assertFalse(selected.isSelected());
                selected.fireEvent(new KeyEvent(KeyEvent.KEY_PRESSED, " ", " ", KeyCode.SPACE,
                        false, false, false, false));
                selected.fireEvent(new KeyEvent(KeyEvent.KEY_RELEASED, " ", " ", KeyCode.SPACE,
                        false, false, false, false));
                assertTrue(selected.isSelected());
                control(root.get(), "#inspectImageButton", Button.class).fire();
                Stage inspection = inspectionFor(ui.get().stage());
                assertSame(image.getImage(), ((ImageView) inspection.getScene().getRoot()
                        .lookupAll(".document-primary").stream().map(StackPane.class::cast)
                        .findFirst().orElseThrow().getChildren().getFirst()).getImage());
                dismissInspection(inspection);
                assertTrue(selected.isSelected());
                assertEquals(session, coordinator.session().orElseThrow());
                control(root.get(), "#submitButton", Button.class).fire();
                assertEquals(1, coordinator.session().orElseThrow().answers().size());
                control(root.get(), "#nextButton", Button.class).fire();
                assertEquals(QuizSessionLifecycle.COMPLETED, coordinator.lifecycle().orElseThrow());
            });
        } finally {
            if (ui.get() != null) onFxThread(ui.get().stage()::close);
        }
    }

    @Test
    void responsiveImageAnswersReflowWithoutLosingSelectionOrLeakingLabels() throws Exception {
        Path database = temporaryDirectory.resolve("responsive-cards.sqlite");
        CatalogueTestSupport.importCatalogue(database);
        var catalogue = CatalogueApplicationContext.openReadOnly(database);
        var coordinator = sessionCoordinator(catalogue);
        AtomicReference<TrainingUi> ui = new AtomicReference<>();
        AtomicReference<Parent> root = new AtomicReference<>();
        try {
            onFxThread(() -> {
                ui.set(openTrainingConfiguration(catalogue, coordinator,
                        new FileSystemPassportImageLocator(Path.of("Зразки паспортних документів")),
                        ignored -> true));
                configureQuestionType(ui.get().configurationRoot(), QuizQuestionType.COUNTRY_TO_PASSPORT, 1);
                control(ui.get().configurationRoot(), "#startTrainingButton", Button.class).fire();
                root.set(ui.get().stage().getScene().getRoot());
                selectQuestionOption(root.get(), coordinator.currentQuestion().correctAnswerId());
            });
            awaitFxCondition(() -> !control(root.get(), "#submitButton", Button.class).isDisabled());
            onFxThread(() -> {
                var session = coordinator.session().orElseThrow();
                var options = questionOptions(root.get());
                var selected = options.stream().filter(ToggleButton::isSelected).findFirst().orElseThrow();
                GridPane grid = control(root.get(), "#imageOptionsGrid", GridPane.class);
                for (int[] size : List.of(new int[]{1366, 768}, new int[]{1920, 1080},
                        new int[]{2560, 1440})) {
                    layoutAt(root.get(), size[0], size[1]);
                    assertEquals(2, grid.getColumnConstraints().size());
                    assertEquals(java.util.Set.of("0:0", "1:0", "0:1", "1:1"),
                            grid.getChildren().stream().map(node -> GridPane.getColumnIndex(node)
                                    + ":" + GridPane.getRowIndex(node)).collect(java.util.stream.Collectors.toSet()));
                    for (var node : root.get().lookupAll(".question-option-image")) {
                        StackPane viewport = (StackPane) node;
                        ImageView image = (ImageView) viewport.getChildren().getFirst();
                        assertDocumentFits(image, viewport);
                        assertTrue(image.getFitHeight() >= 240);
                        assertFalse(image.getAccessibleText().contains(
                                control(root.get(), "#subjectTextLabel", Label.class).getText()));
                    }
                    assertActionsReachable(root.get(), size[0], size[1]);
                }
                layoutAt(root.get(), 1920, 1080);
                var viewport = control(root.get(), "#questionScroll", ScrollPane.class).lookup(".viewport");
                assertTrue(grid.localToScene(grid.getLayoutBounds()).getMaxY()
                        <= viewport.localToScene(viewport.getLayoutBounds()).getMaxY() + 1,
                        "The desktop image grid must fit without cropping the bottom row");
                layoutAt(root.get(), 800, 680);
                assertEquals(1, grid.getColumnConstraints().size());
                assertTrue(grid.getHeight() > control(root.get(), "#questionScroll", ScrollPane.class)
                        .getViewportBounds().getHeight());
                assertTrue(selected.isSelected());
                assertTrue(selected.lookupAll(".option-marker").stream().map(Label.class::cast)
                        .anyMatch(label -> label.getText().contains("✓")));
                Button inspect = (Button) selected.lookup(".image-inspection-button");
                inspect.fire();
                dismissInspection(inspectionFor(ui.get().stage()));
                assertTrue(selected.isSelected());
                assertEquals(session, coordinator.session().orElseThrow());
                assertActionsReachable(root.get(), 800, 680);
            });
        } finally {
            if (ui.get() != null) onFxThread(ui.get().stage()::close);
        }
    }

    @Test
    void authoredMixedImagesAndLongTextResizeAndInspectionPreserveDeadlineAndSingleResult() throws Exception {
        Path directory = temporaryDirectory.resolve("responsive-authored");
        var application = AuthoredRuntimeTestSupport.open(directory);
        var media = application.adminMediaService().importImage(
                AuthoredRuntimeTestSupport.image(directory.resolve("source.png")));
        String prompt = "Проаналізуйте наведене зображення та оберіть відповідь з урахуванням усіх ознак. ".repeat(8);
        String answer = "Опис відповіді містить повне пояснення видимих ознак документа без прихованих підказок. ".repeat(4);
        var question = application.adminQuestionService().createDraftQuestion(new QuestionVersionInput(
                AuthoredQuestionType.IMAGE_BASED, prompt, Optional.empty(), Optional.of("Hidden explanation"),
                Optional.empty(), List.of(
                        new QuestionOption("a", 0, answer + " A", true, Optional.of(media.mediaId())),
                        new QuestionOption("b", 1, answer + " B", false, Optional.empty()),
                        new QuestionOption("c", 2, answer + " C", false, Optional.of(media.mediaId())),
                        new QuestionOption("d", 3, answer + " D", false, Optional.empty())),
                Optional.of(media.mediaId()), QuestionApplicability.globalNeutral()));
        application.adminQuestionService().activateQuestion(question.questionId());
        var version = application.adminQuestionService().listQuestionVersions(question.questionId()).getFirst();
        var publication = publishExamination(application, List.of(version),
                Optional.of(Duration.ofSeconds(5)), OptionalInt.of(100));
        application.currentUserSession().logout();
        var clock = new MutableClock(Instant.parse("2030-01-01T00:00:00Z"));
        ExaminationUi ui = openExaminationUi(directory, application, clock);
        AtomicReference<QuestionController> controller = new AtomicReference<>();
        AtomicReference<Parent> root = new AtomicReference<>();
        try {
            onFxThread(() -> {
                Parent entry = ui.stage().getScene().getRoot();
                control(entry, "#authoredSourceButton", RadioButton.class).fire();
                control(entry, "#publishedAssessmentList", ListView.class).getSelectionModel().select(0);
                control(entry, "#startExaminationButton", Button.class).fire();
                ui.navigation().replace(View.QUESTION, QuestionController.class, controller::set);
                root.set(ui.stage().getScene().getRoot());
                selectQuestionOption(root.get(), ui.coordinator().currentQuestion().correctAnswerId());
            });
            awaitFxCondition(() -> !control(root.get(), "#submitButton", Button.class).isDisabled());
            onFxThread(() -> {
                var session = ui.coordinator().session().orElseThrow();
                var descriptor = ui.coordinator().executionDescriptor().orElseThrow();
                var deadline = ui.coordinator().deadline().orElseThrow();
                ToggleButton selected = questionOptions(root.get()).stream()
                        .filter(ToggleButton::isSelected).findFirst().orElseThrow();
                for (int[] size : List.of(new int[]{1920, 1080}, new int[]{1366, 768},
                        new int[]{2560, 1440}, new int[]{800, 680})) {
                    layoutAt(root.get(), size[0], size[1]);
                    Label promptLabel = control(root.get(), "#promptLabel", Label.class);
                    assertTrue(promptLabel.isWrapText());
                    assertTrue(promptLabel.getHeight() > promptLabel.getFont().getSize() * 2);
                    assertFalse(promptLabel.isNeedsLayout());
                    assertEquals(2, root.get().lookupAll(".question-option-image").size());
                    for (var label : root.get().lookupAll(".answer-text")) {
                        Label caption = (Label) label;
                        assertTrue(caption.isWrapText());
                        assertTrue(caption.getHeight() > caption.getFont().getSize() * 2,
                                () -> "Wrapped answer viewport " + caption.getWidth() + "×" + caption.getHeight()
                                        + " at " + size[0] + "×" + size[1]);
                    }
                    assertFalse(control(root.get(), "#feedbackLabel", Label.class).isVisible());
                    assertActionsReachable(root.get(), size[0], size[1]);
                    assertTrue(selected.isSelected());
                    assertEquals(session, ui.coordinator().session().orElseThrow());
                    assertEquals(descriptor, ui.coordinator().executionDescriptor().orElseThrow());
                    assertEquals(deadline, ui.coordinator().deadline().orElseThrow());
                }
                control(root.get(), "#inspectImageButton", Button.class).fire();
                Stage inspection = inspectionFor(ui.stage());
                clock.advance(Duration.ofSeconds(2));
                assertEquals(Duration.ofSeconds(3), ui.coordinator().remainingTime().orElseThrow());
                assertEquals(session, ui.coordinator().session().orElseThrow());
                assertTrue(selected.isSelected());
                clock.advance(Duration.ofSeconds(3));
                controller.get().refreshRemainingTime();
                assertFalse(inspection.isShowing());
                var completion = ui.coordinator().completion().orElseThrow();
                assertEquals(ua.passporttrainer.model.QuizCompletionReason.TIMED_OUT, completion.reason());
                var saved = application.resultRepository().findById(session.id()).orElseThrow();
                assertEquals(0, saved.correctAnswers());
                assertEquals(1, saved.totalQuestions());
                assertNull(saved.userId());
                assertEquals(ua.passporttrainer.model.AssessmentSource.AUTHORED, saved.assessmentSource());
                assertEquals(publication.versionId(), saved.assessmentProvenance().orElseThrow().versionId());
                controller.get().refreshRemainingTime();
                assertEquals(saved, application.resultRepository().findById(session.id()).orElseThrow());
            });
        } finally {
            onFxThread(ui.stage()::close);
        }
    }

    @Test
    void learningDocumentAndInspectionGrowWithoutChangingDocumentNavigation() throws Exception {
        Path database = temporaryDirectory.resolve("responsive-learning.sqlite");
        CatalogueTestSupport.importCatalogue(database);
        var catalogue = CatalogueApplicationContext.openReadOnly(database);
        var coordinator = sessionCoordinator(catalogue);
        var application = ApplicationDatabaseContext.open(temporaryDirectory.resolve("learning-application.sqlite"));
        AtomicReference<Stage> stage = new AtomicReference<>();
        AtomicReference<Parent> root = new AtomicReference<>();
        try {
            onFxThread(() -> {
                stage.set(new Stage());
                var navigation = new NavigationService(stage.get(), RESOURCES,
                        mapFactory(catalogue, application, coordinator, ignored -> true, false));
                navigation.show(View.LEARNING_BROWSER, LearningBrowserController.class,
                        controller -> controller.showEntity(
                                "entity:e5df33a6ff5428d861f6692b7451d534939580c1b0cfd7a2f012fa4f1360f3fb"));
                stage.get().show();
                root.set(stage.get().getScene().getRoot());
            });
            awaitFxCondition(() -> !control(root.get(), "#inspectImageButton", Button.class).isDisabled());
            onFxThread(() -> {
                ImageView image = control(root.get(), "#passportImageView", ImageView.class);
                String counter = control(root.get(), "#documentCounterLabel", Label.class).getText();
                for (int[] size : List.of(new int[]{1366, 768}, new int[]{1920, 1080},
                        new int[]{2560, 1440})) {
                    layoutAt(root.get(), size[0], size[1]);
                    assertDocumentFits(image, control(root.get(), "#imagePane", StackPane.class));
                    assertPrimaryGrowth(image);
                    Bounds next = control(root.get(), "#nextButton", Button.class)
                            .localToScene(control(root.get(), "#nextButton", Button.class).getLayoutBounds());
                    assertTrue(next.getMaxY() <= size[1]);
                }
                control(root.get(), "#inspectImageButton", Button.class).fire();
                dismissInspection(inspectionFor(stage.get()));
                assertEquals(counter, control(root.get(), "#documentCounterLabel", Label.class).getText());
                assertTrue(coordinator.session().isEmpty());
                control(root.get(), "#nextButton", Button.class).fire();
                assertNotEquals(counter, control(root.get(), "#documentCounterLabel", Label.class).getText());
            });
        } finally {
            if (stage.get() != null) onFxThread(stage.get()::close);
        }
    }

    private static void assertPrimaryGrowth(ImageView image) {
        assertTrue(image.getFitWidth() >= 420 && image.getFitHeight() >= 300);
        double oldScale = Math.min(380 / image.getImage().getWidth(), 210 / image.getImage().getHeight());
        double newScale = image.getBoundsInParent().getHeight() / image.getImage().getHeight();
        assertTrue(newScale > oldScale * 1.5);
    }

    private static void layoutAt(Parent root, double width, double height) {
        root.applyCss();
        ((Region) root).resize(width, height);
        root.layout();
        root.applyCss();
        root.layout();
    }

    private static void assertDocumentFits(ImageView image, StackPane viewport) {
        assertTrue(image.isPreserveRatio());
        assertEquals(image.getImage().getWidth() / image.getImage().getHeight(),
                image.getBoundsInParent().getWidth() / image.getBoundsInParent().getHeight(), 0.001);
        assertTrue(viewport.getLayoutBounds().contains(image.getBoundsInParent()));
    }

    private static void assertActionsReachable(Parent root, double width, double height) {
        for (String id : List.of("#submitButton", "#nextButton", "#backButton")) {
            Button action = control(root, id, Button.class);
            Bounds bounds = action.localToScene(action.getLayoutBounds());
            assertTrue(bounds.getMinX() >= 0 && bounds.getMaxX() <= width);
            assertTrue(bounds.getMinY() >= 0 && bounds.getMaxY() <= height);
            assertTrue(action.getHeight() >= 44);
        }
    }

    private static Stage inspectionFor(Stage owner) {
        return Window.getWindows().stream().filter(Stage.class::isInstance).map(Stage.class::cast)
                .filter(window -> window != owner && window.getOwner() == owner && window.isShowing())
                .findFirst().orElseThrow();
    }

    private static void dismissInspection(Stage inspection) {
        inspection.getScene().getRoot().fireEvent(new KeyEvent(KeyEvent.KEY_PRESSED, "", "", KeyCode.ESCAPE,
                false, false, false, false));
        assertFalse(inspection.isShowing());
    }

    @Test
    void worldEntryShowsPublishedEuropeScopeWithoutChangingTimedAttemptOrReturnContext() throws Exception {
        Path database = temporaryDirectory.resolve("map-timed.sqlite");
        CatalogueTestSupport.importCatalogue(database);
        var catalogue = CatalogueApplicationContext.openReadOnly(database);
        var application = ApplicationDatabaseContext.open(temporaryDirectory.resolve("map-timed-app.sqlite"));
        loginAdministrator(application, "map-timed-author");
        var question = application.adminQuestionService().createDraftQuestion(new QuestionVersionInput(
                AuthoredQuestionType.THEORETICAL, "Timed neutral question", Optional.empty(),
                Optional.empty(), Optional.empty(), List.of(
                        new QuestionOption("timed-correct", 0, "Correct", true, Optional.empty()),
                        new QuestionOption("timed-wrong", 1, "Wrong", false, Optional.empty())),
                Optional.empty(), QuestionApplicability.globalNeutral()));
        application.adminQuestionService().activateQuestion(question.questionId());
        var version = application.adminQuestionService().listQuestionVersions(question.questionId()).getFirst();
        var service = application.adminAssessmentService();
        String assessmentId = service.createDraftAssessment("Europe timed", Optional.empty()).assessment().assessmentId();
        service.configureGeographicScope(assessmentId, GeographicScope.continent(ContinentCode.EUROPE));
        service.selectQuestion(assessmentId, version.versionId());
        service.configurePolicies(assessmentId, AssessmentOrderingPolicy.FIXED, false,
                Optional.of(Duration.ofSeconds(5)), OptionalInt.of(100));
        var publication = service.publish(assessmentId);
        application.currentUserSession().logout();
        var generated = new GeneratedQuestionSetProvider(catalogue.quizGenerationService());
        var authored = new AuthoredQuestionSetProvider(application.publishedAssessmentQueryService(),
                application.mediaRepository(), application.managedMediaResolver(),
                new FileSystemPassportImageLocator(Path.of("Зразки паспортних документів")));
        Instant start = Instant.parse("2026-10-10T10:00:00Z");
        var clock = new MutableClock(start);
        var coordinator = new QuizSessionCoordinator(new RoutingQuestionSetProvider(generated, authored,
                new ua.passporttrainer.service.HybridQuestionSetProvider(
                        application.publishedAssessmentQueryService(), authored, generated)),
                new QuizSessionLifecycleService(clock), () -> QuizSessionCoordinator.ANONYMOUS_USER_ID,
                () -> 1L, () -> 100L);
        onFxThread(() -> {
            Stage stage = new Stage();
            try {
                var navigation = new NavigationService(stage, RESOURCES,
                        mapFactory(catalogue, application, coordinator, ignored -> false, false));
                navigation.show(View.START);
                stage.show();
                control(stage.getScene().getRoot(), "#examinationButton", Button.class).fire();
                Parent confirmation = stage.getScene().getRoot();
                control(confirmation, "#authoredSourceButton", RadioButton.class).fire();
                control(confirmation, "#publishedAssessmentList", ListView.class).getSelectionModel().selectFirst();
                control(confirmation, "#startExaminationButton", Button.class).fire();
                Parent first = stage.getScene().getRoot();
                assertEquals("Європа", control(first, "#scopeContextLabel", Label.class).getText());
                assertEquals(start.plusSeconds(5), coordinator.deadline().orElseThrow());
                control(first, "#backButton", Button.class).fire();
                assertSame(first, stage.getScene().getRoot());
                clock.advance(Duration.ofSeconds(2));
                AtomicReference<QuestionController> restoredController = new AtomicReference<>();
                navigation.replace(View.QUESTION, QuestionController.class, controller -> {
                    controller.showScope(GeographicScope.world());
                    restoredController.set(controller);
                });
                assertEquals(start.plusSeconds(5), coordinator.deadline().orElseThrow());
                assertEquals(Duration.ofSeconds(3), coordinator.remainingTime().orElseThrow());
                clock.advance(Duration.ofSeconds(3));
                restoredController.get().refreshRemainingTime();
                Parent result = stage.getScene().getRoot();
                assertEquals("Європа", control(result, "#scopeContextLabel", Label.class).getText());
                assertTrue(control(result, "#timeoutLabel", Label.class).isVisible());
                var saved = application.resultRepository().findById(coordinator.session().orElseThrow().id()).orElseThrow();
                assertNull(saved.userId());
                assertEquals(publication.versionId(), saved.assessmentProvenance().orElseThrow().versionId());
                control(result, "#mainMenuButton", Button.class).fire();
                assertTrue(control(stage.getScene().getRoot(), "#scopeWORLD", ToggleButton.class).isSelected());
            } finally {
                stage.close();
            }
        });
    }

    @Test
    void examinationPublicationPickerRespectsMapScopeWithoutReinterpretingSnapshots() throws Exception {
        Path database = temporaryDirectory.resolve("map-publications.sqlite");
        CatalogueTestSupport.importCatalogue(database);
        var catalogue = CatalogueApplicationContext.openReadOnly(database);
        var generated = new GeneratedQuestionSetProvider(catalogue.quizGenerationService());
        var application = ApplicationDatabaseContext.open(
                temporaryDirectory.resolve("map-publications-app.sqlite"), temporaryDirectory.resolve("media"),
                ua.passporttrainer.service.GeneratedComponentPreflight.using(generated));
        loginAdministrator(application, "scope-publisher");
        var question = application.adminQuestionService().createDraftQuestion(new QuestionVersionInput(
                AuthoredQuestionType.THEORETICAL, "Geography-independent question", Optional.empty(),
                Optional.empty(), Optional.empty(), List.of(
                        new QuestionOption("scope-correct", 0, "Correct", true, Optional.empty()),
                        new QuestionOption("scope-wrong", 1, "Wrong", false, Optional.empty())),
                Optional.empty(), QuestionApplicability.globalNeutral()));
        application.adminQuestionService().activateQuestion(question.questionId());
        var version = application.adminQuestionService().listQuestionVersions(question.questionId()).getFirst();
        var world = publishScopedExamination(application, version, GeographicScope.world(), false);
        var europe = publishScopedExamination(application, version, GeographicScope.continent(ContinentCode.EUROPE), false);
        var hybrid = publishScopedExamination(application, version, GeographicScope.continent(ContinentCode.EUROPE), true);
        var asia = publishScopedExamination(application, version, GeographicScope.continent(ContinentCode.ASIA), false);
        application.currentUserSession().logout();
        onFxThread(() -> {
            Stage stage = new Stage();
            try {
                var navigation = new NavigationService(stage, RESOURCES, mapFactory(
                        catalogue, application, sessionCoordinator(catalogue), ignored -> true, false));
                navigation.show(View.START);
                stage.show();
                Parent home = stage.getScene().getRoot();
                control(home, "#examinationButton", Button.class).fire();
                var worldwide = control(stage.getScene().getRoot(), "#publishedAssessmentList", ListView.class);
                assertEquals(java.util.Set.of(world, europe, hybrid, asia), java.util.Set.copyOf(worldwide.getItems()));
                navigation.goBack();
                control(home, "#scopeEUROPE", ToggleButton.class).fire();
                control(home, "#examinationButton", Button.class).fire();
                var regional = control(stage.getScene().getRoot(), "#publishedAssessmentList", ListView.class);
                assertEquals(java.util.Set.of(europe, hybrid), java.util.Set.copyOf(regional.getItems()));
                navigation.goBack();
                control(home, "#scopeASIA", ToggleButton.class).fire();
                assertFalse(control(home, "#examinationButton", Button.class).isDisabled());
                control(home, "#examinationButton", Button.class).fire();
                var asian = control(stage.getScene().getRoot(), "#publishedAssessmentList", ListView.class);
                assertEquals(List.of(asia), asian.getItems());
            } finally {
                stage.close();
            }
        });
    }

    private static AssessmentVersion publishScopedExamination(ApplicationDatabaseContext application,
            QuestionVersion question, GeographicScope scope, boolean hybrid) {
        var service = application.adminAssessmentService();
        String id = service.createDraftAssessment("Scoped " + scope + " " + hybrid, Optional.empty())
                .assessment().assessmentId();
        service.configureGeographicScope(id, scope);
        service.selectQuestion(id, question.versionId());
        if (hybrid) service.configureGeneratedComponent(id,
                Optional.of(ua.passporttrainer.model.GeneratedComponentDefinition.global(3)));
        return service.publish(id);
    }

    @Test
    void terminologyAppearsInScopedLearningAndHeldCatalogueWithoutChangingEligibility() throws Exception {
        Path database = temporaryDirectory.resolve("terminology-catalogue.sqlite");
        CatalogueTestSupport.importCatalogue(database);
        var catalogue = CatalogueApplicationContext.openReadOnly(database);
        var application = ApplicationDatabaseContext.open(temporaryDirectory.resolve("terminology-application.sqlite"));
        var coordinator = sessionCoordinator(catalogue);
        var registry = TerminologyRegistry.defaultRegistry();
        String germany = registry.entry("document:f6f01072f636f0332fa3e961485878f4d51f11722e40cfc1f335b78cd77023e5")
                .orElseThrow().entityId();
        AtomicReference<Stage> stage = new AtomicReference<>();
        AtomicReference<NavigationService> navigation = new AtomicReference<>();
        AtomicReference<Parent> home = new AtomicReference<>();
        AtomicReference<Parent> selection = new AtomicReference<>();
        try {
            onFxThread(() -> {
                stage.set(new Stage());
                navigation.set(new NavigationService(stage.get(), RESOURCES,
                        mapFactory(catalogue, application, coordinator, ignored -> true, false)));
                navigation.get().show(View.START);
                stage.get().setWidth(1366);
                stage.get().setHeight(768);
                stage.get().show();
                home.set(stage.get().getScene().getRoot());
            });
            for (String scopeId : List.of("#scopeWORLD", "#scopeEUROPE")) {
                onFxThread(() -> {
                    control(home.get(), scopeId, ToggleButton.class).fire();
                    control(home.get(), "#learningButton", Button.class).fire();
                    selection.set(stage.get().getScene().getRoot());
                    Label prado = control(selection.get(), "#pradoExplanationLabel", Label.class);
                    assertTrue(prado.isVisible() && prado.isWrapText());
                    assertTrue(prado.getText().contains("категорія A") && prado.getText().contains("тип O"));
                    assertTrue(prado.getText().contains("не офіційна назва"));
                    assertTrue(prado.getTooltip().getText().contains("consilium.europa.eu/prado/"));
                    var entities = control(selection.get(), "#entityList", ListView.class);
                    int index = java.util.stream.IntStream.range(0, entities.getItems().size())
                            .filter(i -> ((LearningEntityPresentation) entities.getItems().get(i)).entityId().equals(germany))
                            .findFirst().orElseThrow();
                    entities.getSelectionModel().select(index);
                    control(selection.get(), "#openButton", Button.class).fire();
                });
                awaitFxCondition(() -> {
                    Image image = control(stage.get().getScene().getRoot(), "#passportImageView", ImageView.class).getImage();
                    return image != null && (image.isError() || image.getProgress() >= 1);
                });
                onFxThread(() -> {
                    Parent browser = stage.get().getScene().getRoot();
                    for (int width : new int[] {1366, 1920}) {
                        layoutAt(browser, width, width == 1366 ? 768 : 1080);
                        Label name = control(browser, "#documentTypeLabel", Label.class);
                        Label detail = control(browser, "#documentTitleLabel", Label.class);
                        assertTrue(name.getText().contains("Німеччини"));
                        assertNotNull(name.getTooltip());
                        assertTrue(name.getTooltip().getText().contains("gesetze-im-internet.de"));
                        assertTrue(detail.getText().contains("Контрольований переклад"));
                        assertFalse((name.getText() + detail.getText()).contains("DIPLOMATIC_PASSPORT"));
                        assertTrue(detail.getHeight() >= detail.prefHeight(detail.getWidth()) - 1);
                        assertReadableMetadata(browser, detail);
                        assertFalse(control(browser, "#passportImageView", ImageView.class).getImage().isError());
                    }
                    control(browser, "#backButton", Button.class).fire();
                    control(selection.get(), "#backButton", Button.class).fire();
                    assertSame(home.get(), stage.get().getScene().getRoot());
                    assertTrue(control(home.get(), scopeId, ToggleButton.class).isSelected());
                });
            }
            for (String held : List.of(
                    "document:7c41b42d164fa51900f94a1c912e474cc530311a3ca2bf800f43092cab83af7e",
                    "document:e09ca51c7a1f04fdc17c0cf72b0435f5561e7986c33d1988345362acfd23b6ee")) {
                var entry = registry.entry(held).orElseThrow();
                assertTrue(catalogue.learningService().findEligibleDocuments(entry.entityId()).stream()
                        .noneMatch(document -> document.documentId().equals(held)));
                onFxThread(() -> {
                    navigation.get().show(View.PASSPORTS, PassportListController.class,
                            controller -> controller.showCountry(entry.entityId()));
                    Parent list = stage.get().getScene().getRoot();
                    var documents = control(list, "#documentList", ListView.class);
                    int index = java.util.stream.IntStream.range(0, documents.getItems().size())
                            .filter(i -> ((PassportDocument) documents.getItems().get(i)).id().equals(held))
                            .findFirst().orElseThrow();
                    documents.getSelectionModel().select(index);
                    control(list, "#openButton", Button.class).fire();
                    Parent details = stage.get().getScene().getRoot();
                    layoutAt(details, 1366, 768);
                    assertEquals(entry.ukrainianName(), control(details, "#headingLabel", Label.class).getText());
                    String metadata = control(details, "#metadataLabel", Label.class).getText();
                    if (entry.historicalStatus() == TerminologyRegistry.HistoricalStatus.HISTORICAL_MODEL) {
                        assertTrue(metadata.contains("1996"));
                        assertTrue(metadata.contains("чинність не встановлена"));
                        assertFalse(metadata.contains("недійсний"));
                    } else {
                        assertTrue(metadata.contains("Passport Card"));
                        assertTrue(metadata.contains("Розбіжність"));
                        assertEquals(ua.passporttrainer.model.DocumentType.NATIONAL_ID,
                                catalogue.passportService().findById(held).orElseThrow().documentType());
                    }
                    assertFalse(metadata.contains(held));
                    assertTrue(coordinator.session().isEmpty());
                });
            }
        } finally {
            if (stage.get() != null) onFxThread(stage.get()::close);
        }
    }

    @Test
    void fullCatalogueLearningScopesRolesCopiesHistoryAndNavigationRemainSeparateFromScoredModes() throws Exception {
        Path database = temporaryDirectory.resolve("full-learning.sqlite");
        CatalogueTestSupport.importCatalogue(database);
        var catalogue = CatalogueApplicationContext.openReadOnly(database);
        var application = ApplicationDatabaseContext.open(temporaryDirectory.resolve("full-learning-app.sqlite"));
        char[] password = "Learning fixture pass9".toCharArray();
        application.userAccountService().createInitialAdministrator("learning-admin", "Learning administrator", password, password);
        application.userAccountService().createOrdinaryAccount("learning-user", "Learning user", password, password);
        var coordinator = sessionCoordinator(catalogue);
        var presentation = new ua.passporttrainer.presentation.LearningCataloguePresentation(RESOURCES,
                new ua.passporttrainer.presentation.DocumentTerminologyPresentation(TerminologyRegistry.defaultRegistry(), RESOURCES));
        var allImages = catalogue.learningService().findImages(GeographicScope.world());
        assertEquals(521, allImages.size());
        AtomicReference<Stage> stage = new AtomicReference<>();
        AtomicReference<Parent> home = new AtomicReference<>();
        AtomicReference<Parent> selection = new AtomicReference<>();
        AtomicReference<Parent> browser = new AtomicReference<>();
        try {
            for (String role : List.of("anonymous", "learning-user", "learning-admin")) {
                onFxThread(() -> {
                    stage.set(new Stage());
                    var navigation = new NavigationService(stage.get(), RESOURCES,
                            mapFactory(catalogue, application, coordinator, ignored -> true, false));
                    navigation.show(View.LOGIN);
                    stage.get().setWidth(1366);
                    stage.get().setHeight(768);
                    stage.get().show();
                    Parent login = stage.get().getScene().getRoot();
                    if (role.equals("anonymous")) control(login, "#anonymousButton", Button.class).fire();
                    else {
                        control(login, "#usernameField", TextField.class).setText(role);
                        control(login, "#passwordField", PasswordField.class).setText(new String(password));
                        control(login, "#loginButton", Button.class).fire();
                    }
                    home.set(stage.get().getScene().getRoot());
                    assertTrue(control(home.get(), "#scopeWORLD", ToggleButton.class).isSelected());
                    assertTrue(control(home.get(), "#countsLabel", Label.class).getText().contains("521"));
                    assertTrue(control(home.get(), "#countsLabel", Label.class).getText().contains("27"));
                });
                for (var scope : List.of(GeographicScope.world(), GeographicScope.continent(ContinentCode.EUROPE),
                        GeographicScope.continent(ContinentCode.ASIA), GeographicScope.continent(ContinentCode.AFRICA),
                        GeographicScope.continent(ContinentCode.NORTH_AMERICA),
                        GeographicScope.continent(ContinentCode.SOUTH_AMERICA), GeographicScope.continent(ContinentCode.OCEANIA))) {
                    var images = catalogue.learningService().findImages(scope);
                    List<ua.passporttrainer.presentation.LearningDocumentPresentation> targets = new ArrayList<>();
                    targets.add(images.getFirst());
                    if (scope instanceof GeographicScope.World && role.equals("anonymous")) {
                        targets.add(allImages.stream().filter(image -> !image.verified() && !image.copy()).findFirst().orElseThrow());
                        targets.add(allImages.stream().filter(image -> image.copy()).findFirst().orElseThrow());
                        targets.add(allImages.stream().filter(image -> presentation.label(image).historical()).findFirst().orElseThrow());
                        targets.add(allImages.stream().filter(image -> image.geographyStatusKey().endsWith("UNRESOLVED")).findFirst().orElseThrow());
                        targets.add(allImages.stream().filter(image -> image.geographyStatusKey().endsWith("WORLD_ONLY")).findFirst().orElseThrow());
                    }
                    for (var target : targets) {
                        onFxThread(() -> {
                            String scopeId = scope.continentCode().map(Enum::name).orElse("WORLD");
                            control(home.get(), "#scope" + scopeId, ToggleButton.class).fire();
                            assertFalse(control(home.get(), "#learningButton", Button.class).isDisabled());
                            assertEquals(scope instanceof GeographicScope.World
                                            || scope.continentCode().orElseThrow() == ContinentCode.EUROPE
                                            || scope.continentCode().orElseThrow() == ContinentCode.ASIA,
                                    !control(home.get(), "#trainingButton", Button.class).isDisabled());
                            assertEquals(scope instanceof GeographicScope.World || scope.continentCode().orElseThrow() == ContinentCode.EUROPE,
                                    !control(home.get(), "#examinationButton", Button.class).isDisabled());
                            control(home.get(), "#learningButton", Button.class).fire();
                            selection.set(stage.get().getScene().getRoot());
                            ListView<?> entities = control(selection.get(), "#entityList", ListView.class);
                            assertEquals(images.size(), entities.getItems().stream().map(LearningEntityPresentation.class::cast)
                                    .mapToInt(LearningEntityPresentation::documentCount).sum());
                            control(selection.get(), "#issuerFilter", TextField.class).setText(target.entityId());
                            assertEquals(1, entities.getItems().size());
                            control(selection.get(), "#openButton", Button.class).fire();
                            browser.set(stage.get().getScene().getRoot());
                            var gallery = control(browser.get(), "#imageGallery", ListView.class);
                            assertEquals(catalogue.learningService().findDocuments(target.entityId(), scope).size(), gallery.getItems().size());
                            control(browser.get(), "#imageFilter", TextField.class).setText(target.imageId());
                            assertEquals(1, gallery.getItems().size());
                            assertEquals(target.imageId(),
                                    ((ua.passporttrainer.presentation.LearningDocumentPresentation) gallery.getItems().getFirst()).imageId());
                            assertEquals(presentation.status(target), control(browser.get(), "#statusLabel", Label.class).getText());
                            assertEquals(presentation.label(target).name(), control(browser.get(), "#documentTypeLabel", Label.class).getText());
                            assertTrue(control(browser.get(), "#identityLabel", Label.class).getText().contains(target.imageId()));
                            if (target.copy()) assertTrue(control(browser.get(), "#identityLabel", Label.class).getText().contains(target.canonicalImageId()));
                            if (presentation.label(target).historical())
                                assertTrue(control(browser.get(), "#documentTitleLabel", Label.class).getText().contains("чинність не встановлена"));
                        });
                        awaitFxCondition(() -> !control(browser.get(), "#inspectImageButton", Button.class).isDisabled());
                        onFxThread(() -> {
                            for (int[] size : List.of(new int[]{1366, 768}, new int[]{1920, 1080})) {
                                layoutAt(browser.get(), size[0], size[1]);
                                ImageView image = control(browser.get(), "#passportImageView", ImageView.class);
                                assertFalse(image.getImage().isError());
                                assertDocumentFits(image, control(browser.get(), "#imagePane", StackPane.class));
                                for (String id : List.of("#backButton", "#nextButton", "#previousButton", "#inspectImageButton", "#retryImageButton")) {
                                    Button button = control(browser.get(), id, Button.class);
                                    Bounds bounds = button.localToScene(button.getLayoutBounds());
                                    assertTrue(bounds.getMinX() >= 0 && bounds.getMaxX() <= size[0]);
                                    assertTrue(bounds.getMinY() >= 0 && bounds.getMaxY() <= size[1]);
                                }
                                ScrollPane metadata = control(browser.get(), "#learningHeaderScroll", ScrollPane.class);
                                metadata.setVvalue(1);
                                Label identity = control(browser.get(), "#identityLabel", Label.class);
                                assertTrue(identity.getHeight() >= identity.prefHeight(identity.getWidth()) - 1,
                                        "Registered identity and copy association must wrap, not clip");
                                metadata.setVvalue(0);
                                if (role.equals("anonymous") && scope instanceof GeographicScope.World && presentation.label(target).historical())
                                    saveLearningSnapshot(browser.get(), size[0], size[1]);
                            }
                            control(browser.get(), "#inspectImageButton", Button.class).fire();
                            dismissInspection(inspectionFor(stage.get()));
                            control(browser.get(), "#imageFilter", TextField.class).clear();
                            var gallery = control(browser.get(), "#imageGallery", ListView.class);
                            if (gallery.getItems().size() > 1) {
                                gallery.getSelectionModel().selectFirst();
                                Object first = gallery.getSelectionModel().getSelectedItem();
                                control(browser.get(), "#nextButton", Button.class).fire();
                                assertNotEquals(first, gallery.getSelectionModel().getSelectedItem());
                                control(browser.get(), "#previousButton", Button.class).fire();
                                assertEquals(first, gallery.getSelectionModel().getSelectedItem());
                            }
                            control(browser.get(), "#backButton", Button.class).fire();
                            assertSame(selection.get(), stage.get().getScene().getRoot());
                            assertNull(control(browser.get(), "#passportImageView", ImageView.class).getImage(),
                                    "Navigation history must not retain decoded documents");
                            assertTrue(browser.get().lookupAll(".image-view").stream().filter(ImageView.class::isInstance)
                                    .map(ImageView.class::cast).allMatch(image -> image.getImage() == null));
                            assertEquals(target.entityId(), control(selection.get(), "#issuerFilter", TextField.class).getText());
                            control(selection.get(), "#backButton", Button.class).fire();
                            assertSame(home.get(), stage.get().getScene().getRoot());
                            String scopeId = scope.continentCode().map(Enum::name).orElse("WORLD");
                            assertTrue(control(home.get(), "#scope" + scopeId, ToggleButton.class).isSelected());
                            assertTrue(coordinator.session().isEmpty());
                        });
                    }
                }
                onFxThread(stage.get()::close);
            }
            System.out.println("FULL_LEARNING_FXML_SMOKE: anonymous/USER/ADMIN; WORLD + six continents; copies/history/unresolved; 1366x768/1920x1080 PASS");
        } finally {
            if (stage.get() != null) onFxThread(stage.get()::close);
        }
    }

    private static void saveLearningSnapshot(Parent root, int width, int height) {
        try {
            var snapshot = root.snapshot(null, null);
            int[] pixels = new int[(int) snapshot.getWidth() * (int) snapshot.getHeight()];
            snapshot.getPixelReader().getPixels(0, 0, (int) snapshot.getWidth(), (int) snapshot.getHeight(),
                    javafx.scene.image.PixelFormat.getIntArgbInstance(), pixels, 0, (int) snapshot.getWidth());
            BufferedImage image = new BufferedImage((int) snapshot.getWidth(), (int) snapshot.getHeight(), BufferedImage.TYPE_INT_ARGB);
            image.setRGB(0, 0, image.getWidth(), image.getHeight(), pixels, 0, image.getWidth());
            Path output = Path.of("target", "learning-smoke", "historical-" + width + "x" + height + ".png");
            Files.createDirectories(output.getParent());
            ImageIO.write(image, "png", output.toFile());
        } catch (Exception failure) {
            throw new AssertionError("Cannot capture Learning smoke surface", failure);
        }
    }

    @Test
    void mapAndKeyboardSelectScopesWithoutHoverChangingLearningContext() throws Exception {
        Path database = temporaryDirectory.resolve("map-learning.sqlite");
        CatalogueTestSupport.importCatalogue(database);
        var catalogue = CatalogueApplicationContext.openReadOnly(database);
        var application = ApplicationDatabaseContext.open(temporaryDirectory.resolve("map-application.sqlite"));
        onFxThread(() -> {
            Stage stage = new Stage();
            try {
                var navigation = new NavigationService(stage, RESOURCES, mapFactory(
                        catalogue, application, sessionCoordinator(catalogue), ignored -> true, false));
                navigation.show(View.START);
                stage.show();
                Parent home = stage.getScene().getRoot();
                assertTrue(control(home, "#scopeWORLD", ToggleButton.class).isSelected());
                control(home, "#scopeEUROPE", ToggleButton.class).fire();
                SVGPath cyprus = control(home, "#region-CYP", SVGPath.class);
                cyprus.fireEvent(mouseEvent(MouseEvent.MOUSE_ENTERED, MouseButton.NONE, 0));
                assertTrue(cyprus.getPseudoClassStates().contains(PseudoClass.getPseudoClass("hovered")));
                assertTrue(control(home, "#scopeEUROPE", ToggleButton.class).isSelected());
                cyprus.fireEvent(mouseEvent(MouseEvent.MOUSE_EXITED, MouseButton.NONE, 0));
                cyprus.fireEvent(mouseEvent(MouseEvent.MOUSE_CLICKED, MouseButton.PRIMARY, 1));
                assertTrue(control(home, "#scopeASIA", ToggleButton.class).isSelected());
                SVGPath ukraine = control(home, "#region-UKR", SVGPath.class);
                ukraine.fireEvent(new KeyEvent(KeyEvent.KEY_PRESSED, "", "", KeyCode.ENTER,
                        false, false, false, false));
                assertTrue(control(home, "#scopeEUROPE", ToggleButton.class).isSelected());
                control(home, "#region-ATA", SVGPath.class).fireEvent(
                        mouseEvent(MouseEvent.MOUSE_CLICKED, MouseButton.PRIMARY, 1));
                assertTrue(control(home, "#scopeEUROPE", ToggleButton.class).isSelected());
                for (ContinentCode code : ContinentCode.values()) {
                    ToggleButton selector = control(home, "#scope" + code.name(), ToggleButton.class);
                    selector.requestFocus();
                    selector.fireEvent(new KeyEvent(KeyEvent.KEY_PRESSED, " ", " ", KeyCode.SPACE,
                            false, false, false, false));
                    selector.fireEvent(new KeyEvent(KeyEvent.KEY_RELEASED, " ", " ", KeyCode.SPACE,
                            false, false, false, false));
                    assertTrue(selector.isSelected());
                    assertEquals(RESOURCES.getString("geography.continent." + code.name()),
                            control(home, "#scopeNameLabel", Label.class).getText());
                }
                control(home, "#scopeEUROPE", ToggleButton.class).fire();
                for (int width : new int[] {1366, 1920}) {
                    stage.setWidth(width);
                    stage.setHeight(width == 1366 ? 768 : 1080);
                    home.resize(width, width == 1366 ? 768 : 1080);
                    home.applyCss();
                    home.layout();
                    var map = control(home, "#mapHost", StackPane.class);
                    assertTrue(map.getWidth() > 600);
                    assertTrue(map.getHeight() > 400);
                    assertContained(home.localToScene(home.getLayoutBounds()),
                            map.localToScene(map.getLayoutBounds()), "primary map");
                }
                control(home, "#learningButton", Button.class).fire();
                Parent learning = stage.getScene().getRoot();
                ListView<?> entities = control(learning, "#entityList", ListView.class);
                assertEquals(catalogue.learningService().findImages(GeographicScope.continent(ContinentCode.EUROPE)).size(),
                        entities.getItems().stream().map(LearningEntityPresentation.class::cast)
                                .mapToInt(LearningEntityPresentation::documentCount).sum());
                assertTrue(entities.getItems().stream().map(LearningEntityPresentation.class::cast)
                        .allMatch(entity -> ua.passporttrainer.geography.GeographyRegistry.defaultRegistry()
                                .entry(entity.entityId()).orElseThrow().continent().orElseThrow() == ContinentCode.EUROPE));
                navigation.goBack();
                assertSame(home, stage.getScene().getRoot());
                assertTrue(control(home, "#scopeEUROPE", ToggleButton.class).isSelected());
            } finally {
                stage.close();
            }
        });
    }

    @Test
    void scopedGeneratedExaminationCompletesForUserAndReturnsToEurope() throws Exception {
        Path database = temporaryDirectory.resolve("map-examination.sqlite");
        CatalogueTestSupport.importCatalogue(database);
        var catalogue = CatalogueApplicationContext.openReadOnly(database);
        var application = ApplicationDatabaseContext.open(temporaryDirectory.resolve("map-exam-app.sqlite"));
        var user = application.userRepository().create(new NewUser("map-user", "Map User",
                "encoded-test-hash", UserRole.USER, Instant.EPOCH));
        application.currentUserSession().login(AuthenticatedUser.from(user));
        var coordinator = sessionCoordinator(catalogue, () -> user.id());
        AtomicReference<Stage> stageReference = new AtomicReference<>();
        AtomicReference<Parent> questionReference = new AtomicReference<>();
        try {
            onFxThread(() -> {
                Stage stage = new Stage();
                stageReference.set(stage);
                var navigation = new NavigationService(stage, RESOURCES,
                        mapFactory(catalogue, application, coordinator, ignored -> true, false));
                navigation.show(View.START);
                stage.show();
                Parent home = stage.getScene().getRoot();
                control(home, "#scopeEUROPE", ToggleButton.class).fire();
                assertFalse(control(home, "#questionBankButton", Button.class).isVisible());
                control(home, "#examinationButton", Button.class).fire();
                control(stage.getScene().getRoot(), "#startExaminationButton", Button.class).fire();
                Parent question = stage.getScene().getRoot();
                questionReference.set(question);
                assertEquals(GeographicScope.continent(ContinentCode.EUROPE),
                        coordinator.executionDescriptor().orElseThrow().geographicScope());
                assertEquals(10, coordinator.session().orElseThrow().questions().size());
                selectQuestionOption(question, coordinator.currentQuestion().correctAnswerId());
            });
            for (int index = 0; index < 10; index++) {
                awaitFxCondition(() -> !control(questionReference.get(), "#submitButton", Button.class).isDisabled());
                int current = index;
                onFxThread(() -> {
                    Parent question = questionReference.get();
                    control(question, "#submitButton", Button.class).fire();
                    control(question, "#nextButton", Button.class).fire();
                    if (current < 9) selectQuestionOption(question, coordinator.currentQuestion().correctAnswerId());
                });
            }
            onFxThread(() -> {
                Parent result = stageReference.get().getScene().getRoot();
                assertEquals("10", control(result, "#correctCountLabel", Label.class).getText());
                var saved = application.resultRepository().findByUserId(user.id());
                assertEquals(1, saved.size());
                assertEquals(ua.passporttrainer.model.AssessmentSource.GENERATED, saved.getFirst().assessmentSource());
                control(result, "#mainMenuButton", Button.class).fire();
                assertTrue(control(stageReference.get().getScene().getRoot(),
                        "#scopeEUROPE", ToggleButton.class).isSelected());
                assertTrue(coordinator.session().isEmpty());
            });
        } finally {
            onFxThread(() -> { if (stageReference.get() != null) stageReference.get().close(); });
        }
    }

    @Test
    void scopedTrainingRetainsSessionOnCancelledAbandonmentAndReturnsAfterCompletion() throws Exception {
        Path database = temporaryDirectory.resolve("map-training.sqlite");
        CatalogueTestSupport.importCatalogue(database);
        var catalogue = CatalogueApplicationContext.openReadOnly(database);
        var application = ApplicationDatabaseContext.open(temporaryDirectory.resolve("map-training-app.sqlite"));
        var coordinator = sessionCoordinator(catalogue);
        AtomicBoolean abandon = new AtomicBoolean();
        AtomicReference<Stage> stageReference = new AtomicReference<>();
        AtomicReference<NavigationService> navigationReference = new AtomicReference<>();
        AtomicReference<Parent> questionReference = new AtomicReference<>();
        try {
            onFxThread(() -> {
                Stage stage = new Stage();
                stageReference.set(stage);
                var navigation = new NavigationService(stage, RESOURCES,
                        mapFactory(catalogue, application, coordinator, ignored -> abandon.get(), false));
                navigationReference.set(navigation);
                navigation.show(View.START);
                stage.show();
                Parent home = stage.getScene().getRoot();
                control(home, "#scopeEUROPE", ToggleButton.class).fire();
                control(home, "#trainingButton", Button.class).fire();
                Parent configuration = stage.getScene().getRoot();
                ComboBox<?> refinements = control(configuration, "#scopeComboBox", ComboBox.class);
                assertEquals(5, refinements.getItems().size());
                configureQuestionType(configuration, QuizQuestionType.DOCUMENT_TYPE, 1);
                control(configuration, "#startTrainingButton", Button.class).fire();
                Parent question = stage.getScene().getRoot();
                questionReference.set(question);
                long sessionId = coordinator.session().orElseThrow().id();
                long seed = coordinator.randomSeed().orElseThrow();
                control(question, "#backButton", Button.class).fire();
                assertSame(question, stage.getScene().getRoot());
                assertEquals(sessionId, coordinator.session().orElseThrow().id());
                assertEquals(seed, coordinator.randomSeed().orElseThrow());
                abandon.set(true);
                control(question, "#backButton", Button.class).fire();
                assertSame(configuration, stage.getScene().getRoot());
                control(configuration, "#startTrainingButton", Button.class).fire();
                questionReference.set(stage.getScene().getRoot());
                selectQuestionOption(questionReference.get(), coordinator.currentQuestion().correctAnswerId());
            });
            awaitFxCondition(() -> !control(questionReference.get(), "#submitButton", Button.class).isDisabled());
            onFxThread(() -> {
                Parent question = questionReference.get();
                control(question, "#submitButton", Button.class).fire();
                control(question, "#nextButton", Button.class).fire();
                Parent result = stageReference.get().getScene().getRoot();
                assertEquals("1", control(result, "#correctCountLabel", Label.class).getText());
                control(result, "#mainMenuButton", Button.class).fire();
                assertTrue(control(stageReference.get().getScene().getRoot(),
                        "#scopeEUROPE", ToggleButton.class).isSelected());
                assertFalse(navigationReference.get().canGoBack());
            });
        } finally {
            onFxThread(() -> { if (stageReference.get() != null) stageReference.get().close(); });
        }
    }

    @Test
    void secondaryAdminCatalogueAndResultNavigationPreservesSelectedScope() throws Exception {
        Path database = temporaryDirectory.resolve("map-secondary.sqlite");
        CatalogueTestSupport.importCatalogue(database);
        var catalogue = CatalogueApplicationContext.openReadOnly(database);
        var application = ApplicationDatabaseContext.open(temporaryDirectory.resolve("map-secondary-app.sqlite"));
        loginAdministrator(application, "map-admin");
        onFxThread(() -> {
            Stage stage = new Stage();
            try {
                var factory = adminAuthoringFactory(catalogue, application, ignored -> Optional.empty(),
                        ignored -> true, alwaysConfirmAssessments(), temporaryDirectory);
                var navigation = new NavigationService(stage, RESOURCES, factory);
                navigation.show(View.START);
                stage.show();
                Parent home = stage.getScene().getRoot();
                control(home, "#scopeEUROPE", ToggleButton.class).fire();
                for (String button : List.of("#questionBankButton", "#assessmentBuilderButton",
                        "#catalogueButton", "#resultsButton", "#mapButton")) {
                    control(home, button, Button.class).fire();
                    assertNotSame(home, stage.getScene().getRoot());
                    navigation.goBack();
                    assertSame(home, stage.getScene().getRoot());
                    assertTrue(control(home, "#scopeEUROPE", ToggleButton.class).isSelected());
                }
            } finally {
                stage.close();
            }
        });
    }

    @Test
    void missingMapResourceKeepsScopedLearningAndKeyboardSelectorUsable() throws Exception {
        Path database = temporaryDirectory.resolve("map-fallback.sqlite");
        CatalogueTestSupport.importCatalogue(database);
        var catalogue = CatalogueApplicationContext.openReadOnly(database);
        var application = ApplicationDatabaseContext.open(temporaryDirectory.resolve("map-fallback-app.sqlite"));
        onFxThread(() -> {
            Stage stage = new Stage();
            try {
                var navigation = new NavigationService(stage, RESOURCES, mapFactory(
                        catalogue, application, sessionCoordinator(catalogue), ignored -> true, true));
                navigation.show(View.START);
                stage.show();
                Parent home = stage.getScene().getRoot();
                assertTrue(control(home, "#mapHost", StackPane.class).getChildren().isEmpty());
                assertTrue(control(home, "#mapButton", Button.class).isDisabled());
                assertTrue(control(home, "#mapStatusLabel", Label.class).isVisible());
                control(home, "#scopeEUROPE", ToggleButton.class).fire();
                assertFalse(control(home, "#learningButton", Button.class).isDisabled());
                control(home, "#learningButton", Button.class).fire();
                ListView<?> entities = control(stage.getScene().getRoot(), "#entityList", ListView.class);
                assertEquals(catalogue.learningService().findImages(GeographicScope.continent(ContinentCode.EUROPE)).size(),
                        entities.getItems().stream().map(LearningEntityPresentation.class::cast)
                                .mapToInt(LearningEntityPresentation::documentCount).sum());
                navigation.goBack();
                assertTrue(control(home, "#scopeEUROPE", ToggleButton.class).isSelected());
            } finally {
                stage.close();
            }
        });
    }

    private static ApplicationControllerFactory mapFactory(
            CatalogueApplicationContext catalogue, ApplicationDatabaseContext application,
            QuizSessionCoordinator coordinator, SessionAbandonmentConfirmation confirmation, boolean missingMap) {
        return ApplicationControllerFactory.available(catalogue, coordinator,
                application.examResultService(), application.accountSessionService(),
                application.currentUserResultsService(), application.publishedAssessmentQueryService(),
                Optional.empty(), Optional.empty(),
                new FileSystemPassportImageLocator(Path.of("Зразки паспортних документів")),
                confirmation, RESOURCES, () -> {
                    if (missingMap) throw new IllegalStateException("Simulated missing map resource");
                    return ua.passporttrainer.map.WorldMapResourceLoader.loadDefault();
                });
    }
    @Test
    void advancedPublishedFormsRunTraining20AndTimedExamination30ThroughRealFactory() throws Exception {
        Path root = temporaryDirectory.resolve("advanced-published-forms");
        var application = AuthoredRuntimeTestSupport.open(root);
        var media = application.adminMediaService().importImage(writeUiImage(root.resolve("card.png"), 900, 600));
        var questions = AuthoredRuntimeTestSupport.advancedQuestions(application, 30, Optional.of(media.mediaId()));
        var europe = GeographicScope.continent(ContinentCode.EUROPE);
        var training = AuthoredRuntimeTestSupport.publishAdvanced(application, questions.subList(0, 20),
                ua.passporttrainer.model.AdvancedAssessmentProfile.TRAINING_20, europe, "Поглиблена форма T20");
        var examination = AuthoredRuntimeTestSupport.publishAdvanced(application, questions,
                ua.passporttrainer.model.AdvancedAssessmentProfile.EXAMINATION_30, europe, "Поглиблена форма E30");
        var user = application.userRepository().create(new NewUser("advanced-learner", "Learner",
                "fixture-password-hash", UserRole.USER, Instant.parse("2030-01-01T00:00:00Z")));
        application.currentUserSession().login(AuthenticatedUser.from(user));
        Path cataloguePath = root.resolve("catalogue.sqlite");
        CatalogueTestSupport.importCatalogue(cataloguePath);
        var catalogue = CatalogueApplicationContext.openReadOnly(cataloguePath);
        var generated = new GeneratedQuestionSetProvider(catalogue.quizGenerationService());
        var authored = new AuthoredQuestionSetProvider(application.publishedAssessmentQueryService(),
                application.mediaRepository(), application.managedMediaResolver(), new FileSystemPassportImageLocator(root));
        var clock = new MutableClock(Instant.parse("2030-01-01T00:00:00Z"));
        AtomicLong ids = new AtomicLong(6000);
        var coordinator = new QuizSessionCoordinator(new RoutingQuestionSetProvider(generated, authored,
                new ua.passporttrainer.service.HybridQuestionSetProvider(
                        application.publishedAssessmentQueryService(), authored, generated)),
                new QuizSessionLifecycleService(clock), () -> application.currentUserSession().currentUserIdOr(0),
                ids::incrementAndGet, () -> 900L);
        AtomicReference<Stage> window = new AtomicReference<>();
        AtomicReference<Parent> questionRoot = new AtomicReference<>();
        try {
            onFxThread(() -> {
                Stage stage = new Stage();
                window.set(stage);
                var navigation = new NavigationService(stage, RESOURCES,
                        mapFactory(catalogue, application, coordinator, ignored -> true, false));
                navigation.show(View.START);
                stage.setWidth(1366);
                stage.setHeight(768);
                stage.show();
                control(stage.getScene().getRoot(), "#scopeEUROPE", ToggleButton.class).fire();
                control(stage.getScene().getRoot(), "#trainingButton", Button.class).fire();
                Parent entry = stage.getScene().getRoot();
                control(entry, "#authoredSourceButton", RadioButton.class).fire();
                control(entry, "#profileComboBox", ComboBox.class).setValue(Boolean.TRUE);
                ListView<?> forms = control(entry, "#publishedAssessmentList", ListView.class);
                assertEquals(List.of(training), forms.getItems());
                forms.requestFocus();
                entry.applyCss();
                entry.layout();
            });
            awaitFxCondition(() -> control(window.get().getScene().getRoot(),
                    "#publishedAssessmentList", ListView.class).isFocused());
            onFxThread(() -> {
                Stage stage = window.get();
                Parent entry = stage.getScene().getRoot();
                ListView<?> forms = control(entry, "#publishedAssessmentList", ListView.class);
                forms.fireEvent(new KeyEvent(KeyEvent.KEY_PRESSED, "", "", KeyCode.HOME,
                        false, false, false, false));
                assertEquals(training, forms.getSelectionModel().getSelectedItem());
                for (String id : List.of("#backButton", "#startTrainingButton",
                        "#profileComboBox", "#publishedAssessmentList")) {
                    javafx.scene.Node action = entry.lookup(id);
                    Bounds bounds = action.localToScene(action.getLayoutBounds());
                    assertTrue(bounds.getMinX() >= 0 && bounds.getMaxX() <= stage.getScene().getWidth());
                    assertTrue(bounds.getMinY() >= 0 && bounds.getMaxY() <= stage.getScene().getHeight());
                }
                control(entry, "#startTrainingButton", Button.class).fire();
                questionRoot.set(stage.getScene().getRoot());
                assertEquals(20, coordinator.session().orElseThrow().questions().size());
                assertTrue(coordinator.deadline().isEmpty());
            });
            for (int index = 0; index < 20; index++) {
                awaitFxCondition(() -> !control(questionRoot.get(), "#subjectLoadingIndicator",
                        javafx.scene.control.ProgressIndicator.class).isVisible()
                        && questionRoot.get().lookupAll(".question-option-image").stream()
                        .flatMap(node -> ((StackPane) node).getChildren().stream())
                        .filter(javafx.scene.control.ProgressIndicator.class::isInstance)
                        .noneMatch(javafx.scene.Node::isVisible));
                onFxThread(() -> {
                    Parent question = questionRoot.get();
                    question.applyCss();
                    question.layout();
                    assertActionsReachable(question, 1366, 768);
                    Label feedback = control(question, "#feedbackLabel", Label.class);
                    assertFalse(feedback.isVisible());
                    String explanation = ((ua.passporttrainer.model.QuizContent.AuthoredPrompt)
                            coordinator.currentQuestion().subject()).explanation().orElseThrow();
                    assertEquals(4, question.lookupAll(".question-option-image").size());
                    selectQuestionOption(question, coordinator.currentQuestion().correctAnswerId());
                    control(question, "#submitButton", Button.class).fire();
                    assertTrue(feedback.isVisible());
                    assertTrue(feedback.getText().contains(explanation));
                    control(question, "#nextButton", Button.class).fire();
                });
            }
            onFxThread(() -> {
                Stage stage = window.get();
                Parent result = stage.getScene().getRoot();
                assertEquals("20", control(result, "#correctCountLabel", Label.class).getText());
                assertTrue(application.resultRepository().findById(coordinator.session().orElseThrow().id()).isEmpty());
                control(result, "#mainMenuButton", Button.class).fire();
                Parent home = stage.getScene().getRoot();
                assertTrue(control(home, "#scopeEUROPE", ToggleButton.class).isSelected());
                control(home, "#examinationButton", Button.class).fire();
                Parent entry = stage.getScene().getRoot();
                control(entry, "#authoredSourceButton", RadioButton.class).fire();
                control(entry, "#profileComboBox", ComboBox.class).setValue(Boolean.TRUE);
                ListView<?> forms = control(entry, "#publishedAssessmentList", ListView.class);
                assertEquals(List.of(examination), forms.getItems());
                forms.getSelectionModel().selectFirst();
                control(entry, "#startExaminationButton", Button.class).fire();
                questionRoot.set(stage.getScene().getRoot());
                assertEquals(30, coordinator.session().orElseThrow().questions().size());
                assertEquals(clock.instant().plusSeconds(1800), coordinator.deadline().orElseThrow());
                var session = coordinator.session().orElseThrow();
                var deadline = coordinator.deadline();
                stage.setMaximized(true);
                stage.setMaximized(false);
                stage.setWidth(1366);
                stage.setHeight(768);
                assertSame(session, coordinator.session().orElseThrow());
                assertEquals(deadline, coordinator.deadline());
            });
            awaitFxCondition(() -> !control(questionRoot.get(), "#subjectLoadingIndicator",
                    javafx.scene.control.ProgressIndicator.class).isVisible()
                    && questionRoot.get().lookupAll(".question-option-image").stream()
                    .flatMap(node -> ((StackPane) node).getChildren().stream())
                    .filter(javafx.scene.control.ProgressIndicator.class::isInstance)
                    .noneMatch(javafx.scene.Node::isVisible));
            onFxThread(() -> {
                Parent question = questionRoot.get();
                var active = coordinator.session().orElseThrow();
                var deadline = coordinator.deadline();
                control(question, "#inspectImageButton", Button.class).fire();
                Stage inspection = inspectionFor(window.get());
                inspection.getScene().getRoot().fireEvent(new KeyEvent(KeyEvent.KEY_PRESSED, "", "",
                        KeyCode.ESCAPE, false, false, false, false));
                assertFalse(inspection.isShowing());
                assertSame(active, coordinator.session().orElseThrow());
                assertEquals(deadline, coordinator.deadline());
                for (int[] size : List.of(new int[]{1366, 768}, new int[]{1920, 1080})) {
                    layoutAt(question, size[0], size[1]);
                    assertActionsReachable(question, size[0], size[1]);
                }
                selectQuestionOption(question, coordinator.currentQuestion().correctAnswerId());
                control(question, "#submitButton", Button.class).fire();
                assertFalse(control(question, "#feedbackLabel", Label.class).isVisible());
                clock.advance(Duration.ofSeconds(1800));
            });
            awaitFxCondition(() -> window.get().getScene().getRoot().lookup("#correctCountLabel") != null);
            onFxThread(() -> {
                Parent result = window.get().getScene().getRoot();
                assertEquals("1", control(result, "#correctCountLabel", Label.class).getText());
                assertEquals("29", control(result, "#incorrectCountLabel", Label.class).getText());
                var saved = application.resultRepository().findById(coordinator.session().orElseThrow().id()).orElseThrow();
                assertEquals(user.id(), saved.userId());
                assertEquals(examination.versionId(), saved.assessmentProvenance().orElseThrow().versionId());
                assertEquals(List.of(saved), application.resultRepository().findByUserId(user.id()));
                control(result, "#mainMenuButton", Button.class).fire();
                assertTrue(control(window.get().getScene().getRoot(), "#scopeEUROPE", ToggleButton.class).isSelected());
            });
        } finally {
            onFxThread(() -> { if (window.get() != null) window.get().close(); });
        }
    }

    @Test
    void trainingEntryRetainsCatalogueFailureUntilScopeReloadRecovers() throws Exception {
        Path root = temporaryDirectory.resolve("training-catalogue-recovery");
        var application = AuthoredRuntimeTestSupport.open(root);
        Path cataloguePath = root.resolve("catalogue.sqlite");
        CatalogueTestSupport.importCatalogue(cataloguePath);
        var catalogue = CatalogueApplicationContext.openReadOnly(cataloguePath);
        Files.delete(cataloguePath);
        onFxThread(() -> {
            Stage stage = new Stage();
            try {
                var navigation = new NavigationService(stage, RESOURCES, mapFactory(
                        catalogue, application, sessionCoordinator(catalogue), ignored -> true, false));
                AtomicReference<ua.passporttrainer.controller.TrainingConfigurationController> controller =
                        new AtomicReference<>();
                navigation.show(View.TRAINING_CONFIGURATION,
                        ua.passporttrainer.controller.TrainingConfigurationController.class, controller::set);
                stage.show();
                Parent entry = stage.getScene().getRoot();
                assertTrue(control(entry, "#errorLabel", Label.class).isVisible(),
                        "Successful publication lookup must not erase a failed catalogue load");
                assertTrue(control(entry, "#startTrainingButton", Button.class).isDisabled());
                CatalogueTestSupport.importCatalogue(cataloguePath);
                controller.get().showScope(GeographicScope.continent(ContinentCode.EUROPE));
                assertFalse(control(entry, "#errorLabel", Label.class).isVisible());
                assertFalse(control(entry, "#startTrainingButton", Button.class).isDisabled());
            } finally {
                stage.close();
            }
        });
    }

    @Test
    void advancedSelectorsExplainMissingFormsWithoutReplacingGeneratedDefaults() throws Exception {
        Path root = temporaryDirectory.resolve("advanced-no-forms");
        var application = AuthoredRuntimeTestSupport.open(root);
        Path cataloguePath = root.resolve("catalogue.sqlite");
        CatalogueTestSupport.importCatalogue(cataloguePath);
        var catalogue = CatalogueApplicationContext.openReadOnly(cataloguePath);
        onFxThread(() -> {
            Stage stage = new Stage();
            try {
                var coordinator = sessionCoordinator(catalogue);
                var navigation = new NavigationService(stage, RESOURCES,
                        mapFactory(catalogue, application, coordinator, ignored -> true, false));
                navigation.show(View.START);
                stage.show();
                control(stage.getScene().getRoot(), "#scopeEUROPE", ToggleButton.class).fire();
                control(stage.getScene().getRoot(), "#trainingButton", Button.class).fire();
                Parent entry = stage.getScene().getRoot();
                assertEquals(5, control(entry, "#questionCountSpinner", Spinner.class).getValue());
                control(entry, "#authoredSourceButton", RadioButton.class).fire();
                control(entry, "#profileComboBox", ComboBox.class).setValue(Boolean.TRUE);
                assertTrue(control(entry, "#startTrainingButton", Button.class).isDisabled());
                assertTrue(control(entry, "#publishedAssessmentList", ListView.class).getItems().isEmpty());
                assertEquals(RESOURCES.getString("assessment.profile.empty"),
                        ((Label) control(entry, "#publishedAssessmentList", ListView.class).getPlaceholder()).getText());
                assertTrue(coordinator.session().isEmpty());
                control(entry, "#backButton", Button.class).fire();
                control(stage.getScene().getRoot(), "#examinationButton", Button.class).fire();
                entry = stage.getScene().getRoot();
                assertEquals("10", control(entry, "#questionCountLabel", Label.class).getText());
                control(entry, "#authoredSourceButton", RadioButton.class).fire();
                control(entry, "#profileComboBox", ComboBox.class).setValue(Boolean.TRUE);
                assertTrue(control(entry, "#startExaminationButton", Button.class).isDisabled());
                assertTrue(control(entry, "#publishedAssessmentList", ListView.class).getItems().isEmpty());
                assertTrue(coordinator.session().isEmpty());
            } finally {
                stage.close();
            }
        });
    }


    @Test
    void administratorAttestsApplicabilityAndPublishesAnExactRegionalHybridSnapshot() throws Exception {
        Path root = temporaryDirectory.resolve("geographic-authoring");
        Files.createDirectories(root);
        CatalogueTestSupport.importCatalogue(root.resolve("catalogue.sqlite"));
        var catalogue = CatalogueApplicationContext.openReadOnly(root.resolve("catalogue.sqlite"));
        var generated = new GeneratedQuestionSetProvider(catalogue.quizGenerationService());
        var application = ApplicationDatabaseContext.open(root.resolve("application.sqlite"), root.resolve("media"),
                ua.passporttrainer.service.GeneratedComponentPreflight.using(generated));
        loginAdministrator(application, "geographic-admin");
        var legacy = application.adminQuestionService().createDraftQuestion(authoredInput("Legacy question"));
        application.adminQuestionService().activateQuestion(legacy.questionId());
        var legacyVersion = application.adminQuestionService().listQuestionVersions(legacy.questionId()).getFirst();

        onFxThread(() -> {
            Stage stage = new Stage();
            try {
                var factory = adminAuthoringFactory(catalogue, application, owner -> Optional.empty(),
                        prompt -> true, alwaysConfirmAssessments(), root);
                var navigation = new NavigationService(stage, RESOURCES, factory);
                navigation.show(View.QUESTION_BANK);
                stage.show();
                Parent bank = stage.getScene().getRoot();
                control(bank, "#createQuestionButton", Button.class).fire();
                Parent editor = stage.getScene().getRoot();
                editor.applyCss();
                editor.layout();
                control(editor, "#promptField", TextArea.class).setText("Regional question");
                control(editor, "#optionText-0", TextField.class).setText("Correct");
                control(editor, "#optionText-1", TextField.class).setText("Incorrect");
                control(editor, "#optionCorrect-0", RadioButton.class).setSelected(true);
                @SuppressWarnings("unchecked")
                ComboBox<QuestionApplicability> applicability = control(editor, "#applicabilityComboBox", ComboBox.class);
                assertNull(applicability.getValue());
                control(editor, "#saveButton", Button.class).fire();
                assertEquals(RESOURCES.getString("geography.applicability.required"),
                        control(editor, "#statusLabel", Label.class).getText());
                assertEquals(List.of(legacy.questionId()), application.adminQuestionService().listQuestions()
                        .stream().map(Question::questionId).toList());
                applicability.getSelectionModel().select(QuestionApplicability.globalNeutral());
                control(editor, "#saveButton", Button.class).fire();
                var question = application.adminQuestionService().listQuestions().stream()
                        .filter(item -> !item.questionId().equals(legacy.questionId())).findFirst().orElseThrow();
                application.adminQuestionService().activateQuestion(question.questionId());
                var neutralVersion = application.adminQuestionService().listQuestionVersions(question.questionId()).getFirst();
                navigation.show(View.QUESTION_EDITOR, QuestionEditorController.class,
                        controller -> controller.edit(question.questionId(), () -> { }));
                editor = stage.getScene().getRoot();
                editor.applyCss();
                editor.layout();
                control(editor, "#applicabilityComboBox", ComboBox.class).getSelectionModel()
                        .select(QuestionApplicability.continent(ContinentCode.EUROPE));
                control(editor, "#saveButton", Button.class).fire();
                var history = application.adminQuestionService().listQuestionVersions(question.questionId());
                assertEquals(2, history.size());
                assertEquals(neutralVersion, history.getFirst());
                assertEquals(QuestionApplicability.continent(ContinentCode.EUROPE), history.getLast().applicability());

                navigation.show(View.ASSESSMENT_BUILDER, AssessmentBuilderController.class,
                        controller -> controller.createNew(() -> { }));
                Parent builder = stage.getScene().getRoot();
                builder.applyCss();
                builder.layout();
                control(builder, "#titleField", TextField.class).setText("European hybrid");
                control(builder, "#saveButton", Button.class).fire();
                var assessment = application.adminAssessmentService().listAssessments().getFirst();
                String assessmentId = assessment.assessmentId();
                @SuppressWarnings("unchecked")
                ListView<AssessmentQuestionPresentation> available = control(builder, "#availableQuestionsList", ListView.class);
                available.getSelectionModel().select(available.getItems().stream()
                        .filter(row -> row.versionId().equals(legacyVersion.versionId())).findFirst().orElseThrow());
                control(builder, "#addQuestionButton", Button.class).fire();
                available.getSelectionModel().select(available.getItems().stream()
                        .filter(row -> row.versionId().equals(history.getLast().versionId())).findFirst().orElseThrow());
                control(builder, "#addQuestionButton", Button.class).fire();
                @SuppressWarnings("unchecked")
                ComboBox<GeographicScope> scope = control(builder, "#geographicScopeComboBox", ComboBox.class);
                scope.getSelectionModel().select(GeographicScope.continent(ContinentCode.EUROPE));
                assertEquals(List.of(legacyVersion.versionId(), history.getLast().versionId()),
                        application.adminAssessmentService().previewDraftDefinition(assessmentId).draft().questionVersionIds());
                String warning = control(builder, "#geographicCompatibilityLabel", Label.class).getText();
                assertTrue(warning.contains("Legacy question"));
                assertFalse(warning.contains(legacyVersion.versionId()));
                control(builder, "#publishButton", Button.class).fire();
                assertEquals(RESOURCES.getString("assessmentBuilder.preflight.INCOMPATIBLE_QUESTION_GEOGRAPHY"),
                        control(builder, "#statusLabel", Label.class).getText());
                assertTrue(application.adminAssessmentService().listVersions(assessmentId).isEmpty());
                @SuppressWarnings("unchecked")
                ListView<AssessmentQuestionPresentation> selected = control(builder, "#selectedQuestionsList", ListView.class);
                selected.getSelectionModel().selectFirst();
                control(builder, "#removeQuestionButton", Button.class).fire();
                control(builder, "#hybridCheckBox", CheckBox.class).setSelected(true);
                control(builder, "#generatedCountField", TextField.class).setText("2");
                control(builder, "#publishButton", Button.class).fire();
                var published = application.adminAssessmentService().listVersions(assessmentId).getFirst();
                assertEquals(GeographicScope.continent(ContinentCode.EUROPE), published.geographicScope());
                assertEquals(ua.passporttrainer.model.AssessmentSource.HYBRID, published.source());
                assertEquals(List.of(history.getLast().versionId()), published.questionVersionIds());
                assertTrue(scope.isDisabled());
                control(builder, "#newDraftButton", Button.class).fire();
                assertEquals(published.geographicScope(), scope.getValue());
                scope.getSelectionModel().select(GeographicScope.continent(ContinentCode.ASIA));
                assertTrue(control(builder, "#geographicCompatibilityLabel", Label.class).getText()
                        .contains("Regional question"));
                assertEquals(published, application.adminAssessmentService().findVersion(published.versionId()).orElseThrow());
                assertTrue(application.publishedAssessmentQueryService()
                        .listLaunchableAssessments(GeographicScope.continent(ContinentCode.EUROPE)).contains(published));
            } finally {
                stage.close();
            }
        });
    }

    @Test
    void userSelectsRetainedPublicationExecutesTextAndMediaAndSavesAuthoredResult() throws Exception {
        Path root = temporaryDirectory.resolve("authored-examination");
        var application = AuthoredRuntimeTestSupport.open(root);
        var media = application.adminMediaService().importImage(
                AuthoredRuntimeTestSupport.image(root.resolve("source.png")));
        var text = AuthoredRuntimeTestSupport.question(application, "Text examination question",
                AuthoredQuestionType.THEORETICAL, Optional.empty(), Optional.empty());
        var image = AuthoredRuntimeTestSupport.question(application, "Image examination question",
                AuthoredQuestionType.IMAGE_BASED, Optional.of(media.mediaId()), Optional.of(media.mediaId()));
        var publication = publishExamination(application, List.of(text, image),
                Optional.empty(), OptionalInt.of(100));
        application.adminAssessmentService().createDraftAssessment("Draft-only hidden", Optional.empty());
        var archived = AuthoredRuntimeTestSupport.publish(application, List.of(text));
        application.adminAssessmentService().archiveAssessment(archived.assessmentId());
        application.adminAssessmentService().createNextDraft(publication.assessmentId());
        var user = application.userRepository().create(new NewUser(
                "examination-user", "Examination user", "fixture-password-hash", UserRole.USER,
                Instant.parse("2030-01-01T00:00:00Z")));
        application.currentUserSession().login(AuthenticatedUser.from(user));
        var clock = new MutableClock(Instant.parse("2030-01-01T00:00:00Z"));
        ExaminationUi ui = openExaminationUi(root, application, clock);
        AtomicReference<Parent> questionRoot = new AtomicReference<>();
        try {
            onFxThread(() -> {
                Parent entry = ui.stage().getScene().getRoot();
                assertTrue(control(entry, "#generatedSourceButton", RadioButton.class).isSelected());
                assertEquals("10", control(entry, "#questionCountLabel", Label.class).getText());
                control(entry, "#authoredSourceButton", RadioButton.class).fire();
                ListView<?> list = control(entry, "#publishedAssessmentList", ListView.class);
                assertEquals(List.of(publication), list.getItems());
                list.getSelectionModel().select(0);
                assertEquals("2", control(entry, "#questionCountLabel", Label.class).getText());
                assertEquals(MessageFormat.format(RESOURCES.getString("examination.authored.selected"),
                        publication.title(), 1), control(entry, "#selectedAssessmentLabel", Label.class).getText());
                assertFalse(control(entry, "#selectedAssessmentLabel", Label.class).getText()
                        .contains(publication.versionId()));
                control(entry, "#startExaminationButton", Button.class).fire();
                Parent question = ui.stage().getScene().getRoot();
                question.applyCss();
                question.layout();
                questionRoot.set(question);
                assertEquals(publication.versionId(), ui.coordinator().executionDescriptor().orElseThrow()
                        .assessmentProvenance().orElseThrow().versionId());
                assertFalse(control(question, "#remainingTimeLabel", Label.class).isVisible());
                assertEquals("Text examination question\nChoose one answer",
                        control(question, "#promptLabel", Label.class).getText());
                selectQuestionOption(question, ui.coordinator().currentQuestion().correctAnswerId());
                control(question, "#submitButton", Button.class).fire();
                assertFalse(control(question, "#feedbackLabel", Label.class).isVisible());
                control(question, "#nextButton", Button.class).fire();
                assertEquals("Image examination question\nChoose one answer",
                        control(question, "#promptLabel", Label.class).getText());
            });
            awaitFxCondition(() -> !control(questionRoot.get(), "#subjectLoadingIndicator",
                    javafx.scene.control.ProgressIndicator.class).isVisible()
                    && questionRoot.get().lookupAll(".question-option-image").stream()
                            .flatMap(node -> ((StackPane) node).getChildren().stream())
                            .filter(javafx.scene.control.ProgressIndicator.class::isInstance)
                            .noneMatch(javafx.scene.Node::isVisible));
            onFxThread(() -> {
                Parent question = questionRoot.get();
                assertEquals(3.0, control(question, "#subjectImageView", ImageView.class).getImage().getWidth());
                assertEquals(2, question.lookupAll(".question-option-image").size());
                selectQuestionOption(question, ui.coordinator().currentQuestion().correctAnswerId());
                control(question, "#submitButton", Button.class).fire();
                assertFalse(control(question, "#feedbackLabel", Label.class).isVisible());
                control(question, "#nextButton", Button.class).fire();
                Parent result = ui.stage().getScene().getRoot();
                assertEquals("2", control(result, "#correctCountLabel", Label.class).getText());
                assertEquals("0", control(result, "#incorrectCountLabel", Label.class).getText());
                assertEquals(RESOURCES.getString("examination.result.passed"),
                        control(result, "#passOutcomeLabel", Label.class).getText());
                assertFalse(control(result, "#timeoutLabel", Label.class).isVisible());
                assertTrue(control(result, "#assessmentTitleLabel", Label.class).getText().contains(publication.title()));
                var saved = application.resultRepository().findById(ui.coordinator().session().orElseThrow().id())
                        .orElseThrow();
                assertEquals(user.id(), saved.userId());
                assertEquals(ua.passporttrainer.model.AssessmentSource.AUTHORED, saved.assessmentSource());
                assertEquals(publication.versionId(), saved.assessmentProvenance().orElseThrow().versionId());
                assertEquals(2, saved.correctAnswers());
            });
        } finally {
            onFxThread(ui.stage()::close);
        }
    }

    @Test
    void administratorPublishesHybridThenGuestCompletesSharedExaminationAndGeneratedStillLaunches() throws Exception {
        Path root = temporaryDirectory.resolve("hybrid-vertical");
        Files.createDirectories(root);
        CatalogueTestSupport.importCatalogue(root.resolve("catalogue.sqlite"));
        var catalogue = CatalogueApplicationContext.openReadOnly(root.resolve("catalogue.sqlite"));
        var generated = new GeneratedQuestionSetProvider(catalogue.quizGenerationService());
        var application = AuthoredRuntimeTestSupport.open(root,
                ua.passporttrainer.service.GeneratedComponentPreflight.using(generated));
        var questions = AuthoredRuntimeTestSupport.questions(application, 2);
        var authoredPublication = AuthoredRuntimeTestSupport.publish(application, List.of(questions.getFirst()));
        var locator = new FileSystemPassportImageLocator(Path.of("Зразки паспортних документів"));
        var authored = new AuthoredQuestionSetProvider(application.publishedAssessmentQueryService(),
                application.mediaRepository(), application.managedMediaResolver(), locator);
        var hybrid = new ua.passporttrainer.service.HybridQuestionSetProvider(
                application.publishedAssessmentQueryService(), authored, generated);
        var coordinator = new QuizSessionCoordinator(new RoutingQuestionSetProvider(generated, authored, hybrid),
                new QuizSessionLifecycleService(new MutableClock(Instant.parse("2030-01-01T00:00:00Z"))),
                () -> application.currentUserSession().currentUserIdOr(0), () -> 1800, () -> 91);
        AtomicReference<Stage> stageReference = new AtomicReference<>();
        AtomicReference<ua.passporttrainer.model.AssessmentVersion> publicationReference = new AtomicReference<>();
        try {
            onFxThread(() -> {
                Stage stage = new Stage();
                stageReference.set(stage);
                var factory = ApplicationControllerFactory.available(catalogue, coordinator,
                        application.examResultService(), application.accountSessionService(),
                        application.currentUserResultsService(), application.publishedAssessmentQueryService(),
                        Optional.empty(), Optional.of(new AdminAssessmentUiDependencies(
                                application.adminAssessmentService(), alwaysConfirmAssessments())),
                        locator, mode -> true, RESOURCES);
                var navigation = new NavigationService(stage, RESOURCES, factory);
                navigation.show(View.START);
                stage.setWidth(1100); stage.setHeight(800); stage.show();
                control(stage.getScene().getRoot(), "#assessmentBuilderButton", Button.class).fire();
                control(stage.getScene().getRoot(), "#createAssessmentButton", Button.class).fire();
                Parent builder = stage.getScene().getRoot();
                builder.applyCss();
                builder.layout();
                control(builder, "#titleField", TextField.class).setText("Hybrid vertical assessment");
                control(builder, "#hybridCheckBox", CheckBox.class).fire();
                control(builder, "#generatedCountField", TextField.class).setText("3");
                control(builder, "#durationField", TextField.class).setText("1");
                control(builder, "#passThresholdField", TextField.class).setText("100");
                control(builder, "#saveButton", Button.class).fire();
                ListView<?> available = control(builder, "#availableQuestionsList", ListView.class);
                available.getSelectionModel().selectFirst();
                control(builder, "#addQuestionButton", Button.class).fire();
                available.getSelectionModel().selectFirst();
                control(builder, "#addQuestionButton", Button.class).fire();
                control(builder, "#generatedCountField", TextField.class).setText("1000000");
                control(builder, "#publishButton", Button.class).fire();
                assertEquals(RESOURCES.getString("assessmentBuilder.preflight.GENERATED_COMPONENT_FAILED"),
                        control(builder, "#statusLabel", Label.class).getText());
                assertEquals(List.of(authoredPublication), application.publishedAssessmentQueryService().listLaunchableAssessments());
                control(builder, "#generatedCountField", TextField.class).setText("3");
                control(builder, "#publishButton", Button.class).fire();
                var publication = application.publishedAssessmentQueryService().listLaunchableAssessments().stream()
                        .filter(version -> version.source() == ua.passporttrainer.model.AssessmentSource.HYBRID)
                        .findFirst().orElseThrow();
                publicationReference.set(publication);
                assertEquals(5, publication.totalQuestionCount());
                assertEquals(3, publication.generatedComponent().orElseThrow().questionCount());
                assertTrue(control(builder, "#hybridCheckBox", CheckBox.class).isDisabled());
                assertTrue(control(builder, "#generatedCountField", TextField.class).isDisabled());
                control(builder, "#newDraftButton", Button.class).fire();
                control(builder, "#generatedCountField", TextField.class).setText("2");
                control(builder, "#saveButton", Button.class).fire();
                assertEquals(publication, application.publishedAssessmentQueryService()
                        .resolveLatestLaunchableVersion(publication.assessmentId()));
                application.currentUserSession().logout();
                navigation.show(View.START);
                assertFalse(control(stage.getScene().getRoot(), "#assessmentBuilderButton", Button.class).isVisible());
                control(stage.getScene().getRoot(), "#modeSelectionButton", Button.class).fire();
                control(stage.getScene().getRoot(), "#examinationButton", Button.class).fire();
                Parent entry = stage.getScene().getRoot();
                assertTrue(control(entry, "#generatedSourceButton", RadioButton.class).isSelected());
                assertEquals("10", control(entry, "#questionCountLabel", Label.class).getText());
                control(entry, "#authoredSourceButton", RadioButton.class).fire();
                ListView<?> publications = control(entry, "#publishedAssessmentList", ListView.class);
                assertTrue(publications.getItems().contains(authoredPublication));
                publications.getSelectionModel().select(publications.getItems().indexOf(publication));
                assertEquals("5", control(entry, "#questionCountLabel", Label.class).getText());
                assertTrue(control(entry, "#policySummaryLabel", Label.class).getText()
                        .contains(RESOURCES.getString("examination.source.HYBRID")));
                control(entry, "#startExaminationButton", Button.class).fire();
                assertEquals(5, coordinator.session().orElseThrow().questions().size());
                assertEquals(2, coordinator.executionDescriptor().orElseThrow().questionVersionMapping().size());
            });
            for (int index = 0; index < 5; index++) {
                onFxThread(() -> {
                    Parent question = stageReference.get().getScene().getRoot();
                    question.applyCss();
                    question.layout();
                    assertTrue(control(question, "#remainingTimeLabel", Label.class).isVisible());
                    selectQuestionOption(question, coordinator.currentQuestion().correctAnswerId());
                });
                // Native generated images settle asynchronously; do not fire disabled actions.
                awaitFxCondition(() -> !control(stageReference.get().getScene().getRoot(),
                        "#submitButton", Button.class).isDisabled());
                onFxThread(() -> {
                    Parent question = stageReference.get().getScene().getRoot();
                    control(question, "#submitButton", Button.class).fire();
                    assertFalse(control(question, "#feedbackLabel", Label.class).isVisible());
                    control(question, "#nextButton", Button.class).fire();
                });
            }
            onFxThread(() -> {
                Stage stage = stageReference.get();
                var publication = publicationReference.get();
                Parent result = stage.getScene().getRoot();
                assertEquals("5", control(result, "#correctCountLabel", Label.class).getText());
                assertEquals(RESOURCES.getString("examination.result.passed"),
                        control(result, "#passOutcomeLabel", Label.class).getText());
                var saved = application.resultRepository().findById(1800).orElseThrow();
                assertEquals(ua.passporttrainer.model.AssessmentSource.HYBRID, saved.assessmentSource());
                assertEquals(publication.versionId(), saved.assessmentProvenance().orElseThrow().versionId());
                assertNull(saved.userId());
                control(result, "#newExaminationButton", Button.class).fire();
                Parent generatedEntry = stage.getScene().getRoot();
                control(generatedEntry, "#generatedSourceButton", RadioButton.class).fire();
                control(generatedEntry, "#startExaminationButton", Button.class).fire();
                assertEquals(10, coordinator.session().orElseThrow().questions().size());
                assertEquals(ua.passporttrainer.model.AssessmentSource.GENERATED,
                        coordinator.executionDescriptor().orElseThrow().source());
                assertTrue(coordinator.deadline().isEmpty());
            });
        } finally {
            onFxThread(() -> {
                if (stageReference.get() != null) stageReference.get().close();
            });
        }
    }

    @Test
    void anonymousTimedAuthoredExaminationKeepsDeadlineAcrossViewRefreshAndPersistsTimeout() throws Exception {
        Path root = temporaryDirectory.resolve("timed-authored-examination");
        var application = AuthoredRuntimeTestSupport.open(root);
        var publication = publishExamination(application, AuthoredRuntimeTestSupport.questions(application, 2),
                Optional.of(Duration.ofSeconds(5)), OptionalInt.of(50));
        application.currentUserSession().logout();
        Instant start = Instant.parse("2030-01-01T00:00:00Z");
        var clock = new MutableClock(start);
        ExaminationUi ui = openExaminationUi(root, application, clock);
        AtomicReference<QuestionController> controller = new AtomicReference<>();
        try {
            onFxThread(() -> {
                Parent entry = ui.stage().getScene().getRoot();
                control(entry, "#authoredSourceButton", RadioButton.class).fire();
                control(entry, "#publishedAssessmentList", ListView.class).getSelectionModel().select(0);
                control(entry, "#startExaminationButton", Button.class).fire();
                Parent firstQuestion = ui.stage().getScene().getRoot();
                firstQuestion.applyCss();
                firstQuestion.layout();
                assertEquals(start.plusSeconds(5), ui.coordinator().deadline().orElseThrow());
                assertEquals(MessageFormat.format(RESOURCES.getString("examination.remainingTime"), "0:05"),
                        control(firstQuestion, "#remainingTimeLabel", Label.class).getText());
                selectQuestionOption(firstQuestion, ui.coordinator().currentQuestion().correctAnswerId());
                control(firstQuestion, "#submitButton", Button.class).fire();
                control(firstQuestion, "#nextButton", Button.class).fire();
                clock.advance(Duration.ofSeconds(2));
                ui.navigation().replace(View.QUESTION, QuestionController.class, controller::set);
                Parent restored = ui.stage().getScene().getRoot();
                assertNotSame(firstQuestion, restored);
                assertEquals(start.plusSeconds(5), ui.coordinator().deadline().orElseThrow());
                assertEquals(MessageFormat.format(RESOURCES.getString("examination.remainingTime"), "0:03"),
                        control(restored, "#remainingTimeLabel", Label.class).getText());
                clock.advance(Duration.ofSeconds(3));
                controller.get().refreshRemainingTime();
                Parent result = ui.stage().getScene().getRoot();
                assertNotSame(restored, result);
                assertEquals("1", control(result, "#correctCountLabel", Label.class).getText());
                assertEquals("1", control(result, "#incorrectCountLabel", Label.class).getText());
                assertEquals("2", control(result, "#totalCountLabel", Label.class).getText());
                assertEquals(RESOURCES.getString("examination.result.passed"),
                        control(result, "#passOutcomeLabel", Label.class).getText());
                assertTrue(control(result, "#timeoutLabel", Label.class).isVisible());
                assertEquals(ua.passporttrainer.model.QuizCompletionReason.TIMED_OUT,
                        ui.coordinator().completion().orElseThrow().reason());
                var saved = application.resultRepository().findById(ui.coordinator().session().orElseThrow().id())
                        .orElseThrow();
                assertNull(saved.userId());
                assertEquals(publication.versionId(), saved.assessmentProvenance().orElseThrow().versionId());
                assertEquals(start.plusSeconds(5), saved.completedAt());
                controller.get().refreshRemainingTime();
                assertSame(result, ui.stage().getScene().getRoot());
                assertEquals(saved, application.resultRepository().findById(saved.id()).orElseThrow());
            });
        } finally {
            onFxThread(ui.stage()::close);
        }
    }

    @Test
    void authoredEntryRetainsExactSelectionAndLocalizesStaleMediaAndArchiveFailures() throws Exception {
        Path root = temporaryDirectory.resolve("authored-start-failures");
        var application = AuthoredRuntimeTestSupport.open(root);
        var administrator = application.currentUserSession().current().orElseThrow();
        var media = application.adminMediaService().importImage(
                AuthoredRuntimeTestSupport.image(root.resolve("source.png")));
        Path managedFile = application.managedMediaResolver().resolve(media,
                ua.passporttrainer.media.ManagedMediaResolver.ChecksumPolicy.TRUST_IMMUTABLE_STORAGE);
        var question = AuthoredRuntimeTestSupport.question(application, "Required image",
                AuthoredQuestionType.IMAGE_BASED, Optional.of(media.mediaId()), Optional.empty());
        var publication = publishExamination(application, List.of(question),
                Optional.empty(), OptionalInt.empty());
        application.currentUserSession().logout();
        ExaminationUi ui = openExaminationUi(root, application,
                new MutableClock(Instant.parse("2030-01-01T00:00:00Z")));
        try {
            onFxThread(() -> {
                Parent entry = ui.stage().getScene().getRoot();
                control(entry, "#authoredSourceButton", RadioButton.class).fire();
                ListView<?> list = control(entry, "#publishedAssessmentList", ListView.class);
                list.getSelectionModel().select(0);
                application.currentUserSession().login(administrator);
                application.adminAssessmentService().createNextDraft(publication.assessmentId());
                var newer = application.adminAssessmentService().publish(publication.assessmentId());
                application.currentUserSession().logout();
                control(entry, "#startExaminationButton", Button.class).fire();
                assertSame(entry, ui.stage().getScene().getRoot());
                assertEquals(RESOURCES.getString("examination.authored.error.stale"),
                        control(entry, "#errorLabel", Label.class).getText());
                assertTrue(ui.coordinator().session().isEmpty());
                control(entry, "#refreshAssessmentsButton", Button.class).fire();
                assertNull(list.getSelectionModel().getSelectedItem());
                assertTrue(control(entry, "#startExaminationButton", Button.class).isDisabled());
                assertEquals(List.of(newer), list.getItems());
                list.getSelectionModel().select(0);
                Files.write(managedFile, new byte[] {1, 2, 3});
                control(entry, "#startExaminationButton", Button.class).fire();
                assertEquals(RESOURCES.getString("examination.authored.error.checksum"),
                        control(entry, "#errorLabel", Label.class).getText());
                assertSame(entry, ui.stage().getScene().getRoot());
                Files.delete(managedFile);
                control(entry, "#startExaminationButton", Button.class).fire();
                assertEquals(RESOURCES.getString("examination.authored.error.mediaMissing"),
                        control(entry, "#errorLabel", Label.class).getText());
                application.currentUserSession().login(administrator);
                application.adminAssessmentService().archiveAssessment(publication.assessmentId());
                application.currentUserSession().logout();
                control(entry, "#startExaminationButton", Button.class).fire();
                assertEquals(RESOURCES.getString("examination.authored.error.archived"),
                        control(entry, "#errorLabel", Label.class).getText());
                assertTrue(ui.coordinator().session().isEmpty());
                assertTrue(ui.coordinator().executionDescriptor().isEmpty());
                control(entry, "#refreshAssessmentsButton", Button.class).fire();
                assertTrue(list.getItems().isEmpty());
                assertTrue(control(entry, "#startExaminationButton", Button.class).isDisabled());
            });
        } finally {
            onFxThread(ui.stage()::close);
        }
    }

    @Test
    void authoredEntryLocalizesQueryAndProvisioningOutagesWithoutStartingAnotherSource() throws Exception {
        Path root = temporaryDirectory.resolve("authored-entry-outage");
        var application = ua.passporttrainer.service.AuthoredRuntimeTestSupport.open(root);
        var publication = publishExamination(application,
                ua.passporttrainer.service.AuthoredRuntimeTestSupport.questions(application, 1),
                Optional.empty(), OptionalInt.empty());
        application.currentUserSession().logout();
        var connections = new SQLiteConnectionProvider(root.resolve("application.sqlite"));
        var repository = new ua.passporttrainer.repository.sqlite.SQLiteAssessmentRepository(connections);
        AtomicBoolean unavailable = new AtomicBoolean(true);
        String privateDetail = "private-storage-" + java.util.UUID.randomUUID();
        String privateCause = "private-assessment-" + java.util.UUID.randomUUID();
        var failingRepository = (ua.passporttrainer.repository.AssessmentRepository)
                java.lang.reflect.Proxy.newProxyInstance(
                        ua.passporttrainer.repository.AssessmentRepository.class.getClassLoader(),
                        new Class<?>[] {ua.passporttrainer.repository.AssessmentRepository.class},
                        (proxy, method, arguments) -> {
                            if (unavailable.get()) {
                                throw new RepositoryAccessException(privateDetail, new SQLException(privateCause));
                            }
                            try {
                                return method.invoke(repository, arguments);
                            } catch (java.lang.reflect.InvocationTargetException failure) {
                                throw failure.getCause();
                            }
                        });
        var query = new PublishedAssessmentQueryService(failingRepository,
                new ua.passporttrainer.repository.sqlite.SQLiteQuestionVersionRepository(connections));
        var diagnostics = new ByteArrayOutputStream();
        var warningRecorded = new AtomicBoolean();
        var logger = Logger.getLogger(StartController.class.getName());
        var capture = new StreamHandler(diagnostics, new SimpleFormatter());
        capture.setFilter(record -> {
            if (record.getLevel().intValue() >= Level.WARNING.intValue()) warningRecorded.set(true);
            return true;
        });
        boolean parentHandlers = logger.getUseParentHandlers();
        logger.addHandler(capture);
        logger.setUseParentHandlers(false);
        ExaminationUi ui;
        try {
            ui = openExaminationUi(root, application,
                    new MutableClock(Instant.parse("2030-01-01T00:00:00Z")), query);
        } finally {
            capture.flush();
            logger.removeHandler(capture);
            logger.setUseParentHandlers(parentHandlers);
            capture.close();
        }
        try {
            assertTrue(warningRecorded.get(), "Query outages must retain an operational warning");
            String logged = diagnostics.toString(StandardCharsets.UTF_8);
            assertFalse(logged.contains(privateDetail), "Diagnostics must not expose private storage details");
            assertFalse(logged.contains(privateCause), "Diagnostics must not expose nested private causes");
            onFxThread(() -> {
                Parent entry = ui.stage().getScene().getRoot();
                control(entry, "#authoredSourceButton", RadioButton.class).fire();
                assertTrue(control(entry, "#startExaminationButton", Button.class).isDisabled());
                unavailable.set(false);
                control(entry, "#refreshAssessmentsButton", Button.class).fire();
                ListView<?> list = control(entry, "#publishedAssessmentList", ListView.class);
                assertEquals(List.of(publication), list.getItems());
                list.getSelectionModel().select(0);
                unavailable.set(true);
                control(entry, "#startExaminationButton", Button.class).fire();
                String displayed = control(entry, "#errorLabel", Label.class).getText();
                assertTrue(displayed.matches("(?s).*[А-Яа-яІіЇїЄє].*"), "A query outage must show a localized error");
                assertFalse(displayed.contains(privateDetail));
                assertFalse(displayed.contains(privateCause));
                assertSame(entry, ui.stage().getScene().getRoot());
                assertTrue(ui.coordinator().session().isEmpty());
                assertTrue(ui.coordinator().executionDescriptor().isEmpty());
            });
        } finally {
            onFxThread(ui.stage()::close);
        }
    }

    @Test
    void authoredFoundationRendersTextAndSimultaneousMediaWithoutExaminationDisclosure() throws Exception {
        Path fixtureRoot = temporaryDirectory.resolve("authored-runtime");
        var application = ua.passporttrainer.service.AuthoredRuntimeTestSupport.open(fixtureRoot);
        var media = application.adminMediaService().importImage(
                ua.passporttrainer.service.AuthoredRuntimeTestSupport.image(fixtureRoot.resolve("source.png"))
        );
        var text = ua.passporttrainer.service.AuthoredRuntimeTestSupport.question(
                application, "Authored text prompt", AuthoredQuestionType.THEORETICAL,
                Optional.empty(), Optional.empty()
        );
        var image = ua.passporttrainer.service.AuthoredRuntimeTestSupport.question(
                application, "Authored image prompt", AuthoredQuestionType.IMAGE_BASED,
                Optional.of(media.mediaId()), Optional.of(media.mediaId())
        );
        var version = ua.passporttrainer.service.AuthoredRuntimeTestSupport.publish(
                application, List.of(text, image)
        );
        Path cataloguePath = fixtureRoot.resolve("catalogue.sqlite");
        CatalogueTestSupport.importCatalogue(cataloguePath);
        var catalogue = CatalogueApplicationContext.openReadOnly(cataloguePath);
        var locator = new FileSystemPassportImageLocator(fixtureRoot);
        var generatedProvider = new GeneratedQuestionSetProvider(catalogue.quizGenerationService());
        var authoredProvider = new AuthoredQuestionSetProvider(application.publishedAssessmentQueryService(),
                application.mediaRepository(), application.managedMediaResolver(), locator);
        var provider = new RoutingQuestionSetProvider(generatedProvider, authoredProvider,
                new ua.passporttrainer.service.HybridQuestionSetProvider(application.publishedAssessmentQueryService(),
                        authoredProvider, generatedProvider));
        var coordinator = new QuizSessionCoordinator(
                provider, new QuizSessionLifecycleService(Clock.systemUTC()), () -> 0L, () -> 800L, () -> 25L
        );
        coordinator.configure(new ua.passporttrainer.model.QuizExecutionConfiguration(
                QuizMode.EXAMINATION, new ua.passporttrainer.model.PublishedAssessmentExecutionDefinition(
                        version.assessmentId(), version.versionId()
                )
        ));
        coordinator.start(); // Foundation fixture only: no authored selection or start UI.
        AtomicReference<Stage> stageReference = new AtomicReference<>();
        AtomicReference<Parent> rootReference = new AtomicReference<>();
        try {
            onFxThread(() -> {
                Stage stage = new Stage();
                stageReference.set(stage);
                var factory = ApplicationControllerFactory.available(catalogue, coordinator, application.examResultService(), application.accountSessionService(), application.currentUserResultsService(), application.publishedAssessmentQueryService(), Optional.empty(), Optional.empty(),
                locator, mode -> true, RESOURCES);
                var navigation = new NavigationService(stage, RESOURCES, factory);
                navigation.show(View.QUESTION);
                stage.setWidth(900);
                stage.setHeight(720);
                stage.show();
                Parent root = stage.getScene().getRoot();
                rootReference.set(root);
                assertFalse(control(root, "#subjectImagePane", StackPane.class).isVisible());
                assertEquals(4, questionOptions(root).size());
                assertFalse(control(root, "#feedbackLabel", Label.class).isVisible());
                selectQuestionOption(root, coordinator.currentQuestion().correctAnswerId());
                control(root, "#submitButton", Button.class).fire();
                assertFalse(control(root, "#feedbackLabel", Label.class).isVisible());
                control(root, "#nextButton", Button.class).fire();
            });
            awaitFxCondition(() -> rootReference.get().lookupAll(".question-option").size() == 4
                    && !control(rootReference.get(), "#subjectLoadingIndicator",
                            javafx.scene.control.ProgressIndicator.class).isVisible()
                    && rootReference.get().lookupAll(".question-option-image").stream()
                            .flatMap(node -> ((StackPane) node).getChildren().stream())
                            .filter(javafx.scene.control.ProgressIndicator.class::isInstance)
                            .noneMatch(javafx.scene.Node::isVisible));
            onFxThread(() -> {
                Parent root = rootReference.get();
                ImageView subject = control(root, "#subjectImageView", ImageView.class);
                assertTrue(subject.isVisible());
                assertEquals(3.0, subject.getImage().getWidth());
                assertFalse(subject.getImage().isError());
                var options = questionOptions(root);
                assertEquals(List.of("Alpha", "Beta", "Delta", "Gamma"),
                        root.lookupAll(".image-option-label").stream().map(Label.class::cast)
                                .map(Label::getText).sorted().toList());
                assertEquals(2, root.lookupAll(".question-option-image").size());
                assertFalse(control(root, "#errorLabel", Label.class).isVisible());
                selectQuestionOption(root, coordinator.currentQuestion().correctAnswerId());
                assertFalse(control(root, "#submitButton", Button.class).isDisabled());
                control(root, "#submitButton", Button.class).fire();
                assertFalse(control(root, "#feedbackLabel", Label.class).isVisible());
                assertTrue(coordinator.visibleScore().isEmpty());
                // Leave result/start UX to 14F.3; inspect foundation completion/provenance only.
                var completed = coordinator.complete();
                assertEquals(2, completed.answers().size());
                assertEquals(ua.passporttrainer.model.AssessmentSource.AUTHORED,
                        coordinator.executionDescriptor().orElseThrow().source());
            });
        } finally {
            if (stageReference.get() != null) {
                onFxThread(stageReference.get()::close);
            }
        }
    }

    @Test
    void firstRunCreatesAdministratorThenOrdinaryUserThroughAccountUi() throws Exception {
        Path catalogueDatabase = temporaryDirectory.resolve("first-run-catalogue.sqlite");
        Path applicationDatabase = temporaryDirectory.resolve("first-run-application.sqlite");
        CatalogueTestSupport.importCatalogue(catalogueDatabase);
        CatalogueApplicationContext catalogue =
                CatalogueApplicationContext.openReadOnly(catalogueDatabase);
        ApplicationDatabaseContext application =
                ApplicationDatabaseContext.open(applicationDatabase);
        QuizSessionCoordinator coordinator = sessionCoordinator(
                catalogue,
                () -> application.currentUserSession().currentUserIdOr(
                        QuizSessionCoordinator.ANONYMOUS_USER_ID
                )
        );

        onFxThread(() -> {
            Stage stage = new Stage();
            try {
                ApplicationControllerFactory factory = ApplicationControllerFactory.available(catalogue, coordinator, application.examResultService(), application.accountSessionService(), application.currentUserResultsService(), application.publishedAssessmentQueryService(), Optional.empty(),
                new FileSystemPassportImageLocator(temporaryDirectory),
                ignored -> true,
                RESOURCES);
                NavigationService navigation = new NavigationService(stage, RESOURCES, factory);
                navigation.show(
                        application.accountSessionService().initialAdministratorRequired()
                                ? View.FIRST_RUN_ADMINISTRATOR
                                : View.LOGIN
                );
                stage.show();

                Parent setupRoot = stage.getScene().getRoot();
                assertNotNull(setupRoot.lookup("#createAdministratorButton"));
                control(setupRoot, "#usernameField", TextField.class).setText("  ＡDMIN  ");
                control(setupRoot, "#displayNameField", TextField.class)
                        .setText("Local Administrator");
                PasswordField password = control(
                        setupRoot, "#passwordField", PasswordField.class
                );
                PasswordField confirmation = control(
                        setupRoot, "#passwordConfirmationField", PasswordField.class
                );
                password.setText("correct password");
                confirmation.setText("correct password");
                control(setupRoot, "#createAdministratorButton", Button.class).fire();

                Parent startRoot = stage.getScene().getRoot();
                AuthenticatedUser administrator =
                        application.accountSessionService().currentUser().orElseThrow();
                assertEquals(UserRole.ADMIN, administrator.role());
                assertEquals("admin", administrator.username());
                assertEquals(
                        MessageFormat.format(
                                RESOURCES.getString("account.currentUser"),
                                "Local Administrator",
                                RESOURCES.getString("account.role.ADMIN")
                        ),
                        control(startRoot, "#currentUserLabel", Label.class).getText()
                );
                assertTrue(password.getText().isEmpty());
                assertTrue(confirmation.getText().isEmpty());
                assertFalse(navigation.canGoBack());
                User persistedAdministrator = application.userRepository()
                        .findById(administrator.id()).orElseThrow();
                assertNotEquals("correct password", persistedAdministrator.passwordHash());

                control(startRoot, "#switchUserButton", Button.class).fire();
                assertTrue(application.accountSessionService().currentUser().isEmpty());
                Parent loginRoot = stage.getScene().getRoot();
                assertNotNull(loginRoot.lookup("#loginButton"));
                control(loginRoot, "#createAccountButton", Button.class).fire();

                Parent creationRoot = stage.getScene().getRoot();
                control(creationRoot, "#usernameField", TextField.class).setText("learner");
                control(creationRoot, "#displayNameField", TextField.class).setText("Learner");
                control(creationRoot, "#passwordField", PasswordField.class)
                        .setText("learner password");
                control(creationRoot, "#passwordConfirmationField", PasswordField.class)
                        .setText("learner password");
                control(creationRoot, "#createUserButton", Button.class).fire();

                AuthenticatedUser ordinary =
                        application.accountSessionService().currentUser().orElseThrow();
                assertEquals(UserRole.USER, ordinary.role());
                assertEquals(
                        UserRole.USER,
                        application.userRepository().findById(ordinary.id()).orElseThrow().role()
                );
            } finally {
                stage.close();
            }
        });
    }

    @Test
    void administratorAndUserLoginOpenOwnEmptyResults() throws Exception {
        Path catalogueDatabase = temporaryDirectory.resolve("empty-results-catalogue.sqlite");
        Path applicationDatabase = temporaryDirectory.resolve("empty-results-application.sqlite");
        CatalogueTestSupport.importCatalogue(catalogueDatabase);
        CatalogueApplicationContext catalogue =
                CatalogueApplicationContext.openReadOnly(catalogueDatabase);
        ApplicationDatabaseContext application =
                ApplicationDatabaseContext.open(applicationDatabase);
        char[] password = "correct password".toCharArray();
        application.userAccountService().createInitialAdministrator(
                "admin", "Administrator", password, password
        );
        application.userAccountService().createOrdinaryAccount(
                "learner", "Learner", password, password
        );
        QuizSessionCoordinator coordinator = sessionCoordinator(
                catalogue,
                () -> application.currentUserSession().currentUserIdOr(
                        QuizSessionCoordinator.ANONYMOUS_USER_ID
                )
        );

        onFxThread(() -> {
            Stage stage = new Stage();
            try {
                ApplicationControllerFactory factory = ApplicationControllerFactory.available(catalogue, coordinator, application.examResultService(), application.accountSessionService(), application.currentUserResultsService(), application.publishedAssessmentQueryService(), Optional.empty(),
                new FileSystemPassportImageLocator(temporaryDirectory),
                ignored -> true,
                RESOURCES);
                NavigationService navigation = new NavigationService(stage, RESOURCES, factory);
                navigation.show(View.LOGIN);
                stage.show();

                Parent loginRoot = stage.getScene().getRoot();
                control(loginRoot, "#usernameField", TextField.class).setText("admin");
                control(loginRoot, "#passwordField", PasswordField.class)
                        .setText("correct password");
                control(loginRoot, "#loginButton", Button.class).fire();
                Parent adminStart = stage.getScene().getRoot();
                control(adminStart, "#resultsButton", Button.class).fire();
                Parent adminResults = stage.getScene().getRoot();
                assertEquals(
                        RESOURCES.getString("results.empty"),
                        control(adminResults, "#statusLabel", Label.class).getText()
                );
                assertEquals(
                        "0",
                        control(
                                adminResults, "#completedExaminationsLabel", Label.class
                        ).getText()
                );
                assertTrue(control(
                        adminResults, "#resultsTable", TableView.class
                ).getItems().isEmpty());
                control(adminResults, "#backButton", Button.class).fire();
                control(stage.getScene().getRoot(), "#switchUserButton", Button.class).fire();

                loginRoot = stage.getScene().getRoot();
                control(loginRoot, "#usernameField", TextField.class).setText("learner");
                control(loginRoot, "#passwordField", PasswordField.class)
                        .setText("correct password");
                control(loginRoot, "#loginButton", Button.class).fire();
                Parent userStart = stage.getScene().getRoot();
                control(userStart, "#resultsButton", Button.class).fire();
                Parent userResults = stage.getScene().getRoot();
                assertEquals(
                        RESOURCES.getString("results.empty"),
                        control(userResults, "#statusLabel", Label.class).getText()
                );
                assertEquals(
                        "0",
                        control(
                                userResults, "#completedExaminationsLabel", Label.class
                        ).getText()
                );
                assertTrue(control(
                        userResults, "#resultsTable", TableView.class
                ).getItems().isEmpty());
            } finally {
                stage.close();
            }
        });
    }

    @Test
    void anonymousThenLoginCompletesUserOwnedExaminationAndLogsOut() throws Exception {
        Path catalogueDatabase = temporaryDirectory.resolve("login-exam-catalogue.sqlite");
        Path applicationDatabase = temporaryDirectory.resolve("login-exam-application.sqlite");
        CatalogueTestSupport.importCatalogue(catalogueDatabase);
        CatalogueApplicationContext catalogue =
                CatalogueApplicationContext.openReadOnly(catalogueDatabase);
        ApplicationDatabaseContext application =
                ApplicationDatabaseContext.open(applicationDatabase);
        char[] password = "correct password".toCharArray();
        application.userAccountService().createInitialAdministrator(
                "admin", "Administrator", password, password
        );
        AuthenticatedUser examiner = application.userAccountService().createOrdinaryAccount(
                "examiner", "Examiner", password, password
        );
        QuizSessionCoordinator coordinator = sessionCoordinator(
                catalogue,
                () -> application.currentUserSession().currentUserIdOr(
                        QuizSessionCoordinator.ANONYMOUS_USER_ID
                )
        );
        AtomicReference<Stage> stageReference = new AtomicReference<>();
        AtomicReference<Parent> questionRootReference = new AtomicReference<>();

        onFxThread(() -> {
            Stage stage = new Stage();
            stageReference.set(stage);
            ApplicationControllerFactory factory = ApplicationControllerFactory.available(catalogue, coordinator, application.examResultService(), application.accountSessionService(), application.currentUserResultsService(), application.publishedAssessmentQueryService(), Optional.empty(),
            new FileSystemPassportImageLocator(
                    Path.of("Зразки паспортних документів")
            ),
            ignored -> true,
            RESOURCES);
            NavigationService navigation = new NavigationService(stage, RESOURCES, factory);
            navigation.show(View.LOGIN);
            stage.show();

            Parent loginRoot = stage.getScene().getRoot();
            control(loginRoot, "#anonymousButton", Button.class).fire();
            Parent anonymousRoot = stage.getScene().getRoot();
            assertEquals(
                    RESOURCES.getString("account.currentAnonymous"),
                    control(anonymousRoot, "#currentUserLabel", Label.class).getText()
            );
            assertTrue(application.accountSessionService().currentUser().isEmpty());
            control(anonymousRoot, "#resultsButton", Button.class).fire();
            Parent guestResults = stage.getScene().getRoot();
            assertEquals(
                    RESOURCES.getString("results.guest"),
                    control(guestResults, "#statusLabel", Label.class).getText()
            );
            assertTrue(control(
                    guestResults, "#resultsTable", TableView.class
            ).getItems().isEmpty());
            control(guestResults, "#backButton", Button.class).fire();
            anonymousRoot = stage.getScene().getRoot();
            control(anonymousRoot, "#switchUserButton", Button.class).fire();

            loginRoot = stage.getScene().getRoot();
            control(loginRoot, "#usernameField", TextField.class).setText("examiner");
            PasswordField passwordField = control(
                    loginRoot, "#passwordField", PasswordField.class
            );
            passwordField.setText("wrong password");
            control(loginRoot, "#loginButton", Button.class).fire();
            assertEquals(
                    RESOURCES.getString("login.error.invalidCredentials"),
                    control(loginRoot, "#errorLabel", Label.class).getText()
            );
            assertTrue(passwordField.getText().isEmpty());
            assertTrue(application.accountSessionService().currentUser().isEmpty());

            passwordField.setText("correct password");
            control(loginRoot, "#loginButton", Button.class).fire();
            Parent startRoot = stage.getScene().getRoot();
            assertEquals(examiner, application.accountSessionService().currentUser().orElseThrow());
            control(startRoot, "#modeSelectionButton", Button.class).fire();
            Parent modeRoot = stage.getScene().getRoot();
            control(modeRoot, "#examinationButton", Button.class).fire();
            Parent confirmationRoot = stage.getScene().getRoot();
            control(confirmationRoot, "#startExaminationButton", Button.class).fire();

            Parent questionRoot = stage.getScene().getRoot();
            questionRootReference.set(questionRoot);
            assertEquals(examiner.id(), coordinator.session().orElseThrow().userId());
            selectQuestionOption(questionRoot, coordinator.currentQuestion().correctAnswerId());
        });

        for (int index = 0; index < 10; index++) {
            awaitFxCondition(() -> !control(
                    questionRootReference.get(), "#submitButton", Button.class
            ).isDisabled());
            int questionIndex = index;
            onFxThread(() -> {
                Parent questionRoot = questionRootReference.get();
                control(questionRoot, "#submitButton", Button.class).fire();
                control(questionRoot, "#nextButton", Button.class).fire();
                if (questionIndex < 9) {
                    selectQuestionOption(
                            questionRoot,
                            coordinator.currentQuestion().correctAnswerId()
                    );
                }
            });
        }

        onFxThread(() -> {
            Stage stage = stageReference.get();
            Parent resultRoot = stage.getScene().getRoot();
            assertNotNull(resultRoot.lookup("#mainMenuButton"));
            List<ExamResult> persisted =
                    application.resultRepository().findByUserId(examiner.id());
            assertEquals(1, persisted.size());
            assertEquals(examiner.id(), persisted.getFirst().userId());

            control(resultRoot, "#mainMenuButton", Button.class).fire();
            Parent startRoot = stage.getScene().getRoot();
            control(startRoot, "#resultsButton", Button.class).fire();
            Parent historyRoot = stage.getScene().getRoot();
            TableView<?> historyTable = control(
                    historyRoot, "#resultsTable", TableView.class
            );
            assertEquals(1, historyTable.getItems().size());
            ResultHistoryItemPresentation historyItem =
                    (ResultHistoryItemPresentation) historyTable.getItems().getFirst();
            assertAll(
                    () -> assertEquals("Екзамен · згенерований", historyItem.assessment()),
                    () -> assertEquals("10", historyItem.totalQuestions()),
                    () -> assertEquals("10", historyItem.correctAnswers()),
                    () -> assertEquals("100%", historyItem.percentage()),
                    () -> assertEquals("0 с", historyItem.duration()),
                    () -> assertFalse(historyItem.completedAt().isBlank()),
                    () -> assertEquals(
                            "1",
                            control(
                                    historyRoot,
                                    "#completedExaminationsLabel",
                                    Label.class
                            ).getText()
                    ),
                    () -> assertEquals(
                            "100%",
                            control(
                                    historyRoot, "#averagePercentageLabel", Label.class
                            ).getText()
                    ),
                    () -> assertEquals(
                            "100%",
                            control(
                                    historyRoot, "#bestPercentageLabel", Label.class
                            ).getText()
                    ),
                    () -> assertEquals(
                            "10",
                            control(historyRoot, "#totalAnsweredLabel", Label.class).getText()
                    ),
                    () -> assertEquals(
                            "10",
                            control(historyRoot, "#totalCorrectLabel", Label.class).getText()
                    )
            );
            control(historyRoot, "#backButton", Button.class).fire();
            startRoot = stage.getScene().getRoot();
            control(startRoot, "#logoutButton", Button.class).fire();

            assertNotNull(stage.getScene().getRoot().lookup("#loginButton"));
            assertTrue(application.accountSessionService().currentUser().isEmpty());
            assertEquals(
                    examiner.id(),
                    application.resultRepository().findByUserId(examiner.id())
                            .getFirst().userId()
            );
            stage.close();
        });
    }

    @Test
    void activeQuizLogoutCancelPreservesIdentityAndConfirmAbandons() throws Exception {
        Path database = temporaryDirectory.resolve("account-exit-catalogue.sqlite");
        CatalogueTestSupport.importCatalogue(database);
        CatalogueApplicationContext catalogue = CatalogueApplicationContext.openReadOnly(database);
        AccountSessionService accountAccess = accountSessionService();
        AuthenticatedUser principal = accountAccess.createInitialAdministratorAndLogin(
                "admin", "Administrator",
                "correct password".toCharArray(), "correct password".toCharArray()
        );
        QuizSessionCoordinator coordinator = sessionCoordinator(
                catalogue,
                () -> accountAccess.currentUser()
                        .map(AuthenticatedUser::id)
                        .orElse(QuizSessionCoordinator.ANONYMOUS_USER_ID)
        );
        Deque<Boolean> confirmations = new ArrayDeque<>(List.of(false, true));

        onFxThread(() -> {
            Stage stage = new Stage();
            try {
                NavigationService navigation = new NavigationService(
                        stage,
                        RESOURCES,
                        ApplicationControllerFactory.available(catalogue, coordinator, examResultService(), accountAccess, currentUserResultsService(), publishedAssessmentQueryService(), Optional.empty(),
                        new FileSystemPassportImageLocator(
                                Path.of("Зразки паспортних документів")
                        ),
                        ignored -> confirmations.removeFirst(),
                        RESOURCES)
                );
                navigation.show(View.MODE_SELECTION);
                stage.show();
                control(
                        stage.getScene().getRoot(), "#examinationButton", Button.class
                ).fire();
                control(
                        stage.getScene().getRoot(), "#startExaminationButton", Button.class
                ).fire();
                Parent questionRoot = stage.getScene().getRoot();
                long sessionId = coordinator.session().orElseThrow().id();

                control(questionRoot, "#logoutButton", Button.class).fire();
                assertSame(questionRoot, stage.getScene().getRoot());
                assertEquals(sessionId, coordinator.session().orElseThrow().id());
                assertEquals(principal, accountAccess.currentUser().orElseThrow());

                control(questionRoot, "#logoutButton", Button.class).fire();
                assertNotNull(stage.getScene().getRoot().lookup("#loginButton"));
                assertTrue(coordinator.session().isEmpty());
                assertEquals(QuizSessionLifecycle.CREATED, coordinator.lifecycle().orElseThrow());
                assertTrue(accountAccess.currentUser().isEmpty());
                assertFalse(navigation.canGoBack());
                assertTrue(confirmations.isEmpty());
            } finally {
                stage.close();
            }
        });
    }

    @Test
    void opensCatalogueDocumentsAndImageDetailsThenNavigatesBack() throws Exception {
        Path database = temporaryDirectory.resolve("catalogue-ui.sqlite");
        CatalogueTestSupport.importCatalogue(database);
        CatalogueApplicationContext context = CatalogueApplicationContext.openReadOnly(database);
        CountDownLatch imageFinished = new CountDownLatch(1);
        AtomicReference<Throwable> imageFailure = new AtomicReference<>();
        AtomicReference<OpenFlow> flowReference = new AtomicReference<>();

        onFxThread(() -> {
            Stage stage = new Stage();
            try {
                ApplicationControllerFactory factory = ApplicationControllerFactory.available(context, sessionCoordinator(context), examResultService(), accountSessionService(), currentUserResultsService(), publishedAssessmentQueryService(), Optional.empty(),
                new FileSystemPassportImageLocator(
                        Path.of("Зразки паспортних документів")
                ),
                ignored -> true,
                RESOURCES);
                NavigationService navigation = new NavigationService(stage, RESOURCES, factory);
                navigation.show(View.START);
                stage.show();

                Parent startRoot = stage.getScene().getRoot();
                Button catalogueButton = control(startRoot, "#catalogueButton", Button.class);
                assertFalse(catalogueButton.isDisabled());
                catalogueButton.fire();

                Parent catalogueRoot = stage.getScene().getRoot();
                ListView<?> continents = control(catalogueRoot, "#continentList", ListView.class);
                ListView<?> entities = control(catalogueRoot, "#entityList", ListView.class);
                assertEquals(7, continents.getItems().size());
                TextField search = control(catalogueRoot, "#searchField", TextField.class);
                search.setText("уКрАїНа");
                assertEquals(1, entities.getItems().size());
                assertEquals("Україна", ((Country) entities.getItems().getFirst()).displayName());
                search.clear();
                assertFalse(entities.getItems().isEmpty());
                entities.getSelectionModel().selectFirst();
                control(catalogueRoot, "#openButton", Button.class).fire();

                Parent passportRoot = stage.getScene().getRoot();
                ListView<?> documents = control(passportRoot, "#documentList", ListView.class);
                assertFalse(documents.getItems().isEmpty());
                control(passportRoot, "#openButton", Button.class).fire();

                Parent detailsRoot = stage.getScene().getRoot();
                ImageView imageView = control(detailsRoot, "#passportImageView", ImageView.class);
                Image image = imageView.getImage();
                assertNotNull(image);
                if (image.isError()) {
                    imageFailure.set(image.getException());
                    imageFinished.countDown();
                } else if (image.getProgress() >= 1.0) {
                    imageFinished.countDown();
                } else {
                    image.errorProperty().addListener((observable, previous, failed) -> {
                        if (failed) {
                            imageFailure.set(image.getException());
                            imageFinished.countDown();
                        }
                    });
                    image.progressProperty().addListener((observable, previous, progress) -> {
                        if (progress.doubleValue() >= 1.0) {
                            imageFinished.countDown();
                        }
                    });
                }
                flowReference.set(new OpenFlow(
                        stage, navigation, startRoot, catalogueRoot, passportRoot, detailsRoot, imageView
                ));
            } catch (Exception | Error failure) {
                stage.close();
                throw failure;
            }
        });

        OpenFlow flow = flowReference.get();
        try {
            assertTrue(imageFinished.await(10, TimeUnit.SECONDS), "Passport image did not finish loading");
            assertNull(imageFailure.get(), "Passport image failed to load");
            onFxThread(() -> {
                assertFalse(flow.imageView().getImage().isError());
                assertEquals(1.0, flow.imageView().getImage().getProgress());
                assertTrue(flow.navigation().canGoBack());

                flow.navigation().goBack();
                assertSame(flow.passportRoot(), flow.stage().getScene().getRoot());
                flow.navigation().goBack();
                assertSame(flow.catalogueRoot(), flow.stage().getScene().getRoot());
                flow.navigation().goBack();
                assertSame(flow.startRoot(), flow.stage().getScene().getRoot());
                assertFalse(flow.navigation().canGoBack());
            });
        } finally {
            onFxThread(flow.stage()::close);
        }
    }

    @Test
    void presentsMissingRecordsWithoutBreakingNavigation() throws Exception {
        Path database = temporaryDirectory.resolve("missing-records-ui.sqlite");
        CatalogueTestSupport.importCatalogue(database);
        CatalogueApplicationContext context = CatalogueApplicationContext.openReadOnly(database);

        onFxThread(() -> {
            Stage stage = new Stage();
            try {
                ApplicationControllerFactory factory = ApplicationControllerFactory.available(context, sessionCoordinator(context), examResultService(), accountSessionService(), currentUserResultsService(), publishedAssessmentQueryService(), Optional.empty(),
                new FileSystemPassportImageLocator(
                        Path.of("Зразки паспортних документів")
                ),
                ignored -> true,
                RESOURCES);
                NavigationService navigation = new NavigationService(stage, RESOURCES, factory);
                navigation.show(View.START);
                Parent startRoot = stage.getScene().getRoot();

                navigation.show(
                        View.PASSPORTS,
                        PassportListController.class,
                        controller -> controller.showCountry("entity:missing")
                );
                Parent passportRoot = stage.getScene().getRoot();
                assertEquals(
                        RESOURCES.getString("error.entityMissing"),
                        control(passportRoot, "#messageLabel", Label.class).getText()
                );
                assertTrue(control(passportRoot, "#documentList", ListView.class).getItems().isEmpty());
                navigation.goBack();
                assertSame(startRoot, stage.getScene().getRoot());

                navigation.show(
                        View.PASSPORT_DETAILS,
                        PassportDetailsController.class,
                        controller -> controller.showDocument("document:missing")
                );
                Parent detailsRoot = stage.getScene().getRoot();
                assertEquals(
                        RESOURCES.getString("error.documentMissing"),
                        control(detailsRoot, "#errorLabel", Label.class).getText()
                );
                navigation.goBack();
                assertSame(startRoot, stage.getScene().getRoot());
            } finally {
                stage.close();
            }
        });
    }

    @Test
    void presentsMissingImageFilesAsAUserVisibleError() throws Exception {
        Path database = temporaryDirectory.resolve("missing-image-ui.sqlite");
        CatalogueTestSupport.importCatalogue(database);
        CatalogueApplicationContext context = CatalogueApplicationContext.openReadOnly(database);
        String documentId = context.countryService().findAll().stream()
                .flatMap(country -> context.passportService().findByCountryId(country.id()).stream())
                .findFirst()
                .orElseThrow()
                .id();
        Path emptyAssetRoot = temporaryDirectory.resolve("empty-assets");

        onFxThread(() -> {
            Stage stage = new Stage();
            try {
                ApplicationControllerFactory factory = ApplicationControllerFactory.available(context, sessionCoordinator(context), examResultService(), accountSessionService(), currentUserResultsService(), publishedAssessmentQueryService(), Optional.empty(),
                new FileSystemPassportImageLocator(emptyAssetRoot),
                ignored -> true,
                RESOURCES);
                NavigationService navigation = new NavigationService(stage, RESOURCES, factory);
                navigation.show(
                        View.PASSPORT_DETAILS,
                        PassportDetailsController.class,
                        controller -> controller.showDocument(documentId)
                );

                Parent root = stage.getScene().getRoot();
                assertEquals(
                        RESOURCES.getString("error.imageMissing"),
                        control(root, "#errorLabel", Label.class).getText()
                );
                assertNull(control(root, "#passportImageView", ImageView.class).getImage());
            } finally {
                stage.close();
            }
        });
    }

    @Test
    void pagesThroughEveryImageWhenADocumentHasMultipleImages() throws Exception {
        Path database = temporaryDirectory.resolve("multiple-images-ui.sqlite");
        CatalogueTestSupport.importCatalogue(database);
        CatalogueApplicationContext baseContext = CatalogueApplicationContext.openReadOnly(database);
        PassportDocument sourceDocument = baseContext.countryService().findAll().stream()
                .flatMap(country -> baseContext.passportService().findByCountryId(country.id()).stream())
                .findFirst()
                .orElseThrow();
        PassportImage sourceImage = baseContext.passportService().findImages(sourceDocument.id()).getFirst();
        PassportDocument document = new PassportDocument(
                sourceDocument.id(),
                sourceDocument.countryId(),
                sourceDocument.documentType(),
                sourceDocument.title(),
                sourceDocument.variant(),
                sourceDocument.sourceRelativePath(),
                sourceDocument.reviewStatus(),
                2
        );
        PassportImage secondImage = new PassportImage(
                sourceImage.id() + ":second",
                sourceImage.passportDocumentId(),
                sourceImage.relativePath(),
                sourceImage.originalFileName(),
                sourceImage.mimeType(),
                sourceImage.width(),
                sourceImage.height(),
                sourceImage.fileSize(),
                sourceImage.sha256()
        );
        PassportService passportService = new PassportService(new PassportRepository() {
            @Override public List<ua.passporttrainer.model.LearningImage> findLearningImages() { return List.of(); }
            @Override
            public Optional<PassportDocument> findById(String id) {
                return document.id().equals(id) ? Optional.of(document) : Optional.empty();
            }

            @Override
            public List<PassportDocument> findByCountryId(String countryId) {
                return document.countryId().equals(countryId) ? List.of(document) : List.of();
            }

            @Override
            public List<PassportImage> findImagesByDocumentId(String passportDocumentId) {
                return document.id().equals(passportDocumentId)
                        ? List.of(sourceImage, secondImage)
                        : List.of();
            }

            @Override
            public List<QuizCandidate> findQuizEligibleCandidates() {
                return List.of();
            }
        });
        CatalogueApplicationContext context = new CatalogueApplicationContext(
                baseContext.continentService(),
                baseContext.countryService(),
                passportService,
                baseContext.learningService(),
                baseContext.quizGenerationService()
        );

        onFxThread(() -> {
            Stage stage = new Stage();
            try {
                ApplicationControllerFactory factory = ApplicationControllerFactory.available(context, sessionCoordinator(context), examResultService(), accountSessionService(), currentUserResultsService(), publishedAssessmentQueryService(), Optional.empty(),
                new FileSystemPassportImageLocator(
                        Path.of("Зразки паспортних документів")
                ),
                ignored -> true,
                RESOURCES);
                NavigationService navigation = new NavigationService(stage, RESOURCES, factory);
                navigation.show(
                        View.PASSPORT_DETAILS,
                        PassportDetailsController.class,
                        controller -> controller.showDocument(document.id())
                );

                Parent root = stage.getScene().getRoot();
                Button previous = control(root, "#previousButton", Button.class);
                Button next = control(root, "#nextButton", Button.class);
                Label counter = control(root, "#imageCounterLabel", Label.class);
                ImageView imageView = control(root, "#passportImageView", ImageView.class);
                Image firstImage = imageView.getImage();
                String firstIndicator = counter.getText();
                assertNotNull(firstImage);
                assertTrue(previous.isDisabled());
                assertFalse(next.isDisabled());

                next.fire();
                Image secondImageShown = imageView.getImage();
                assertNotNull(secondImageShown);
                assertNotSame(firstImage, secondImageShown);
                assertNotEquals(firstIndicator, counter.getText());
                assertFalse(previous.isDisabled());
                assertTrue(next.isDisabled());

                previous.fire();
                assertNotNull(imageView.getImage());
                assertNotSame(secondImageShown, imageView.getImage());
                assertEquals(firstIndicator, counter.getText());
                assertTrue(previous.isDisabled());
                assertFalse(next.isDisabled());
            } finally {
                stage.close();
            }
        });
    }

    @Test
    void browsesInteractiveMapFallbackListAndExistingPassportFlow() throws Exception {
        Path database = temporaryDirectory.resolve("world-map-ui.sqlite");
        CatalogueTestSupport.importCatalogue(database);
        CatalogueApplicationContext context = CatalogueApplicationContext.openReadOnly(database);

        onFxThread(() -> {
            Stage stage = new Stage();
            try {
                ApplicationControllerFactory factory = ApplicationControllerFactory.available(context, sessionCoordinator(context), examResultService(), accountSessionService(), currentUserResultsService(), publishedAssessmentQueryService(), Optional.empty(),
                new FileSystemPassportImageLocator(
                        Path.of("Зразки паспортних документів")
                ),
                ignored -> true,
                RESOURCES);
                NavigationService navigation = new NavigationService(stage, RESOURCES, factory);
                navigation.show(View.START);
                stage.show();

                Parent startRoot = stage.getScene().getRoot();
                Button mapButton = control(startRoot, "#mapButton", Button.class);
                assertFalse(mapButton.isDisabled());
                mapButton.fire();

                Parent mapRoot = stage.getScene().getRoot();
                mapRoot.applyCss();
                mapRoot.layout();
                StackPane mapHost = control(mapRoot, "#mapHost", StackPane.class);
                WorldMapPane mapPane = (WorldMapPane) mapHost.getChildren().getFirst();
                SVGPath ukraine = control(mapRoot, "#region-UKR", SVGPath.class);
                Bounds initialUkraineBounds = sceneBounds(ukraine);
                ListView<?> entities = control(mapRoot, "#entityList", ListView.class);
                TextField search = control(mapRoot, "#searchField", TextField.class);
                assertEquals(249, mapRoot.lookupAll(".map-region").size());
                assertEquals(139, entities.getItems().size());
                assertEquals(6, control(mapRoot, "#groupButtons", FlowPane.class).getChildren().size());
                assertTrue(mapPane.isFocusTraversable());
                assertEquals(RESOURCES.getString("map.searchPrompt"), search.getAccessibleText());
                assertTrue(ukraine.getAccessibleText().contains(
                        RESOURCES.getString("reviewStatus.VERIFIED")
                ));

                ToggleButton asia = control(mapRoot, "#mapGroup-ASIA", ToggleButton.class);
                asia.fire();
                assertTrue(asia.isSelected());
                assertTrue(entities.getItems().stream()
                        .map(Country.class::cast)
                        .anyMatch(country -> country.displayName().equals("Корея (неуточнено)")));

                control(mapRoot, "#resetMapButton", Button.class).fire();
                assertEquals(initialUkraineBounds.getWidth(), sceneBounds(ukraine).getWidth(), 0.001);
                search.setText(Normalizer.normalize("уКрАїНа", Normalizer.Form.NFD));
                assertEquals(1, entities.getItems().size());
                assertEquals("Україна", ((Country) entities.getItems().getFirst()).displayName());
                search.clear();

                ukraine.fireEvent(mouseEvent(MouseEvent.MOUSE_ENTERED, MouseButton.NONE, 0));
                assertTrue(ukraine.getPseudoClassStates().contains(PseudoClass.getPseudoClass("hovered")));
                ukraine.fireEvent(mouseEvent(MouseEvent.MOUSE_CLICKED, MouseButton.PRIMARY, 1));
                assertEquals(
                        "Україна",
                        ((Country) entities.getSelectionModel().getSelectedItem()).displayName()
                );
                assertTrue(ukraine.getPseudoClassStates().contains(PseudoClass.getPseudoClass("selected")));
                assertEquals(javafx.scene.AccessibleRole.BUTTON, ukraine.getAccessibleRole());

                double widthBeforeZoom = sceneBounds(ukraine).getWidth();
                control(mapRoot, "#zoomInButton", Button.class).fire();
                assertTrue(sceneBounds(ukraine).getWidth() > widthBeforeZoom);

                SVGPath cyprus = control(mapRoot, "#region-CYP", SVGPath.class);
                cyprus.fireEvent(new KeyEvent(
                        KeyEvent.KEY_PRESSED, "", "", KeyCode.ENTER, false, false, false, false
                ));
                assertEquals(
                        "Кіпр",
                        ((Country) entities.getSelectionModel().getSelectedItem()).displayName()
                );
                SVGPath aruba = control(mapRoot, "#region-ABW", SVGPath.class);
                aruba.fireEvent(mouseEvent(MouseEvent.MOUSE_CLICKED, MouseButton.PRIMARY, 1));
                assertEquals(
                        "Кіпр",
                        ((Country) entities.getSelectionModel().getSelectedItem()).displayName()
                );
                assertEquals(javafx.scene.AccessibleRole.NODE, aruba.getAccessibleRole());

                asia.fire();
                search.setText("Північний Кіпр");
                assertEquals(1, entities.getItems().size());
                entities.getSelectionModel().selectFirst();
                control(mapRoot, "#openButton", Button.class).fire();
                Parent passportsRoot = stage.getScene().getRoot();
                assertFalse(control(passportsRoot, "#documentList", ListView.class).getItems().isEmpty());
                navigation.goBack();
                assertSame(mapRoot, stage.getScene().getRoot());
            } finally {
                stage.close();
            }
        });
    }

    @Test
    void keepsDatelineGroupVisibleInteractiveAndNavigableAcrossTheFullFlow() throws Exception {
        Path database = temporaryDirectory.resolve("wrapped-map-ui.sqlite");
        CatalogueTestSupport.importCatalogue(database);
        CatalogueApplicationContext context = CatalogueApplicationContext.openReadOnly(database);

        onFxThread(() -> {
            Stage stage = new Stage();
            try {
                ApplicationControllerFactory factory = ApplicationControllerFactory.available(context, sessionCoordinator(context), examResultService(), accountSessionService(), currentUserResultsService(), publishedAssessmentQueryService(), Optional.empty(),
                new FileSystemPassportImageLocator(
                        Path.of("Зразки паспортних документів")
                ),
                ignored -> true,
                RESOURCES);
                NavigationService navigation = new NavigationService(stage, RESOURCES, factory);
                navigation.show(View.START);
                stage.show();

                Parent startRoot = stage.getScene().getRoot();
                control(startRoot, "#mapButton", Button.class).fire();
                Parent mapRoot = stage.getScene().getRoot();
                mapRoot.applyCss();
                mapRoot.layout();
                WorldMapPane mapPane = (WorldMapPane) control(
                        mapRoot, "#mapHost", StackPane.class
                ).getChildren().getFirst();
                ListView<?> entities = control(mapRoot, "#entityList", ListView.class);
                ToggleButton oceania = control(
                        mapRoot, "#mapGroup-AUSTRALIA_OCEANIA", ToggleButton.class
                );

                oceania.fire();
                mapRoot.applyCss();
                mapRoot.layout();

                Bounds viewport = mapPane.localToScene(mapPane.getLayoutBounds());
                assertContained(viewport, sceneBounds(control(
                        mapRoot, "#region-AUS", SVGPath.class
                )), "Australia");
                assertContained(viewport, sceneBounds(control(
                        mapRoot, "#wrapped-region-TON", SVGPath.class
                )), "Tonga");
                assertContained(viewport, sceneBounds(control(
                        mapRoot, "#wrapped-region-WSM", SVGPath.class
                )), "Samoa");
                assertVisibleGeometry(mapRoot, "#region-NZL", viewport, "New Zealand main geometry");
                assertVisibleGeometry(
                        mapRoot, "#wrapped-region-NZL", viewport, "New Zealand seam geometry"
                );
                assertVisibleGeometry(mapRoot, "#region-FSM", viewport, "Micronesia");
                assertVisibleGeometry(mapRoot, "#region-TUV", viewport, "Tuvalu");
                assertVisibleGeometry(mapRoot, "#region-PNG", viewport, "Papua New Guinea");

                mapPane.resize(640, 420);
                mapPane.layout();
                Bounds resizedViewport = mapPane.localToScene(mapPane.getLayoutBounds());
                SVGPath wrappedTonga = control(mapRoot, "#wrapped-region-TON", SVGPath.class);
                SVGPath wrappedSamoa = control(mapRoot, "#wrapped-region-WSM", SVGPath.class);
                assertContained(resizedViewport, sceneBounds(wrappedTonga), "Tonga after resize");
                assertContained(resizedViewport, sceneBounds(wrappedSamoa), "Samoa after resize");
                assertVisibleGeometry(
                        mapRoot, "#region-NZL", resizedViewport, "New Zealand after resize"
                );

                double tongaWidthBeforeZoom = sceneBounds(wrappedTonga).getWidth();
                control(mapRoot, "#zoomInButton", Button.class).fire();
                assertTrue(sceneBounds(wrappedTonga).getWidth() > tongaWidthBeforeZoom);
                double tongaXBeforePan = sceneBounds(wrappedTonga).getMinX();
                mapPane.fireEvent(new KeyEvent(
                        KeyEvent.KEY_PRESSED, "", "", KeyCode.RIGHT, false, false, false, false
                ));
                assertNotEquals(tongaXBeforePan, sceneBounds(wrappedTonga).getMinX());
                assertTrue(resizedViewport.intersects(sceneBounds(wrappedTonga)));

                wrappedSamoa.fireEvent(mouseEvent(
                        MouseEvent.MOUSE_CLICKED, MouseButton.PRIMARY, 1
                ));
                assertEquals(
                        "Самоа",
                        ((Country) entities.getSelectionModel().getSelectedItem()).displayName()
                );
                Country tonga = entities.getItems().stream()
                        .map(Country.class::cast)
                        .filter(country -> country.displayName().equals("Тонга"))
                        .findFirst()
                        .orElseThrow();
                entities.getSelectionModel().select(entities.getItems().indexOf(tonga));
                assertTrue(wrappedTonga.getPseudoClassStates().contains(
                        PseudoClass.getPseudoClass("selected")
                ));

                control(mapRoot, "#openButton", Button.class).fire();
                Parent passportsRoot = stage.getScene().getRoot();
                ListView<?> documents = control(passportsRoot, "#documentList", ListView.class);
                assertFalse(documents.getItems().isEmpty());
                documents.getSelectionModel().selectFirst();
                control(passportsRoot, "#openButton", Button.class).fire();
                Parent detailsRoot = stage.getScene().getRoot();
                assertNotNull(control(detailsRoot, "#passportImageView", ImageView.class));

                navigation.goBack();
                assertSame(passportsRoot, stage.getScene().getRoot());
                navigation.goBack();
                assertSame(mapRoot, stage.getScene().getRoot());
                assertTrue(oceania.isSelected());
                assertNotNull(mapRoot.lookup("#wrapped-region-TON"));

                control(mapRoot, "#resetMapButton", Button.class).fire();
                assertFalse(oceania.isSelected());
                assertNull(mapRoot.lookup("#wrapped-region-TON"));
                assertEquals(249, mapRoot.lookupAll(".map-region").size());
                navigation.goBack();
                assertSame(startRoot, stage.getScene().getRoot());
                assertFalse(navigation.canGoBack());
            } finally {
                stage.close();
            }
        });
    }

    @Test
    void keepsCatalogueAvailableWhenMapValidationFails() throws Exception {
        Path database = temporaryDirectory.resolve("map-unavailable-ui.sqlite");
        CatalogueTestSupport.importCatalogue(database);
        CatalogueApplicationContext context = CatalogueApplicationContext.openReadOnly(database);

        onFxThread(() -> {
            Stage stage = new Stage();
            try {
                ApplicationControllerFactory factory = ApplicationControllerFactory.available(context, sessionCoordinator(context), examResultService(), accountSessionService(), currentUserResultsService(), publishedAssessmentQueryService(), Optional.empty(),
                new FileSystemPassportImageLocator(temporaryDirectory),
                ignored -> true,
                resourcesWithoutMapGroupLabel());
                NavigationService navigation = new NavigationService(
                        stage, resourcesWithoutMapGroupLabel(), factory
                );
                navigation.show(View.START);
                stage.show();

                Parent startRoot = stage.getScene().getRoot();
                assertFalse(control(startRoot, "#catalogueButton", Button.class).isDisabled());
                assertTrue(control(startRoot, "#mapButton", Button.class).isDisabled());
                control(startRoot, "#catalogueButton", Button.class).fire();
                Parent catalogueRoot = stage.getScene().getRoot();
                assertNotNull(control(catalogueRoot, "#continentList", ListView.class));
            } finally {
                stage.close();
            }
        });
    }

    @Test
    void disablesCatalogueEntryWhenReadOnlyCatalogueCannotOpen() throws Exception {
        onFxThread(() -> {
            Stage stage = new Stage();
            try {
                ApplicationControllerFactory factory = ApplicationControllerFactory.unavailable(
                        new SQLException("catalogue fixture unavailable"),
                        new FileSystemPassportImageLocator(temporaryDirectory),
                        RESOURCES
                );
                NavigationService navigation = new NavigationService(stage, RESOURCES, factory);
                navigation.show(View.START);

                Parent root = stage.getScene().getRoot();
                assertTrue(control(root, "#catalogueButton", Button.class).isDisabled());
                assertTrue(control(root, "#modeSelectionButton", Button.class).isDisabled());
                assertTrue(control(root, "#mapButton", Button.class).isDisabled());
            } finally {
                stage.close();
            }
        });
    }

    @Test
    void completesNonScoredLearningFlowAndPreservesNavigation() throws Exception {
        Path database = temporaryDirectory.resolve("learning-ui.sqlite");
        CatalogueTestSupport.importCatalogue(database);
        CatalogueApplicationContext context = CatalogueApplicationContext.openReadOnly(database);
        QuizSessionCoordinator coordinator = sessionCoordinator(context);

        onFxThread(() -> {
            Stage stage = new Stage();
            try {
                ApplicationControllerFactory factory = ApplicationControllerFactory.available(context, coordinator, examResultService(), accountSessionService(), currentUserResultsService(), publishedAssessmentQueryService(), Optional.empty(),
                new FileSystemPassportImageLocator(
                        Path.of("Зразки паспортних документів")
                ),
                ignored -> true,
                RESOURCES);
                NavigationService navigation = new NavigationService(stage, RESOURCES, factory);
                navigation.show(View.START);
                stage.show();

                Parent startRoot = stage.getScene().getRoot();
                Button modeSelectionButton = control(startRoot, "#modeSelectionButton", Button.class);
                assertFalse(modeSelectionButton.isDisabled());
                modeSelectionButton.fire();

                Parent modeRoot = stage.getScene().getRoot();
                assertFalse(control(modeRoot, "#learningButton", Button.class).isDisabled());
                assertFalse(control(modeRoot, "#trainingButton", Button.class).isDisabled());
                assertFalse(control(modeRoot, "#examinationButton", Button.class).isDisabled());
                control(modeRoot, "#learningButton", Button.class).fire();

                Parent selectionRoot = stage.getScene().getRoot();
                ListView<?> entityList = control(selectionRoot, "#entityList", ListView.class);
                LearningEntityPresentation ukraine = entityList.getItems().stream()
                        .map(LearningEntityPresentation.class::cast)
                        .filter(entity -> entity.displayName().equals("Україна"))
                        .findFirst()
                        .orElseThrow();
                entityList.getSelectionModel().select(entityList.getItems().indexOf(ukraine));
                control(selectionRoot, "#openButton", Button.class).fire();

                Parent learningRoot = stage.getScene().getRoot();
                assertEquals("Україна", control(learningRoot, "#headingLabel", Label.class).getText());
                assertEquals(
                        MessageFormat.format(RESOURCES.getString("learning.documentCounter"), 1, 4),
                        control(learningRoot, "#documentCounterLabel", Label.class).getText()
                );
                Label documentType = control(learningRoot, "#documentTypeLabel", Label.class);
                assertFalse(documentType.getText().contains("_"));
                Button previous = control(learningRoot, "#previousButton", Button.class);
                Button next = control(learningRoot, "#nextButton", Button.class);
                assertTrue(previous.isDisabled());
                previous.fire();
                assertFalse(next.isDisabled());
                next.fire();
                assertEquals(
                        MessageFormat.format(RESOURCES.getString("learning.documentCounter"), 2, 4),
                        control(learningRoot, "#documentCounterLabel", Label.class).getText()
                );
                assertFalse(previous.isDisabled());
                previous.fire();
                assertEquals(
                        MessageFormat.format(RESOURCES.getString("learning.documentCounter"), 1, 4),
                        control(learningRoot, "#documentCounterLabel", Label.class).getText()
                );
                while (!next.isDisabled()) {
                    next.fire();
                }
                String finalCounter = control(learningRoot, "#documentCounterLabel", Label.class).getText();
                assertEquals(
                        MessageFormat.format(RESOURCES.getString("learning.documentCounter"), 4, 4),
                        finalCounter
                );
                next.fire();
                assertEquals(finalCounter, control(
                        learningRoot, "#documentCounterLabel", Label.class
                ).getText());
                assertTrue(coordinator.lifecycle().isEmpty());

                control(learningRoot, "#backButton", Button.class).fire();
                assertSame(selectionRoot, stage.getScene().getRoot());
                control(selectionRoot, "#backButton", Button.class).fire();
                assertSame(modeRoot, stage.getScene().getRoot());
                control(modeRoot, "#backButton", Button.class).fire();
                assertSame(startRoot, stage.getScene().getRoot());
                assertTrue(coordinator.lifecycle().isEmpty());
            } finally {
                stage.close();
            }
        });
    }

    @Test
    void learningImageWorkIsLazyBoundedOffFxAndCancelledWhenGalleryLeavesTheScene() throws Exception {
        var catalogue = CatalogueApplicationContext.openReadOnly(Path.of("data/passport-catalogue/passport-catalogue.sqlite"));
        var application = ApplicationDatabaseContext.open(temporaryDirectory.resolve("lazy-learning-app.sqlite"));
        var issuer = catalogue.learningService().findEntities(GeographicScope.world()).stream()
                .max(java.util.Comparator.comparingInt(LearningEntityPresentation::documentCount)).orElseThrow();
        AtomicInteger active = new AtomicInteger();
        AtomicInteger maximum = new AtomicInteger();
        java.util.Set<String> requested = java.util.concurrent.ConcurrentHashMap.newKeySet();
        AtomicBoolean onFx = new AtomicBoolean();
        CountDownLatch started = new CountDownLatch(3);
        CountDownLatch release = new CountDownLatch(1);
        PassportImageLocator blocked = path -> {
            if (Platform.isFxApplicationThread()) onFx.set(true);
            requested.add(path);
            int running = active.incrementAndGet();
            maximum.accumulateAndGet(running, Math::max);
            started.countDown();
            try {
                release.await();
                return new FileSystemPassportImageLocator(Path.of("Зразки паспортних документів")).locate(path);
            } catch (InterruptedException interrupted) {
                Thread.currentThread().interrupt();
                throw new IllegalStateException("Cancelled fixture decode");
            } finally {
                active.decrementAndGet();
            }
        };
        AtomicReference<Stage> stage = new AtomicReference<>();
        AtomicReference<NavigationService> navigation = new AtomicReference<>();
        AtomicReference<Parent> gallery = new AtomicReference<>();
        try {
            onFxThread(() -> {
                stage.set(new Stage());
                var factory = ApplicationControllerFactory.available(catalogue, sessionCoordinator(catalogue),
                        application.examResultService(), application.accountSessionService(), application.currentUserResultsService(),
                        application.publishedAssessmentQueryService(), Optional.empty(), blocked, ignored -> true, RESOURCES);
                navigation.set(new NavigationService(stage.get(), RESOURCES, factory));
                navigation.get().show(View.START);
                navigation.get().show(View.LEARNING_BROWSER, LearningBrowserController.class,
                        controller -> controller.showEntity(issuer.entityId()));
                stage.get().setWidth(1366);
                stage.get().setHeight(768);
                stage.get().show();
                gallery.set(stage.get().getScene().getRoot());
                gallery.get().applyCss();
                gallery.get().layout();
            });
            assertTrue(started.await(10, TimeUnit.SECONDS), "Selected image and visible previews must start asynchronously");
            assertFalse(onFx.get(), "File location and decoding cannot block the FX thread");
            assertTrue(maximum.get() <= 3, "At most two thumbnails and one selected image run concurrently");
            assertTrue(requested.size() < issuer.documentCount(),
                    "Offscreen images must stay lazy: requested " + requested.size() + " of " + issuer.documentCount());
            onFxThread(navigation.get()::goBack);
            awaitFxCondition(() -> active.get() == 0);
            release.countDown();
            onFxThread(() -> {
                assertNull(control(gallery.get(), "#passportImageView", ImageView.class).getImage());
                assertFalse(control(gallery.get(), "#loadingIndicator", javafx.scene.control.ProgressIndicator.class).isVisible());
            });
        } finally {
            release.countDown();
            if (stage.get() != null) onFxThread(stage.get()::close);
        }
    }

    @Test
    void learningKeepsMissingIdentityAndRecoversOnRetryWithoutReducingGalleryCoverage() throws Exception {
        Path database = temporaryDirectory.resolve("learning-missing-image.sqlite");
        CatalogueTestSupport.importCatalogue(database);
        var context = CatalogueApplicationContext.openReadOnly(database);
        var ukraine = context.learningService().findEntities(GeographicScope.world()).stream()
                .filter(entity -> entity.displayName().equals("Україна")).findFirst().orElseThrow();
        var document = context.learningService().findDocuments(ukraine.entityId(), GeographicScope.world()).getFirst();
        AtomicReference<Stage> stage = new AtomicReference<>();
        AtomicReference<Parent> root = new AtomicReference<>();
        try {
            onFxThread(() -> {
                stage.set(new Stage());
                var navigation = new NavigationService(stage.get(), RESOURCES,
                        ApplicationControllerFactory.available(context, sessionCoordinator(context), examResultService(),
                                accountSessionService(), currentUserResultsService(), publishedAssessmentQueryService(), Optional.empty(),
                                new FileSystemPassportImageLocator(temporaryDirectory), ignored -> true, RESOURCES));
                navigation.show(View.LEARNING_BROWSER, LearningBrowserController.class,
                        controller -> controller.showEntity(ukraine.entityId()));
                stage.get().show();
                root.set(stage.get().getScene().getRoot());
            });
            awaitFxCondition(() -> control(root.get(), "#errorLabel", Label.class).isVisible());
            onFxThread(() -> {
                assertEquals(ukraine.documentCount(), control(root.get(), "#imageGallery", ListView.class).getItems().size());
                assertTrue(control(root.get(), "#identityLabel", Label.class).getText().contains(document.imageId()));
                assertFalse(control(root.get(), "#nextButton", Button.class).isDisabled());
                assertFalse(control(root.get(), "#retryImageButton", Button.class).isDisabled());
                assertNull(control(root.get(), "#passportImageView", ImageView.class).getImage());
            });
            Path recovered = temporaryDirectory.resolve(document.imageRelativePath());
            Files.createDirectories(recovered.getParent());
            writeUiImage(recovered, 900, 600);
            onFxThread(() -> control(root.get(), "#retryImageButton", Button.class).fire());
            awaitFxCondition(() -> !control(root.get(), "#inspectImageButton", Button.class).isDisabled());
            onFxThread(() -> {
                assertFalse(control(root.get(), "#errorLabel", Label.class).isVisible());
                assertEquals(ukraine.documentCount(), control(root.get(), "#imageGallery", ListView.class).getItems().size());
                assertTrue(control(root.get(), "#identityLabel", Label.class).getText().contains(document.imageId()));
                control(root.get(), "#nextButton", Button.class).fire();
            });
            awaitFxCondition(() -> control(root.get(), "#errorLabel", Label.class).isVisible());
        } finally {
            if (stage.get() != null) onFxThread(stage.get()::close);
        }
    }

    @Test
    void completesVerticalTrainingWithImmediateFeedbackProgressResultAndMainMenu() throws Exception {
        Path database = temporaryDirectory.resolve("training-vertical-ui.sqlite");
        CatalogueTestSupport.importCatalogue(database);
        CatalogueApplicationContext context = CatalogueApplicationContext.openReadOnly(database);
        QuizSessionCoordinator coordinator = sessionCoordinator(context);
        AtomicReference<TrainingUi> uiReference = new AtomicReference<>();
        AtomicReference<Parent> questionRootReference = new AtomicReference<>();

        onFxThread(() -> {
            TrainingUi ui = openTrainingConfiguration(
                    context,
                    coordinator,
                    new FileSystemPassportImageLocator(Path.of("Зразки паспортних документів")),
                    ignored -> true
            );
            uiReference.set(ui);
            Parent modeRoot = ui.modeRoot();
            assertFalse(control(modeRoot, "#trainingButton", Button.class).isDisabled());
            assertFalse(control(modeRoot, "#examinationButton", Button.class).isDisabled());

            Parent configurationRoot = ui.configurationRoot();
            assertEquals(5, control(
                    configurationRoot, "#questionCountSpinner", Spinner.class
            ).getValue());
            assertEquals("4", control(configurationRoot, "#optionCountLabel", Label.class).getText());
            assertTrue(control(
                    configurationRoot, "#scopeComboBox", ComboBox.class
            ).getValue() instanceof TrainingScopePresentation scope && scope.entityId().isEmpty());
            configureQuestionType(configurationRoot, QuizQuestionType.DOCUMENT_TYPE, 2);
            control(configurationRoot, "#startTrainingButton", Button.class).fire();

            Parent questionRoot = ui.stage().getScene().getRoot();
            questionRootReference.set(questionRoot);
            assertProfessionalQuestionLabels(questionRoot);
            assertTrue(control(questionRoot, "#submitButton", Button.class).isDisabled());
            assertTrue(control(questionRoot, "#nextButton", Button.class).isDisabled());
            assertEquals(
                    MessageFormat.format(RESOURCES.getString("training.progress"), 1, 2),
                    control(questionRoot, "#progressLabel", Label.class).getText()
            );
            String correctId = coordinator.currentQuestion().correctAnswerId();
            String wrongId = questionOptions(questionRoot).stream()
                    .map(option -> (String) option.getUserData())
                    .filter(id -> !id.equals(correctId))
                    .findFirst()
                    .orElseThrow();
            selectQuestionOption(questionRoot, wrongId);
        });

        awaitFxCondition(() -> !control(
                questionRootReference.get(), "#submitButton", Button.class
        ).isDisabled());
        onFxThread(() -> {
            TrainingUi ui = uiReference.get();
            Parent questionRoot = questionRootReference.get();
            long sessionId = coordinator.session().orElseThrow().id();
            long seed = coordinator.randomSeed().orElseThrow();
            control(questionRoot, "#submitButton", Button.class).fire();

            assertTrue(questionOptions(questionRoot).stream().allMatch(ToggleButton::isDisabled));
            assertTrue(questionOptions(questionRoot).stream()
                    .anyMatch(option -> option.getStyleClass().contains("correct-answer")));
            assertTrue(questionOptions(questionRoot).stream()
                    .anyMatch(option -> option.getStyleClass().contains("incorrect-answer")));
            assertFalse(control(questionRoot, "#nextButton", Button.class).isDisabled());
            control(questionRoot, "#nextButton", Button.class).fire();

            assertSame(questionRoot, ui.stage().getScene().getRoot());
            assertEquals(sessionId, coordinator.session().orElseThrow().id());
            assertEquals(seed, coordinator.randomSeed().orElseThrow());
            assertEquals(1, coordinator.session().orElseThrow().answers().size());
            assertEquals(
                    MessageFormat.format(RESOURCES.getString("training.progress"), 2, 2),
                    control(questionRoot, "#progressLabel", Label.class).getText()
            );
            selectQuestionOption(questionRoot, coordinator.currentQuestion().correctAnswerId());
        });

        awaitFxCondition(() -> !control(
                questionRootReference.get(), "#submitButton", Button.class
        ).isDisabled());
        onFxThread(() -> {
            TrainingUi ui = uiReference.get();
            Parent questionRoot = questionRootReference.get();
            control(questionRoot, "#submitButton", Button.class).fire();
            control(questionRoot, "#nextButton", Button.class).fire();

            Parent resultRoot = ui.stage().getScene().getRoot();
            assertEquals(1, Integer.parseInt(control(
                    resultRoot, "#correctCountLabel", Label.class
            ).getText()));
            assertEquals(1, Integer.parseInt(control(
                    resultRoot, "#incorrectCountLabel", Label.class
            ).getText()));
            assertEquals("2", control(resultRoot, "#totalCountLabel", Label.class).getText());
            assertEquals("50%", control(resultRoot, "#percentageLabel", Label.class).getText());
            assertEquals(QuizSessionLifecycle.COMPLETED, coordinator.lifecycle().orElseThrow());
            control(resultRoot, "#mainMenuButton", Button.class).fire();

            assertFalse(ui.navigation().canGoBack());
            assertTrue(coordinator.session().isEmpty());
            ui.stage().close();
        });
    }
    @Test
    void completesVerticalExaminationWithoutDisclosureAndResetsToMainMenu() throws Exception {
        Path database = temporaryDirectory.resolve("examination-vertical-ui.sqlite");
        CatalogueTestSupport.importCatalogue(database);
        CatalogueApplicationContext context = CatalogueApplicationContext.openReadOnly(database);
        QuizSessionCoordinator coordinator = sessionCoordinator(context);
        TestResultRepository resultRepository = new TestResultRepository(true);
        AtomicReference<Stage> stageReference = new AtomicReference<>();
        AtomicReference<NavigationService> navigationReference = new AtomicReference<>();
        AtomicReference<Parent> questionRootReference = new AtomicReference<>();

        onFxThread(() -> {
            Stage stage = new Stage();
            // This model-driven workflow must not accept unrelated input from the shared desktop.
            // Dedicated keyboard/mouse tests exercise actual input dispatch separately.
            stage.addEventFilter(javafx.scene.input.InputEvent.ANY, event -> event.consume());
            stageReference.set(stage);
            ApplicationControllerFactory factory = ApplicationControllerFactory.available(context, coordinator, new ExamResultService(resultRepository), accountSessionService(), currentUserResultsService(), publishedAssessmentQueryService(), Optional.empty(),
            new FileSystemPassportImageLocator(
                    Path.of("Зразки паспортних документів")
            ),
            ignored -> true,
            RESOURCES);
            NavigationService navigation = new NavigationService(stage, RESOURCES, factory);
            navigationReference.set(navigation);
            navigation.show(View.START);
            stage.show();
            Parent startRoot = stage.getScene().getRoot();
            control(startRoot, "#modeSelectionButton", Button.class).fire();
            Parent modeRoot = stage.getScene().getRoot();
            assertFalse(control(modeRoot, "#examinationButton", Button.class).isDisabled());
            control(modeRoot, "#examinationButton", Button.class).fire();

            Parent confirmationRoot = stage.getScene().getRoot();
            assertEquals("10", control(
                    confirmationRoot, "#questionCountLabel", Label.class
            ).getText());
            assertEquals("4", control(
                    confirmationRoot, "#optionCountLabel", Label.class
            ).getText());
            control(confirmationRoot, "#startExaminationButton", Button.class).fire();

            Parent questionRoot = stage.getScene().getRoot();
            questionRootReference.set(questionRoot);
            assertEquals(QuizMode.EXAMINATION, coordinator.session().orElseThrow().mode());
            assertEquals(10, coordinator.session().orElseThrow().questions().size());
            assertTrue(coordinator.visibleScore().isEmpty());
            selectQuestionOption(questionRoot, coordinator.currentQuestion().correctAnswerId());
        });

        for (int index = 0; index < 10; index++) {
            awaitFxCondition(() -> !control(
                    questionRootReference.get(), "#submitButton", Button.class
            ).isDisabled());
            int questionIndex = index;
            onFxThread(() -> {
                Parent questionRoot = questionRootReference.get();
                assertSame(questionRoot, stageReference.get().getScene().getRoot());
                assertProfessionalQuestionLabels(questionRoot);
                assertTrue(coordinator.visibleScore().isEmpty());
                String intended = coordinator.currentQuestion().correctAnswerId();
                assertEquals(intended, questionOptions(questionRoot).stream()
                        .filter(ToggleButton::isSelected).findFirst().orElseThrow().getUserData(),
                        "The selected answer changed before submission");
                control(questionRoot, "#submitButton", Button.class).fire();
                var accepted = coordinator.session().orElseThrow().answers().getLast();
                assertEquals(intended, accepted.selectedAnswerId(), "Submission must preserve the selected answer");
                assertTrue(accepted.correct(), "A correct selected answer must be graded correctly");
                assertTrue(coordinator.visibleScore().isEmpty());
                Label feedback = control(questionRoot, "#feedbackLabel", Label.class);
                assertTrue(feedback.getText().isEmpty());
                assertFalse(feedback.isVisible());
                assertTrue(questionOptions(questionRoot).stream().allMatch(ToggleButton::isDisabled));
                assertTrue(questionOptions(questionRoot).stream().noneMatch(option ->
                        option.getStyleClass().contains("correct-answer")
                                || option.getStyleClass().contains("incorrect-answer")
                ));
                assertEquals(0, resultRepository.saveAttempts);
                control(questionRoot, "#nextButton", Button.class).fire();
                if (questionIndex < 9) {
                    assertSame(questionRoot, stageReference.get().getScene().getRoot());
                    assertEquals(
                            questionIndex + 1,
                            coordinator.currentQuestionIndex().orElseThrow()
                    );
                    selectQuestionOption(
                            questionRoot,
                            coordinator.currentQuestion().correctAnswerId()
                    );
                }
            });
        }

        onFxThread(() -> {
            Stage stage = stageReference.get();
            Parent resultRoot = stage.getScene().getRoot();
            assertEquals("10", control(resultRoot, "#correctCountLabel", Label.class).getText());
            assertEquals("0", control(resultRoot, "#incorrectCountLabel", Label.class).getText());
            assertEquals("10", control(resultRoot, "#totalCountLabel", Label.class).getText());
            assertEquals("100%", control(resultRoot, "#percentageLabel", Label.class).getText());
            assertEquals(QuizSessionLifecycle.COMPLETED, coordinator.lifecycle().orElseThrow());
            Button mainMenuButton = control(resultRoot, "#mainMenuButton", Button.class);
            Button retrySaveButton = control(resultRoot, "#retrySaveButton", Button.class);
            assertTrue(mainMenuButton.isDisabled());
            assertTrue(retrySaveButton.isVisible());
            assertTrue(retrySaveButton.isManaged());
            assertEquals(10, coordinator.session().orElseThrow().answers().size());
            retrySaveButton.fire();
            assertFalse(mainMenuButton.isDisabled());
            assertFalse(retrySaveButton.isVisible());
            assertEquals(2, resultRepository.saveAttempts);
            assertEquals(coordinator.session().orElseThrow().id(), resultRepository.result.id());
            control(resultRoot, "#mainMenuButton", Button.class).fire();

            assertFalse(navigationReference.get().canGoBack());
            assertTrue(coordinator.session().isEmpty());
            stage.close();
        });
    }
    @Test
    void activeExaminationBackCancelPreservesAndConfirmAbandons() throws Exception {
        Path database = temporaryDirectory.resolve("examination-abandon-ui.sqlite");
        CatalogueTestSupport.importCatalogue(database);
        CatalogueApplicationContext context = CatalogueApplicationContext.openReadOnly(database);
        QuizSessionCoordinator coordinator = sessionCoordinator(context);
        Deque<Boolean> confirmationAnswers = new ArrayDeque<>(List.of(false, true));
        AtomicReference<Stage> stageReference = new AtomicReference<>();
        AtomicReference<Parent> confirmationRootReference = new AtomicReference<>();
        AtomicReference<Parent> questionRootReference = new AtomicReference<>();

        onFxThread(() -> {
            Stage stage = new Stage();
            stageReference.set(stage);
            NavigationService navigation = new NavigationService(
                    stage,
                    RESOURCES,
                    ApplicationControllerFactory.available(context, coordinator, examResultService(), accountSessionService(), currentUserResultsService(), publishedAssessmentQueryService(), Optional.empty(),
                    new FileSystemPassportImageLocator(
                            Path.of("Зразки паспортних документів")
                    ),
                    ignored -> confirmationAnswers.removeFirst(),
                    RESOURCES)
            );
            navigation.show(View.MODE_SELECTION);
            stage.show();
            Parent modeRoot = stage.getScene().getRoot();
            control(modeRoot, "#examinationButton", Button.class).fire();
            Parent confirmationRoot = stage.getScene().getRoot();
            confirmationRootReference.set(confirmationRoot);
            control(confirmationRoot, "#startExaminationButton", Button.class).fire();
            Parent questionRoot = stage.getScene().getRoot();
            questionRootReference.set(questionRoot);
            selectQuestionOption(questionRoot, coordinator.currentQuestion().correctAnswerId());
        });

        awaitFxCondition(() -> !control(
                questionRootReference.get(), "#submitButton", Button.class
        ).isDisabled());
        onFxThread(() -> {
            Parent questionRoot = questionRootReference.get();
            control(questionRoot, "#submitButton", Button.class).fire();
            control(questionRoot, "#nextButton", Button.class).fire();
            long sessionId = coordinator.session().orElseThrow().id();
            long seed = coordinator.randomSeed().orElseThrow();
            assertEquals(1, coordinator.currentQuestionIndex().orElseThrow());
            assertEquals(1, coordinator.session().orElseThrow().answers().size());

            control(questionRoot, "#backButton", Button.class).fire();
            assertSame(questionRoot, stageReference.get().getScene().getRoot());
            assertEquals(sessionId, coordinator.session().orElseThrow().id());
            assertEquals(seed, coordinator.randomSeed().orElseThrow());
            assertEquals(1, coordinator.currentQuestionIndex().orElseThrow());
            assertEquals(1, coordinator.session().orElseThrow().answers().size());

            control(questionRoot, "#backButton", Button.class).fire();
            assertSame(
                    confirmationRootReference.get(),
                    stageReference.get().getScene().getRoot()
            );
            assertEquals(QuizSessionLifecycle.CREATED, coordinator.lifecycle().orElseThrow());
            assertTrue(coordinator.session().isEmpty());
            stageReference.get().close();
        });
    }

    @Test
    void examinationTypedGenerationFailureStaysOnConfirmation() throws Exception {
        Path database = temporaryDirectory.resolve("examination-failure-ui.sqlite");
        CatalogueTestSupport.importCatalogue(database);
        CatalogueApplicationContext context = CatalogueApplicationContext.openReadOnly(database);
        QuizSessionCoordinator coordinator = new QuizSessionCoordinator(
                new GeneratedQuestionSetProvider(
                        new QuizGenerationService(emptyPassportRepository(), Clock.systemUTC())
                ),
                new QuizSessionLifecycleService(Clock.systemUTC()),
                () -> QuizSessionCoordinator.ANONYMOUS_USER_ID,
                () -> 1L,
                () -> 2L
        );

        onFxThread(() -> {
            Stage stage = new Stage();
            try {
                NavigationService navigation = new NavigationService(
                        stage,
                        RESOURCES,
                        ApplicationControllerFactory.available(context, coordinator, examResultService(), accountSessionService(), currentUserResultsService(), publishedAssessmentQueryService(), Optional.empty(),
                        new FileSystemPassportImageLocator(
                                Path.of("Зразки паспортних документів")
                        ),
                        ignored -> true,
                        RESOURCES)
                );
                navigation.show(View.MODE_SELECTION);
                stage.show();
                control(
                        stage.getScene().getRoot(), "#examinationButton", Button.class
                ).fire();
                Parent confirmationRoot = stage.getScene().getRoot();
                control(
                        confirmationRoot, "#startExaminationButton", Button.class
                ).fire();

                assertSame(confirmationRoot, stage.getScene().getRoot());
                assertEquals(
                        MessageFormat.format(
                                RESOURCES.getString(
                                        "examination.failure.insufficientEligibleData"
                                ),
                                10,
                                0
                        ),
                        control(confirmationRoot, "#errorLabel", Label.class).getText()
                );
                assertEquals(
                        QuizSessionLifecycle.CREATED,
                        coordinator.lifecycle().orElseThrow()
                );
                assertTrue(coordinator.session().isEmpty());
            } finally {
                stage.close();
            }
        });
    }

    @Test
    void newExaminationClearsCompletedStateAndReturnsToConfirmation() throws Exception {
        Path database = temporaryDirectory.resolve("examination-new-ui.sqlite");
        CatalogueTestSupport.importCatalogue(database);
        CatalogueApplicationContext context = CatalogueApplicationContext.openReadOnly(database);
        QuizSessionCoordinator coordinator = sessionCoordinator(context);

        onFxThread(() -> {
            Stage stage = new Stage();
            try {
                NavigationService navigation = new NavigationService(
                        stage,
                        RESOURCES,
                        ApplicationControllerFactory.available(context, coordinator, examResultService(), accountSessionService(), currentUserResultsService(), publishedAssessmentQueryService(), Optional.empty(),
                        new FileSystemPassportImageLocator(
                                Path.of("Зразки паспортних документів")
                        ),
                        ignored -> true,
                        RESOURCES)
                );
                navigation.show(View.MODE_SELECTION);
                stage.show();
                control(
                        stage.getScene().getRoot(), "#examinationButton", Button.class
                ).fire();
                Parent confirmationRoot = stage.getScene().getRoot();

                coordinator.configure(ua.passporttrainer.model.QuizExecutionConfiguration.generated(new ExaminationConfigurationFactory().create()));
                coordinator.start();
                for (int index = 0; index < 10; index++) {
                    coordinator.submitAnswer(coordinator.currentQuestion().correctAnswerId());
                    if (index < 9) {
                        coordinator.advance();
                    }
                }
                coordinator.complete();
                navigation.show(View.EXAMINATION_RESULT);
                Parent resultRoot = stage.getScene().getRoot();
                control(resultRoot, "#newExaminationButton", Button.class).fire();

                assertSame(confirmationRoot, stage.getScene().getRoot());
                assertEquals(
                        QuizSessionLifecycle.CREATED,
                        coordinator.lifecycle().orElseThrow()
                );
                assertTrue(coordinator.session().isEmpty());
            } finally {
                stage.close();
            }
        });
    }



    @Test
    void repeatUsesFreshIdentityAndNewTrainingReturnsToConfiguration() throws Exception {
        Path database = temporaryDirectory.resolve("training-repeat-ui.sqlite");
        CatalogueTestSupport.importCatalogue(database);
        CatalogueApplicationContext context = CatalogueApplicationContext.openReadOnly(database);
        QuizSessionCoordinator coordinator = sessionCoordinator(context);
        AtomicReference<TrainingUi> uiReference = new AtomicReference<>();
        AtomicReference<Parent> questionRootReference = new AtomicReference<>();

        onFxThread(() -> {
            TrainingUi ui = openTrainingConfiguration(
                    context,
                    coordinator,
                    new FileSystemPassportImageLocator(Path.of("Зразки паспортних документів")),
                    ignored -> true
            );
            uiReference.set(ui);
            configureQuestionType(ui.configurationRoot(), QuizQuestionType.DOCUMENT_TYPE, 1);
            control(ui.configurationRoot(), "#startTrainingButton", Button.class).fire();
            Parent questionRoot = ui.stage().getScene().getRoot();
            questionRootReference.set(questionRoot);
            selectQuestionOption(questionRoot, coordinator.currentQuestion().correctAnswerId());
        });

        awaitFxCondition(() -> !control(
                questionRootReference.get(), "#submitButton", Button.class
        ).isDisabled());
        long[] firstIdentity = new long[2];
        onFxThread(() -> {
            TrainingUi ui = uiReference.get();
            Parent questionRoot = questionRootReference.get();
            firstIdentity[0] = coordinator.session().orElseThrow().id();
            firstIdentity[1] = coordinator.randomSeed().orElseThrow();
            control(questionRoot, "#submitButton", Button.class).fire();
            control(questionRoot, "#nextButton", Button.class).fire();
            Parent resultRoot = ui.stage().getScene().getRoot();
            control(resultRoot, "#repeatButton", Button.class).fire();

            Parent repeatedQuestionRoot = ui.stage().getScene().getRoot();
            questionRootReference.set(repeatedQuestionRoot);
            assertNotEquals(firstIdentity[0], coordinator.session().orElseThrow().id());
            assertNotEquals(firstIdentity[1], coordinator.randomSeed().orElseThrow());
            assertTrue(coordinator.session().orElseThrow().answers().isEmpty());
            selectQuestionOption(repeatedQuestionRoot, coordinator.currentQuestion().correctAnswerId());
        });

        awaitFxCondition(() -> !control(
                questionRootReference.get(), "#submitButton", Button.class
        ).isDisabled());
        onFxThread(() -> {
            TrainingUi ui = uiReference.get();
            Parent repeatedQuestionRoot = questionRootReference.get();
            control(repeatedQuestionRoot, "#submitButton", Button.class).fire();
            control(repeatedQuestionRoot, "#nextButton", Button.class).fire();
            Parent resultRoot = ui.stage().getScene().getRoot();
            control(resultRoot, "#newTrainingButton", Button.class).fire();

            assertSame(ui.configurationRoot(), ui.stage().getScene().getRoot());
            assertEquals(QuizSessionLifecycle.CREATED, coordinator.lifecycle().orElseThrow());
            assertTrue(coordinator.session().isEmpty());
            ui.stage().close();
        });
    }

    @Test
    void activeTrainingBackCancelPreservesStateAndConfirmAbandons() throws Exception {
        Path database = temporaryDirectory.resolve("training-abandon-ui.sqlite");
        CatalogueTestSupport.importCatalogue(database);
        CatalogueApplicationContext context = CatalogueApplicationContext.openReadOnly(database);
        QuizSessionCoordinator coordinator = sessionCoordinator(context);
        Deque<Boolean> confirmationAnswers = new ArrayDeque<>(List.of(false, true));
        AtomicReference<TrainingUi> uiReference = new AtomicReference<>();
        AtomicReference<Parent> questionRootReference = new AtomicReference<>();

        onFxThread(() -> {
            TrainingUi ui = openTrainingConfiguration(
                    context,
                    coordinator,
                    new FileSystemPassportImageLocator(Path.of("Зразки паспортних документів")),
                    ignored -> confirmationAnswers.removeFirst()
            );
            uiReference.set(ui);
            configureQuestionType(ui.configurationRoot(), QuizQuestionType.DOCUMENT_TYPE, 2);
            control(ui.configurationRoot(), "#startTrainingButton", Button.class).fire();
            Parent questionRoot = ui.stage().getScene().getRoot();
            questionRootReference.set(questionRoot);
            selectQuestionOption(questionRoot, coordinator.currentQuestion().correctAnswerId());
        });

        awaitFxCondition(() -> !control(
                questionRootReference.get(), "#submitButton", Button.class
        ).isDisabled());
        onFxThread(() -> {
            TrainingUi ui = uiReference.get();
            Parent questionRoot = questionRootReference.get();
            control(questionRoot, "#submitButton", Button.class).fire();
            control(questionRoot, "#nextButton", Button.class).fire();
            assertEquals(1, coordinator.currentQuestionIndex().orElseThrow());
            assertEquals(1, coordinator.session().orElseThrow().answers().size());

            control(questionRoot, "#backButton", Button.class).fire();
            assertSame(questionRoot, ui.stage().getScene().getRoot());
            assertEquals(QuizSessionLifecycle.ACTIVE, coordinator.lifecycle().orElseThrow());
            assertEquals(1, coordinator.currentQuestionIndex().orElseThrow());
            assertEquals(1, coordinator.session().orElseThrow().answers().size());

            control(questionRoot, "#backButton", Button.class).fire();
            assertSame(ui.configurationRoot(), ui.stage().getScene().getRoot());
            assertEquals(QuizSessionLifecycle.CREATED, coordinator.lifecycle().orElseThrow());
            assertTrue(coordinator.session().isEmpty());
            assertTrue(confirmationAnswers.isEmpty());
            ui.stage().close();
        });
    }

    @org.junit.jupiter.params.ParameterizedTest
    @org.junit.jupiter.params.provider.EnumSource(value = QuizQuestionType.class,
            names = {"COUNTRY_TO_PASSPORT", "FIND_ORDINARY_PASSPORT"})
    void imageCardQuestionKeepsPreSubmitLabelsNeutralAndRevealsFeedback(QuizQuestionType type) throws Exception {
        Path database = temporaryDirectory.resolve("training-image-options-ui.sqlite");
        CatalogueTestSupport.importCatalogue(database);
        CatalogueApplicationContext context = CatalogueApplicationContext.openReadOnly(database);
        QuizSessionCoordinator coordinator = sessionCoordinator(context);
        AtomicReference<TrainingUi> uiReference = new AtomicReference<>();
        AtomicReference<Parent> questionRootReference = new AtomicReference<>();

        onFxThread(() -> {
            TrainingUi ui = openTrainingConfiguration(
                    context,
                    coordinator,
                    new FileSystemPassportImageLocator(Path.of("Зразки паспортних документів")),
                    ignored -> true
            );
            uiReference.set(ui);
            configureQuestionType(ui.configurationRoot(), type, 1);
            control(ui.configurationRoot(), "#startTrainingButton", Button.class).fire();
            Parent questionRoot = ui.stage().getScene().getRoot();
            questionRootReference.set(questionRoot);
            assertProfessionalQuestionLabels(questionRoot);

            List<ToggleButton> options = questionOptions(questionRoot);
            assertEquals(4, options.size());
            assertEquals(4, options.stream().map(ToggleButton::getAccessibleText).distinct().count(),
                    "Every image option needs a distinct answer-neutral accessible marker");
            String subjectText = control(
                    questionRoot, "#subjectTextLabel", Label.class
            ).getText();
            assertTrue(options.stream()
                    .map(ToggleButton::getAccessibleText)
                    .noneMatch(label -> label.contains(subjectText)));
            selectQuestionOption(questionRoot, coordinator.currentQuestion().correctAnswerId());
        });

        awaitFxCondition(() -> !control(
                questionRootReference.get(), "#submitButton", Button.class
        ).isDisabled());
        onFxThread(() -> {
            TrainingUi ui = uiReference.get();
            Parent questionRoot = questionRootReference.get();
            control(questionRoot, "#submitButton", Button.class).fire();
            assertTrue(control(questionRoot, "#feedbackLabel", Label.class).isVisible());
            assertTrue(questionOptions(questionRoot).stream()
                    .filter(option -> option.getStyleClass().contains("correct-answer"))
                    .allMatch(ToggleButton::isDisabled));
            control(questionRoot, "#nextButton", Button.class).fire();
            assertNotNull(ui.stage().getScene().getRoot().lookup("#mainMenuButton"));
            ui.stage().close();
        });
    }

    @Test
    void ukrainianLegalKindsAndEducationalCardLabelSurviveRealTrainingFeedback() throws Exception {
        Path database = temporaryDirectory.resolve("ukrainian-document-kinds-ui.sqlite");
        CatalogueTestSupport.importCatalogue(database);
        var context = CatalogueApplicationContext.openReadOnly(database);
        var coordinator = sessionCoordinator(context);
        AtomicReference<TrainingUi> uiReference = new AtomicReference<>();
        AtomicReference<Parent> rootReference = new AtomicReference<>();
        AtomicReference<ua.passporttrainer.model.QuizSession> originalSession = new AtomicReference<>();
        onFxThread(() -> {
            var ui = openTrainingConfiguration(context, coordinator,
                    new FileSystemPassportImageLocator(Path.of("Зразки паспортних документів")), ignored -> true);
            uiReference.set(ui);
            configureQuestionType(ui.configurationRoot(), QuizQuestionType.DOCUMENT_TYPE, 4);
            @SuppressWarnings("unchecked")
            ComboBox<TrainingScopePresentation> scopes = control(ui.configurationRoot(), "#scopeComboBox", ComboBox.class);
            String issuer = ua.passporttrainer.terminology.TerminologyRegistry.defaultRegistry()
                    .entry("document:9ee889b11012a70ce0a829019827181f5130725f151666806e465758738ce065")
                    .orElseThrow().entityId();
            scopes.setValue(scopes.getItems().stream().filter(scope -> scope.entityId()
                    .filter(issuer::equals).isPresent()).findFirst().orElseThrow());
            control(ui.configurationRoot(), "#startTrainingButton", Button.class).fire();
            originalSession.set(coordinator.session().orElseThrow());
            rootReference.set(ui.stage().getScene().getRoot());
        });
        for (int index = 0; index < 4; index++) {
            onFxThread(() -> {
                Parent root = rootReference.get();
                var session = coordinator.session().orElseThrow();
                assertEquals(originalSession.get().id(), session.id());
                assertEquals(originalSession.get().startedAt(), session.startedAt());
                assertEquals(originalSession.get().questions(), session.questions());
                assertProfessionalQuestionLabels(root);
                String visible = visibleLabelText(root);
                for (String label : List.of("Паспорт громадянина України для виїзду за кордон",
                        "Дипломатичний паспорт України", "Службовий паспорт України",
                        "Внутрішній паспорт (ID-картка)")) {
                    assertTrue(visible.contains(label), label);
                }
                selectQuestionOption(root, coordinator.currentQuestion().correctAnswerId());
            });
            awaitFxCondition(() -> !control(rootReference.get(), "#submitButton", Button.class).isDisabled());
            onFxThread(() -> {
                Parent root = rootReference.get();
                boolean card = coordinator.currentQuestion().correctAnswerId().equals("NATIONAL_ID");
                control(root, "#submitButton", Button.class).fire();
                Label feedback = control(root, "#feedbackLabel", Label.class);
                assertTrue(feedback.isVisible());
                if (card) assertTrue(feedback.getText().contains("Паспорт громадянина України"));
                control(root, "#nextButton", Button.class).fire();
            });
        }
        onFxThread(() -> {
            var completed = coordinator.session().orElseThrow();
            assertEquals(4, completed.answers().size());
            assertTrue(completed.answers().stream().allMatch(answer -> answer.correct()));
            assertNotNull(uiReference.get().stage().getScene().getRoot().lookup("#mainMenuButton"));
            uiReference.get().stage().close();
        });
    }

    @Test
    void learningPracticeHandoffPreservesCanonicalScopeAndTypedFailure() throws Exception {
        Path database = temporaryDirectory.resolve("learning-training-handoff-ui.sqlite");
        CatalogueTestSupport.importCatalogue(database);
        CatalogueApplicationContext context = CatalogueApplicationContext.openReadOnly(database);
        QuizSessionCoordinator coordinator = sessionCoordinator(context);

        onFxThread(() -> {
            Stage stage = new Stage();
            try {
                ApplicationControllerFactory factory = ApplicationControllerFactory.available(context, coordinator, examResultService(), accountSessionService(), currentUserResultsService(), publishedAssessmentQueryService(), Optional.empty(),
                new FileSystemPassportImageLocator(
                        Path.of("Зразки паспортних документів")
                ),
                ignored -> true,
                RESOURCES);
                NavigationService navigation = new NavigationService(stage, RESOURCES, factory);
                navigation.show(View.START);
                stage.show();
                control(stage.getScene().getRoot(), "#modeSelectionButton", Button.class).fire();
                Parent modeRoot = stage.getScene().getRoot();
                control(modeRoot, "#learningButton", Button.class).fire();
                Parent selectionRoot = stage.getScene().getRoot();
                ListView<?> entities = control(selectionRoot, "#entityList", ListView.class);
                LearningEntityPresentation ukraine = entities.getItems().stream()
                        .map(LearningEntityPresentation.class::cast)
                        .filter(entity -> entity.displayName().equals("Україна"))
                        .findFirst()
                        .orElseThrow();
                entities.getSelectionModel().select(entities.getItems().indexOf(ukraine));
                control(selectionRoot, "#openButton", Button.class).fire();
                Parent learningRoot = stage.getScene().getRoot();
                control(learningRoot, "#practiceButton", Button.class).fire();

                Parent configurationRoot = stage.getScene().getRoot();
                ComboBox<TrainingScopePresentation> scopes = control(
                        configurationRoot, "#scopeComboBox", ComboBox.class
                );
                TrainingScopePresentation preselected = scopes.getValue();
                assertEquals(Optional.of(ukraine.entityId()), preselected.entityId());
                assertEquals("Україна", preselected.displayName());
                scopes.getSelectionModel().selectFirst();
                assertTrue(scopes.getValue().entityId().isEmpty());
                scopes.getSelectionModel().select(preselected);
                configureQuestionType(
                        configurationRoot,
                        QuizQuestionType.PASSPORT_TO_COUNTRY,
                        1
                );
                control(configurationRoot, "#startTrainingButton", Button.class).fire();

                assertSame(configurationRoot, stage.getScene().getRoot());
                assertEquals(
                        java.util.Set.of(ukraine.entityId()),
                        ((ua.passporttrainer.model.GeneratedExecutionDefinition)
                                coordinator.configuration().orElseThrow().executionDefinition())
                                .configuration().entityIds()
                );
                assertEquals(QuizSessionLifecycle.CREATED, coordinator.lifecycle().orElseThrow());
                assertTrue(coordinator.session().isEmpty());
                String failure = control(configurationRoot, "#errorLabel", Label.class).getText();
                assertTrue(failure.contains(RESOURCES.getString(
                        "questionType.PASSPORT_TO_COUNTRY"
                )));
                assertSame(learningRoot, navigationRootAfterBack(navigation, stage));
            } finally {
                stage.close();
            }
        });
    }

    @Test
    void missingTrainingImageDisablesSubmissionWithoutAnsweringOrSkipping() throws Exception {
        Path database = temporaryDirectory.resolve("training-missing-image-ui.sqlite");
        CatalogueTestSupport.importCatalogue(database);
        CatalogueApplicationContext context = CatalogueApplicationContext.openReadOnly(database);
        QuizSessionCoordinator coordinator = sessionCoordinator(context);

        onFxThread(() -> {
            TrainingUi ui = openTrainingConfiguration(
                    context,
                    coordinator,
                    new FileSystemPassportImageLocator(temporaryDirectory.resolve("missing-assets")),
                    ignored -> true
            );
            try {
                configureQuestionType(ui.configurationRoot(), QuizQuestionType.DOCUMENT_TYPE, 1);
                control(ui.configurationRoot(), "#startTrainingButton", Button.class).fire();
                Parent questionRoot = ui.stage().getScene().getRoot();
                selectQuestionOption(questionRoot, coordinator.currentQuestion().options().getFirst().id());

                assertEquals(
                        RESOURCES.getString("training.imageUnavailable"),
                        control(questionRoot, "#errorLabel", Label.class).getText()
                );
                assertTrue(control(questionRoot, "#submitButton", Button.class).isDisabled());
                assertTrue(control(questionRoot, "#nextButton", Button.class).isDisabled());
                assertTrue(coordinator.session().orElseThrow().answers().isEmpty());
                assertEquals(0, coordinator.currentQuestionIndex().orElseThrow());
                control(questionRoot, "#backButton", Button.class).fire();
                assertSame(ui.configurationRoot(), ui.stage().getScene().getRoot());
                assertTrue(coordinator.session().isEmpty());
            } finally {
                ui.stage().close();
            }
        });
    }

    @Test
    void showPreservesExistingBackStackBehavior() throws Exception {
        Path database = temporaryDirectory.resolve("navigation-show.sqlite");
        CatalogueTestSupport.importCatalogue(database);
        CatalogueApplicationContext context = CatalogueApplicationContext.openReadOnly(database);

        onFxThread(() -> {
            Stage stage = new Stage();
            try {
                NavigationService navigation = new NavigationService(
                        stage,
                        RESOURCES,
                        ApplicationControllerFactory.available(context, sessionCoordinator(context), examResultService(), accountSessionService(), currentUserResultsService(), publishedAssessmentQueryService(), Optional.empty(),
                        new FileSystemPassportImageLocator(temporaryDirectory),
                        ignored -> true,
                        RESOURCES)
                );
                navigation.show(View.START);
                Parent startRoot = stage.getScene().getRoot();
                navigation.show(View.CATALOGUE);

                assertTrue(navigation.canGoBack());
                navigation.goBack();
                assertSame(startRoot, stage.getScene().getRoot());
                assertFalse(navigation.canGoBack());
            } finally {
                stage.close();
            }
        });
    }

    @Test
    void replaceDoesNotAddTheReplacedRootToHistory() throws Exception {
        Path database = temporaryDirectory.resolve("navigation-replace.sqlite");
        CatalogueTestSupport.importCatalogue(database);
        CatalogueApplicationContext context = CatalogueApplicationContext.openReadOnly(database);

        onFxThread(() -> {
            Stage stage = new Stage();
            try {
                NavigationService navigation = new NavigationService(
                        stage,
                        RESOURCES,
                        ApplicationControllerFactory.available(context, sessionCoordinator(context), examResultService(), accountSessionService(), currentUserResultsService(), publishedAssessmentQueryService(), Optional.empty(),
                        new FileSystemPassportImageLocator(temporaryDirectory),
                        ignored -> true,
                        RESOURCES)
                );
                navigation.show(View.START);
                Parent startRoot = stage.getScene().getRoot();
                navigation.show(View.CATALOGUE);
                Parent catalogueRoot = stage.getScene().getRoot();

                navigation.replace(View.WORLD_MAP);

                assertNotSame(catalogueRoot, stage.getScene().getRoot());
                assertTrue(navigation.canGoBack());
                navigation.goBack();
                assertSame(startRoot, stage.getScene().getRoot());
                assertFalse(navigation.canGoBack());
            } finally {
                stage.close();
            }
        });
    }

    @Test
    void resetToClearsNavigationHistory() throws Exception {
        Path database = temporaryDirectory.resolve("navigation-reset.sqlite");
        CatalogueTestSupport.importCatalogue(database);
        CatalogueApplicationContext context = CatalogueApplicationContext.openReadOnly(database);

        onFxThread(() -> {
            Stage stage = new Stage();
            try {
                NavigationService navigation = new NavigationService(
                        stage,
                        RESOURCES,
                        ApplicationControllerFactory.available(context, sessionCoordinator(context), examResultService(), accountSessionService(), currentUserResultsService(), publishedAssessmentQueryService(), Optional.empty(),
                        new FileSystemPassportImageLocator(temporaryDirectory),
                        ignored -> true,
                        RESOURCES)
                );
                navigation.show(View.START);
                navigation.show(View.CATALOGUE);
                navigation.resetTo(View.START);
                Parent resetRoot = stage.getScene().getRoot();

                assertFalse(navigation.canGoBack());
                navigation.goBack();
                assertSame(resetRoot, stage.getScene().getRoot());
            } finally {
                stage.close();
            }
        });
    }

    @Test
    void administratorCreatesVersionsLinksManagedImagesAndArchivesThroughQuestionBank()
            throws Exception {
        Path catalogueDatabase = temporaryDirectory.resolve("question-bank-catalogue.sqlite");
        Path applicationDatabase = temporaryDirectory.resolve("question-bank-application.sqlite");
        Path mediaRoot = temporaryDirectory.resolve("question-bank-media");
        CatalogueTestSupport.importCatalogue(catalogueDatabase);
        CatalogueApplicationContext catalogue =
                CatalogueApplicationContext.openReadOnly(catalogueDatabase);
        ApplicationDatabaseContext application =
                ApplicationDatabaseContext.open(applicationDatabase, mediaRoot);
        loginAdministrator(application, "question-bank-admin");
        Path corruptImage = temporaryDirectory.resolve("question-bank-corrupt.png");
        Files.writeString(corruptImage, "not an image");
        Path questionImage = writeUiImage(
                temporaryDirectory.resolve("question-bank-question.png"), 6, 4
        );
        Path optionImage = writeUiImage(
                temporaryDirectory.resolve("question-bank-option.png"), 5, 3
        );
        Deque<Path> selectedImages = new ArrayDeque<>(List.of(
                corruptImage, questionImage, optionImage
        ));
        Deque<Boolean> archiveAnswers = new ArrayDeque<>(List.of(false, true));

        onFxThread(() -> {
            Stage stage = new Stage();
            try {
                ApplicationControllerFactory factory = questionBankFactory(
                        catalogue,
                        application,
                        owner -> Optional.ofNullable(selectedImages.pollFirst()),
                        prompt -> archiveAnswers.removeFirst(),
                        temporaryDirectory
                );
                NavigationService navigation = new NavigationService(stage, RESOURCES, factory);
                navigation.show(View.START);
                stage.show();

                Parent startRoot = stage.getScene().getRoot();
                Button questionBankButton = control(
                        startRoot, "#questionBankButton", Button.class
                );
                assertTrue(questionBankButton.isVisible());
                assertTrue(questionBankButton.isManaged());
                questionBankButton.fire();

                Parent bankRoot = stage.getScene().getRoot();
                @SuppressWarnings("unchecked")
                TableView<QuestionBankItemPresentation> table = control(
                        bankRoot, "#questionsTable", TableView.class
                );
                assertTrue(table.getItems().isEmpty());
                assertEquals(
                        RESOURCES.getString("questionBank.empty"),
                        control(bankRoot, "#statusLabel", Label.class).getText()
                );
                control(bankRoot, "#createQuestionButton", Button.class).fire();

                Parent editorRoot = stage.getScene().getRoot();
                editorRoot.applyCss();
                editorRoot.layout();
                control(editorRoot, "#applicabilityComboBox", ComboBox.class)
                        .getSelectionModel().select(QuestionApplicability.unclassified());
                control(editorRoot, "#saveButton", Button.class).fire();
                assertEquals(
                        RESOURCES.getString("questionBank.validation.invalid"),
                        control(editorRoot, "#statusLabel", Label.class).getText()
                );
                assertTrue(application.adminQuestionService().listQuestions().isEmpty());

                control(editorRoot, "#questionMediaImportButton", Button.class).fire();
                assertEquals(
                        RESOURCES.getString("questionBank.media.invalid"),
                        control(editorRoot, "#statusLabel", Label.class).getText()
                );
                control(editorRoot, "#questionMediaImportButton", Button.class).fire();
                control(editorRoot, "#optionMediaImport-1", Button.class).fire();
                control(editorRoot, "#promptField", TextArea.class)
                        .setText("Which answer is correct?");
                control(editorRoot, "#instructionsField", TextArea.class)
                        .setText("Choose one answer.");
                control(editorRoot, "#explanationField", TextArea.class)
                        .setText("The first option is correct.");
                control(editorRoot, "#difficultyField", TextField.class).setText("basic");
                control(editorRoot, "#optionText-0", TextField.class).setText("Correct");
                control(editorRoot, "#optionText-1", TextField.class).setText("Wrong");
                control(editorRoot, "#optionCorrect-0", RadioButton.class).setSelected(true);
                control(editorRoot, "#saveButton", Button.class).fire();

                assertEquals(
                        RESOURCES.getString("questionBank.saveSuccess"),
                        control(editorRoot, "#statusLabel", Label.class).getText()
                );
                List<Question> questions = application.adminQuestionService().listQuestions();
                assertEquals(1, questions.size());
                Question question = questions.getFirst();
                List<QuestionVersion> initialHistory = application.adminQuestionService()
                        .listQuestionVersions(question.questionId());
                assertEquals(1, initialHistory.size());
                QuestionVersion firstVersion = initialHistory.getFirst();
                assertTrue(firstVersion.mediaId().isPresent());
                assertTrue(firstVersion.options().get(1).mediaId().isPresent());
                assertNotNull(control(
                        editorRoot, "#questionMediaPreview", ImageView.class
                ).getImage());
                assertNotNull(control(
                        editorRoot, "#optionMediaPreview-1", ImageView.class
                ).getImage());
                Path questionManagedFile = application.adminMediaService().resolveImage(
                        firstVersion.mediaId().orElseThrow()
                );
                Path optionManagedFile = application.adminMediaService().resolveImage(
                        firstVersion.options().get(1).mediaId().orElseThrow()
                );

                control(editorRoot, "#editorBackButton", Button.class).fire();
                assertSame(bankRoot, stage.getScene().getRoot());
                assertEquals(1, table.getItems().size());
                table.getSelectionModel().selectFirst();
                control(bankRoot, "#editButton", Button.class).fire();

                Parent editRoot = stage.getScene().getRoot();
                editRoot.applyCss();
                editRoot.layout();
                assertNotNull(control(
                        editRoot, "#questionMediaPreview", ImageView.class
                ).getImage());
                assertNotNull(control(
                        editRoot, "#optionMediaPreview-1", ImageView.class
                ).getImage());
                control(editRoot, "#promptField", TextArea.class)
                        .setText("Updated immutable prompt");
                control(editRoot, "#saveButton", Button.class).fire();

                List<QuestionVersion> updatedHistory = application.adminQuestionService()
                        .listQuestionVersions(question.questionId());
                assertAll(
                        () -> assertEquals(2, updatedHistory.size()),
                        () -> assertEquals(
                                "Which answer is correct?", updatedHistory.getFirst().prompt()
                        ),
                        () -> assertEquals(
                                "Updated immutable prompt", updatedHistory.getLast().prompt()
                        )
                );
                control(editRoot, "#editorBackButton", Button.class).fire();
                table.getSelectionModel().selectFirst();
                control(bankRoot, "#activateButton", Button.class).fire();
                assertEquals(
                        QuestionLifecycleState.ACTIVE,
                        application.adminQuestionService()
                                .findQuestion(question.questionId()).orElseThrow().lifecycleState()
                );

                table.getSelectionModel().selectFirst();
                control(bankRoot, "#archiveButton", Button.class).fire();
                assertEquals(
                        QuestionLifecycleState.ACTIVE,
                        application.adminQuestionService()
                                .findQuestion(question.questionId()).orElseThrow().lifecycleState()
                );
                control(bankRoot, "#archiveButton", Button.class).fire();
                assertEquals(
                        QuestionLifecycleState.ARCHIVED,
                        application.adminQuestionService()
                                .findQuestion(question.questionId()).orElseThrow().lifecycleState()
                );
                table.getSelectionModel().selectFirst();
                Button archivedOpenButton = control(
                        bankRoot, "#editButton", Button.class
                );
                assertFalse(archivedOpenButton.isDisabled());
                assertEquals(
                        RESOURCES.getString("questionBank.view"),
                        archivedOpenButton.getText()
                );
                assertTrue(Files.isRegularFile(questionManagedFile));
                assertTrue(Files.isRegularFile(optionManagedFile));

                Files.delete(questionManagedFile);
                archivedOpenButton.fire();
                Parent archivedEditorRoot = stage.getScene().getRoot();
                archivedEditorRoot.applyCss();
                archivedEditorRoot.layout();
                assertEquals(
                        RESOURCES.getString("questionBank.editor.viewTitle"),
                        control(
                                archivedEditorRoot, "#editorTitleLabel", Label.class
                        ).getText()
                );
                Label archivedStatus = control(
                        archivedEditorRoot, "#statusLabel", Label.class
                );
                assertTrue(archivedStatus.getStyleClass().contains("support-label"));
                assertFalse(archivedStatus.getStyleClass().contains("success-label"));
                assertTrue(control(
                        archivedEditorRoot, "#saveButton", Button.class
                ).isDisabled());
                assertFalse(control(
                        archivedEditorRoot, "#promptField", TextArea.class
                ).isEditable());
                assertNull(control(
                        archivedEditorRoot, "#questionMediaPreview", ImageView.class
                ).getImage());
                assertEquals(
                        RESOURCES.getString("questionBank.media.previewMissing"),
                        control(
                                archivedEditorRoot,
                                "#questionMediaStatusLabel",
                                Label.class
                        ).getText()
                );
                assertNotNull(control(
                        archivedEditorRoot, "#optionMediaPreview-1", ImageView.class
                ).getImage());
            } finally {
                stage.close();
            }
        });
    }

    @Test
    void questionBankFiltersEveryLifecycleAndShowsRepositoryFailure() throws Exception {
        Path catalogueDatabase = temporaryDirectory.resolve("question-filter-catalogue.sqlite");
        Path applicationDatabase = temporaryDirectory.resolve("question-filter-application.sqlite");
        CatalogueTestSupport.importCatalogue(catalogueDatabase);
        CatalogueApplicationContext catalogue =
                CatalogueApplicationContext.openReadOnly(catalogueDatabase);
        ApplicationDatabaseContext application = ApplicationDatabaseContext.open(
                applicationDatabase, temporaryDirectory.resolve("question-filter-media")
        );
        loginAdministrator(application, "filter-admin");
        Question draft = application.adminQuestionService().createDraftQuestion(
                authoredInput("Draft question")
        );
        Question active = application.adminQuestionService().createDraftQuestion(
                authoredInput("Active question")
        );
        application.adminQuestionService().activateQuestion(active.questionId());
        Question archived = application.adminQuestionService().createDraftQuestion(
                authoredInput("Archived question")
        );
        application.adminQuestionService().archiveQuestion(archived.questionId());

        onFxThread(() -> {
            Stage stage = new Stage();
            try {
                ApplicationControllerFactory factory = questionBankFactory(
                        catalogue,
                        application,
                        owner -> Optional.empty(),
                        prompt -> false,
                        temporaryDirectory
                );
                NavigationService navigation = new NavigationService(stage, RESOURCES, factory);
                navigation.show(View.QUESTION_BANK);
                stage.show();
                Parent root = stage.getScene().getRoot();
                @SuppressWarnings("unchecked")
                TableView<QuestionBankItemPresentation> table = control(
                        root, "#questionsTable", TableView.class
                );
                @SuppressWarnings("unchecked")
                ComboBox<Object> filter = control(root, "#lifecycleFilter", ComboBox.class);

                assertEquals(3, table.getItems().size());
                filter.getSelectionModel().select(1);
                assertEquals(
                        List.of(draft.questionId()),
                        table.getItems().stream()
                                .map(QuestionBankItemPresentation::questionId)
                                .toList()
                );
                filter.getSelectionModel().select(2);
                assertEquals(
                        List.of(active.questionId()),
                        table.getItems().stream()
                                .map(QuestionBankItemPresentation::questionId)
                                .toList()
                );
                filter.getSelectionModel().select(3);
                assertEquals(
                        List.of(archived.questionId()),
                        table.getItems().stream()
                                .map(QuestionBankItemPresentation::questionId)
                                .toList()
                );
            } finally {
                stage.close();
            }
        });

        Path failureDatabase = temporaryDirectory.resolve("question-failure-application.sqlite");
        ApplicationDatabaseContext failingApplication = ApplicationDatabaseContext.open(
                failureDatabase, temporaryDirectory.resolve("question-failure-media")
        );
        loginAdministrator(failingApplication, "failure-admin");
        try (Connection connection =
                     new SQLiteConnectionProvider(failureDatabase).getConnection();
             Statement statement = connection.createStatement()) {
            statement.execute("ALTER TABLE questions RENAME TO unavailable_questions");
        }

        onFxThread(() -> {
            Stage stage = new Stage();
            try {
                ApplicationControllerFactory factory = questionBankFactory(
                        catalogue,
                        failingApplication,
                        owner -> Optional.empty(),
                        prompt -> false,
                        temporaryDirectory
                );
                NavigationService navigation = new NavigationService(stage, RESOURCES, factory);
                navigation.show(View.QUESTION_BANK);
                stage.show();
                Parent root = stage.getScene().getRoot();
                assertEquals(
                        RESOURCES.getString("questionBank.error.load"),
                        control(root, "#statusLabel", Label.class).getText()
                );
                @SuppressWarnings("unchecked")
                TableView<QuestionBankItemPresentation> table = control(
                        root, "#questionsTable", TableView.class
                );
                assertTrue(table.getItems().isEmpty());
            } finally {
                stage.close();
            }
        });
    }

    @Test
    void userAnonymousAndInactiveAdministratorCannotEnterQuestionBank() throws Exception {
        Path catalogueDatabase = temporaryDirectory.resolve("question-denied-catalogue.sqlite");
        Path applicationDatabase = temporaryDirectory.resolve("question-denied-application.sqlite");
        CatalogueTestSupport.importCatalogue(catalogueDatabase);
        CatalogueApplicationContext catalogue =
                CatalogueApplicationContext.openReadOnly(catalogueDatabase);
        ApplicationDatabaseContext application = ApplicationDatabaseContext.open(
                applicationDatabase, temporaryDirectory.resolve("question-denied-media")
        );
        Instant createdAt = Instant.parse("2026-10-08T10:00:00Z");
        User ordinary = application.userRepository().create(new NewUser(
                "question-user", "Question User", "encoded-test-hash",
                UserRole.USER, createdAt
        ));
        User administrator = application.userRepository().create(new NewUser(
                "inactive-question-admin", "Inactive Admin", "encoded-test-hash",
                UserRole.ADMIN, createdAt
        ));

        onFxThread(() -> {
            Stage stage = new Stage();
            try {
                ApplicationControllerFactory factory = questionBankFactory(
                        catalogue,
                        application,
                        owner -> Optional.empty(),
                        prompt -> false,
                        temporaryDirectory
                );
                NavigationService navigation = new NavigationService(stage, RESOURCES, factory);

                application.currentUserSession().logout();
                assertQuestionBankDenied(stage, navigation, factory);

                application.currentUserSession().login(AuthenticatedUser.from(ordinary));
                assertQuestionBankDenied(stage, navigation, factory);

                application.currentUserSession().login(AuthenticatedUser.from(administrator));
                application.userRepository().update(new User(
                        administrator.id(),
                        administrator.username(),
                        administrator.displayName(),
                        administrator.passwordHash(),
                        administrator.role(),
                        false,
                        administrator.createdAt(),
                        administrator.updatedAt().plusSeconds(1)
                ));
                assertQuestionBankDenied(stage, navigation, factory);
            } finally {
                stage.close();
            }
        });
    }

    @Test
    void administratorBuildsPublishesVersionsAndArchivesAssessmentThroughUi()
            throws Exception {
        Path catalogueDatabase = temporaryDirectory.resolve("assessment-ui-catalogue.sqlite");
        Path applicationDatabase = temporaryDirectory.resolve("assessment-ui-application.sqlite");
        CatalogueTestSupport.importCatalogue(catalogueDatabase);
        CatalogueApplicationContext catalogue =
                CatalogueApplicationContext.openReadOnly(catalogueDatabase);
        ApplicationDatabaseContext application = ApplicationDatabaseContext.open(
                applicationDatabase, temporaryDirectory.resolve("assessment-ui-media")
        );
        loginAdministrator(application, "assessment-admin");
        Question firstQuestion = application.adminQuestionService().createDraftQuestion(
                authoredInput("First assessment question")
        );
        Question secondQuestion = application.adminQuestionService().createDraftQuestion(
                authoredInput("Second assessment question")
        );
        application.adminQuestionService().activateQuestion(firstQuestion.questionId());
        application.adminQuestionService().activateQuestion(secondQuestion.questionId());
        QuestionVersion firstQuestionVersion = application.adminQuestionService()
                .listQuestionVersions(firstQuestion.questionId()).getLast();
        QuestionVersion secondQuestionVersion = application.adminQuestionService()
                .listQuestionVersions(secondQuestion.questionId()).getLast();
        Deque<Boolean> publishAnswers = new ArrayDeque<>(
                List.of(true, false, true, true)
        );
        Deque<Boolean> archiveAnswers = new ArrayDeque<>(List.of(false, true));
        AssessmentActionConfirmation confirmations = new AssessmentActionConfirmation() {
            @Override
            public boolean confirmPublish(String title, int questionCount) {
                return publishAnswers.removeFirst();
            }

            @Override
            public boolean confirmArchive(String title) {
                return archiveAnswers.removeFirst();
            }
        };

        onFxThread(() -> {
            Stage stage = new Stage();
            try {
                ApplicationControllerFactory factory = assessmentBuilderFactory(
                        catalogue, application, confirmations, temporaryDirectory
                );
                NavigationService navigation = new NavigationService(stage, RESOURCES, factory);
                navigation.show(View.START);
                stage.show();

                Parent startRoot = stage.getScene().getRoot();
                Button builderEntry = control(
                        startRoot, "#assessmentBuilderButton", Button.class
                );
                assertTrue(builderEntry.isVisible());
                assertTrue(builderEntry.isManaged());
                builderEntry.fire();

                Parent listRoot = stage.getScene().getRoot();
                @SuppressWarnings("unchecked")
                TableView<AssessmentListItemPresentation> assessmentTable = control(
                        listRoot, "#assessmentsTable", TableView.class
                );
                assertTrue(assessmentTable.getItems().isEmpty());
                control(listRoot, "#createAssessmentButton", Button.class).fire();

                Parent builderRoot = stage.getScene().getRoot();
                builderRoot.applyCss();
                builderRoot.layout();
                control(builderRoot, "#titleField", TextField.class).setText("Border test");
                control(builderRoot, "#descriptionField", TextArea.class)
                        .setText("Immutable authored test");
                control(builderRoot, "#saveButton", Button.class).fire();

                AssessmentDraftDefinition created = application.adminAssessmentService()
                        .previewDraftDefinition(
                                application.adminAssessmentService().listAssessments()
                                        .getFirst().assessmentId()
                        );
                String assessmentId = created.assessment().assessmentId();
                assertEquals(AssessmentState.DRAFT, created.assessment().state());

                control(builderRoot, "#publishButton", Button.class).fire();
                assertEquals(
                        RESOURCES.getString(
                                "assessmentBuilder.preflight.EMPTY_ASSESSMENT"
                        ),
                        control(builderRoot, "#statusLabel", Label.class).getText()
                );
                assertTrue(application.adminAssessmentService()
                        .listVersions(assessmentId).isEmpty());

                @SuppressWarnings("unchecked")
                ListView<AssessmentQuestionPresentation> available = control(
                        builderRoot, "#availableQuestionsList", ListView.class
                );
                @SuppressWarnings("unchecked")
                ListView<AssessmentQuestionPresentation> selected = control(
                        builderRoot, "#selectedQuestionsList", ListView.class
                );
                assertEquals(2, available.getItems().size());
                available.getSelectionModel().selectFirst();
                control(builderRoot, "#addQuestionButton", Button.class).fire();
                available.getSelectionModel().selectFirst();
                control(builderRoot, "#addQuestionButton", Button.class).fire();
                assertEquals(2, selected.getItems().size());
                selected.getSelectionModel().select(1);
                control(builderRoot, "#moveUpButton", Button.class).fire();
                assertEquals(
                        List.of(
                                secondQuestionVersion.versionId(),
                                firstQuestionVersion.versionId()
                        ),
                        selected.getItems().stream()
                                .map(AssessmentQuestionPresentation::versionId)
                                .toList()
                );

                @SuppressWarnings("unchecked")
                ComboBox<AssessmentOrderingPolicy> ordering = control(
                        builderRoot, "#orderingPolicyComboBox", ComboBox.class
                );
                ordering.getSelectionModel().select(AssessmentOrderingPolicy.SEEDED_RANDOM);
                control(builderRoot, "#randomizeOptionsCheckBox", CheckBox.class)
                        .setSelected(true);
                control(builderRoot, "#durationField", TextField.class).setText("30");
                control(builderRoot, "#passThresholdField", TextField.class).setText("70");
                control(builderRoot, "#saveButton", Button.class).fire();

                AssessmentDraftDefinition configured = application.adminAssessmentService()
                        .previewDraftDefinition(assessmentId);
                assertAll(
                        () -> assertEquals(
                                AssessmentOrderingPolicy.SEEDED_RANDOM,
                                configured.draft().orderingPolicy()
                        ),
                        () -> assertTrue(configured.draft().randomizeOptions()),
                        () -> assertEquals(
                                Optional.of(Duration.ofMinutes(30)),
                                configured.draft().duration()
                        ),
                        () -> assertEquals(
                                OptionalInt.of(70),
                                configured.draft().passThresholdPercent()
                        )
                );

                control(builderRoot, "#publishButton", Button.class).fire();
                assertEquals(
                        RESOURCES.getString("assessmentBuilder.publish.cancelled"),
                        control(builderRoot, "#statusLabel", Label.class).getText()
                );
                assertEquals(
                        AssessmentState.DRAFT,
                        application.adminAssessmentService().findAssessment(assessmentId)
                                .orElseThrow().state()
                );
                control(builderRoot, "#publishButton", Button.class).fire();

                AssessmentVersion firstPublished = application.adminAssessmentService()
                        .listVersions(assessmentId).getFirst();
                assertAll(
                        () -> assertEquals(1, firstPublished.versionNumber()),
                        () -> assertEquals(
                                List.of(
                                        secondQuestionVersion.versionId(),
                                        firstQuestionVersion.versionId()
                                ),
                                firstPublished.questionVersionIds()
                        ),
                        () -> assertFalse(control(
                                builderRoot, "#titleField", TextField.class
                        ).isEditable()),
                        () -> assertTrue(control(
                                builderRoot, "#saveButton", Button.class
                        ).isDisabled())
                );

                Button nextDraftButton = control(
                        builderRoot, "#newDraftButton", Button.class
                );
                assertTrue(nextDraftButton.isVisible());
                assertFalse(nextDraftButton.isDisabled());
                nextDraftButton.fire();
                assertTrue(control(
                        builderRoot, "#titleField", TextField.class
                ).isEditable());
                control(builderRoot, "#titleField", TextField.class)
                        .setText("Border test version 2");
                selected.getSelectionModel().select(1);
                control(builderRoot, "#removeQuestionButton", Button.class).fire();
                control(builderRoot, "#saveButton", Button.class).fire();
                control(builderRoot, "#publishButton", Button.class).fire();

                List<AssessmentVersion> versions = application.adminAssessmentService()
                        .listVersions(assessmentId);
                assertAll(
                        () -> assertEquals(2, versions.size()),
                        () -> assertEquals(firstPublished, versions.getFirst()),
                        () -> assertEquals(
                                "Border test version 2", versions.getLast().title()
                        ),
                        () -> assertEquals(
                                List.of(secondQuestionVersion.versionId()),
                                versions.getLast().questionVersionIds()
                        )
                );

                control(builderRoot, "#backButton", Button.class).fire();
                assertSame(listRoot, stage.getScene().getRoot());
                assertEquals(1, assessmentTable.getItems().size());
                assessmentTable.getSelectionModel().selectFirst();
                control(listRoot, "#archiveButton", Button.class).fire();
                assertEquals(
                        AssessmentState.PUBLISHED,
                        application.adminAssessmentService().findAssessment(assessmentId)
                                .orElseThrow().state()
                );
                control(listRoot, "#archiveButton", Button.class).fire();
                assertEquals(
                        AssessmentState.ARCHIVED,
                        application.adminAssessmentService().findAssessment(assessmentId)
                                .orElseThrow().state()
                );
                assessmentTable.getSelectionModel().selectFirst();
                control(listRoot, "#openButton", Button.class).fire();

                Parent archivedRoot = stage.getScene().getRoot();
                archivedRoot.applyCss();
                archivedRoot.layout();
                assertFalse(control(
                        archivedRoot, "#titleField", TextField.class
                ).isEditable());
                assertTrue(control(
                        archivedRoot, "#saveButton", Button.class
                ).isDisabled());
                assertFalse(control(
                        archivedRoot, "#newDraftButton", Button.class
                ).isVisible());
            } finally {
                stage.close();
            }
        });
    }

    @Test
    void assessmentListFiltersDraftPublishedAndArchived() throws Exception {
        Path catalogueDatabase = temporaryDirectory.resolve("assessment-filter-catalogue.sqlite");
        Path applicationDatabase = temporaryDirectory.resolve("assessment-filter-application.sqlite");
        CatalogueTestSupport.importCatalogue(catalogueDatabase);
        CatalogueApplicationContext catalogue =
                CatalogueApplicationContext.openReadOnly(catalogueDatabase);
        ApplicationDatabaseContext application = ApplicationDatabaseContext.open(
                applicationDatabase, temporaryDirectory.resolve("assessment-filter-media")
        );
        loginAdministrator(application, "assessment-filter-admin");
        Question question = application.adminQuestionService().createDraftQuestion(
                authoredInput("Assessment filter question")
        );
        application.adminQuestionService().activateQuestion(question.questionId());
        String questionVersionId = application.adminQuestionService()
                .listQuestionVersions(question.questionId()).getLast().versionId();
        AssessmentDraftDefinition draft = application.adminAssessmentService()
                .createDraftAssessment("Draft assessment", Optional.empty());
        AssessmentDraftDefinition publishedDraft = application.adminAssessmentService()
                .createDraftAssessment("Published assessment", Optional.empty());
        application.adminAssessmentService().selectQuestion(
                publishedDraft.assessment().assessmentId(), questionVersionId
        );
        application.adminAssessmentService().publish(
                publishedDraft.assessment().assessmentId()
        );
        AssessmentDraftDefinition archivedSeed = application.adminAssessmentService()
                .createDraftAssessment("Archived published assessment", Optional.empty());
        application.adminAssessmentService().selectQuestion(
                archivedSeed.assessment().assessmentId(), questionVersionId
        );
        application.adminAssessmentService().publish(
                archivedSeed.assessment().assessmentId()
        );
        AssessmentDraftDefinition archivedDraft = application.adminAssessmentService()
                .createNextDraft(archivedSeed.assessment().assessmentId());
        application.adminAssessmentService().updateDraftMetadata(
                archivedDraft.assessment().assessmentId(),
                "Archived assessment draft",
                Optional.empty()
        );
        application.adminAssessmentService().archiveAssessment(
                archivedDraft.assessment().assessmentId()
        );
        assertEquals(
                1,
                application.adminAssessmentService()
                        .listVersions(archivedDraft.assessment().assessmentId())
                        .size()
        );

        onFxThread(() -> {
            Stage stage = new Stage();
            try {
                ApplicationControllerFactory factory = assessmentBuilderFactory(
                        catalogue,
                        application,
                        alwaysConfirmAssessments(),
                        temporaryDirectory
                );
                NavigationService navigation = new NavigationService(stage, RESOURCES, factory);
                navigation.show(View.ASSESSMENT_LIST);
                stage.show();
                Parent root = stage.getScene().getRoot();
                @SuppressWarnings("unchecked")
                TableView<AssessmentListItemPresentation> table = control(
                        root, "#assessmentsTable", TableView.class
                );
                @SuppressWarnings("unchecked")
                ComboBox<Object> filter = control(root, "#lifecycleFilter", ComboBox.class);

                assertEquals(3, table.getItems().size());
                filter.getSelectionModel().select(1);
                assertEquals(
                        List.of(draft.assessment().assessmentId()),
                        table.getItems().stream()
                                .map(AssessmentListItemPresentation::assessmentId)
                                .toList()
                );
                filter.getSelectionModel().select(2);
                assertEquals(
                        List.of(publishedDraft.assessment().assessmentId()),
                        table.getItems().stream()
                                .map(AssessmentListItemPresentation::assessmentId)
                                .toList()
                );
                filter.getSelectionModel().select(3);
                assertEquals(
                        List.of(archivedDraft.assessment().assessmentId()),
                        table.getItems().stream()
                                .map(AssessmentListItemPresentation::assessmentId)
                                .toList()
                );
                table.getSelectionModel().selectFirst();
                control(root, "#openButton", Button.class).fire();
                Parent archivedDraftRoot = stage.getScene().getRoot();
                archivedDraftRoot.applyCss();
                archivedDraftRoot.layout();
                assertEquals(
                        RESOURCES.getString(
                                "assessmentBuilder.editor.archivedDraftTitle"
                        ),
                        control(
                                archivedDraftRoot, "#builderTitleLabel", Label.class
                        ).getText()
                );
                assertEquals(
                        "Archived assessment draft",
                        control(archivedDraftRoot, "#titleField", TextField.class).getText()
                );
                assertFalse(control(
                        archivedDraftRoot, "#titleField", TextField.class
                ).isEditable());
                assertTrue(control(
                        archivedDraftRoot, "#saveButton", Button.class
                ).isDisabled());
            } finally {
                stage.close();
            }
        });
    }

    @Test
    void userAnonymousAndInactiveAdministratorCannotEnterAssessmentBuilder()
            throws Exception {
        Path catalogueDatabase = temporaryDirectory.resolve("assessment-denied-catalogue.sqlite");
        Path applicationDatabase = temporaryDirectory.resolve("assessment-denied-application.sqlite");
        CatalogueTestSupport.importCatalogue(catalogueDatabase);
        CatalogueApplicationContext catalogue =
                CatalogueApplicationContext.openReadOnly(catalogueDatabase);
        ApplicationDatabaseContext application = ApplicationDatabaseContext.open(
                applicationDatabase, temporaryDirectory.resolve("assessment-denied-media")
        );
        Instant createdAt = Instant.parse("2026-10-08T10:00:00Z");
        User ordinary = application.userRepository().create(new NewUser(
                "assessment-user", "Assessment User", "encoded-test-hash",
                UserRole.USER, createdAt
        ));
        User administrator = application.userRepository().create(new NewUser(
                "inactive-assessment-admin", "Inactive Admin", "encoded-test-hash",
                UserRole.ADMIN, createdAt
        ));

        onFxThread(() -> {
            Stage stage = new Stage();
            try {
                ApplicationControllerFactory factory = assessmentBuilderFactory(
                        catalogue,
                        application,
                        alwaysConfirmAssessments(),
                        temporaryDirectory
                );
                NavigationService navigation = new NavigationService(stage, RESOURCES, factory);

                application.currentUserSession().logout();
                assertAssessmentBuilderDenied(stage, navigation, factory);

                application.currentUserSession().login(AuthenticatedUser.from(ordinary));
                assertAssessmentBuilderDenied(stage, navigation, factory);

                application.currentUserSession().login(AuthenticatedUser.from(administrator));
                application.userRepository().update(new User(
                        administrator.id(),
                        administrator.username(),
                        administrator.displayName(),
                        administrator.passwordHash(),
                        administrator.role(),
                        false,
                        administrator.createdAt(),
                        administrator.updatedAt().plusSeconds(1)
                ));
                assertAssessmentBuilderDenied(stage, navigation, factory);
            } finally {
                stage.close();
            }
        });
    }

    @Test
    void administratorCompletesIntegratedAuthoringFlowAndKeepsArchivedHistoryReadable()
            throws Exception {
        Path catalogueDatabase = temporaryDirectory.resolve(
                "admin-authoring-catalogue.sqlite"
        );
        Path applicationDatabase = temporaryDirectory.resolve(
                "admin-authoring-application.sqlite"
        );
        CatalogueTestSupport.importCatalogue(catalogueDatabase);
        CatalogueApplicationContext catalogue =
                CatalogueApplicationContext.openReadOnly(catalogueDatabase);
        ApplicationDatabaseContext application = ApplicationDatabaseContext.open(
                applicationDatabase, temporaryDirectory.resolve("admin-authoring-media")
        );
        loginAdministrator(application, "admin-authoring");

        onFxThread(() -> {
            Stage stage = new Stage();
            try {
                ApplicationControllerFactory factory = adminAuthoringFactory(
                        catalogue,
                        application,
                        owner -> Optional.empty(),
                        prompt -> true,
                        alwaysConfirmAssessments(),
                        temporaryDirectory
                );
                NavigationService navigation = new NavigationService(
                        stage, RESOURCES, factory
                );
                navigation.show(View.START);
                stage.show();
                Parent startRoot = stage.getScene().getRoot();

                control(startRoot, "#questionBankButton", Button.class).fire();
                Parent bankRoot = stage.getScene().getRoot();
                control(bankRoot, "#createQuestionButton", Button.class).fire();
                Parent editorRoot = stage.getScene().getRoot();
                editorRoot.applyCss();
                editorRoot.layout();
                control(editorRoot, "#promptField", TextArea.class)
                        .setText("Integrated active question");
                control(editorRoot, "#optionText-0", TextField.class).setText("Correct");
                control(editorRoot, "#optionText-1", TextField.class).setText("Wrong");
                control(editorRoot, "#optionCorrect-0", RadioButton.class)
                        .setSelected(true);
                control(editorRoot, "#applicabilityComboBox", ComboBox.class)
                        .getSelectionModel().select(QuestionApplicability.unclassified());
                control(editorRoot, "#saveButton", Button.class).fire();

                Question question = application.adminQuestionService()
                        .listQuestions().getFirst();
                QuestionVersion authoredVersion = application.adminQuestionService()
                        .listQuestionVersions(question.questionId()).getFirst();
                control(editorRoot, "#editorBackButton", Button.class).fire();
                assertSame(bankRoot, stage.getScene().getRoot());
                @SuppressWarnings("unchecked")
                TableView<QuestionBankItemPresentation> questionTable = control(
                        bankRoot, "#questionsTable", TableView.class
                );
                questionTable.getSelectionModel().selectFirst();
                control(bankRoot, "#activateButton", Button.class).fire();
                assertEquals(
                        QuestionLifecycleState.ACTIVE,
                        application.adminQuestionService()
                                .findQuestion(question.questionId())
                                .orElseThrow()
                                .lifecycleState()
                );
                control(bankRoot, "#backButton", Button.class).fire();
                assertSame(startRoot, stage.getScene().getRoot());

                control(startRoot, "#assessmentBuilderButton", Button.class).fire();
                Parent assessmentListRoot = stage.getScene().getRoot();
                control(
                        assessmentListRoot, "#createAssessmentButton", Button.class
                ).fire();
                Parent builderRoot = stage.getScene().getRoot();
                builderRoot.applyCss();
                builderRoot.layout();
                control(builderRoot, "#titleField", TextField.class)
                        .setText("Integrated assessment");
                control(builderRoot, "#saveButton", Button.class).fire();
                @SuppressWarnings("unchecked")
                ListView<AssessmentQuestionPresentation> availableQuestions = control(
                        builderRoot, "#availableQuestionsList", ListView.class
                );
                assertEquals(1, availableQuestions.getItems().size());
                assertEquals(
                        authoredVersion.versionId(),
                        availableQuestions.getItems().getFirst().versionId()
                );
                assertFalse(
                        availableQuestions.getItems().getFirst().toString()
                                .contains(authoredVersion.versionId())
                );
                availableQuestions.getSelectionModel().selectFirst();
                control(builderRoot, "#addQuestionButton", Button.class).fire();
                control(builderRoot, "#publishButton", Button.class).fire();

                AssessmentDefinition assessment = application.adminAssessmentService()
                        .listAssessments().getFirst();
                AssessmentVersion published = application.adminAssessmentService()
                        .listVersions(assessment.assessmentId()).getFirst();
                assertEquals(
                        List.of(authoredVersion.versionId()),
                        published.questionVersionIds()
                );
                assertFalse(control(
                        builderRoot, "#titleField", TextField.class
                ).isEditable());
                assertTrue(control(
                        builderRoot, "#saveButton", Button.class
                ).isDisabled());
                control(builderRoot, "#backButton", Button.class).fire();
                assertSame(assessmentListRoot, stage.getScene().getRoot());
                control(assessmentListRoot, "#backButton", Button.class).fire();
                assertSame(startRoot, stage.getScene().getRoot());

                control(startRoot, "#questionBankButton", Button.class).fire();
                Parent refreshedBankRoot = stage.getScene().getRoot();
                assertNotSame(bankRoot, refreshedBankRoot);
                @SuppressWarnings("unchecked")
                TableView<QuestionBankItemPresentation> refreshedQuestionTable = control(
                        refreshedBankRoot, "#questionsTable", TableView.class
                );
                refreshedQuestionTable.getSelectionModel().selectFirst();
                control(refreshedBankRoot, "#archiveButton", Button.class).fire();
                assertEquals(
                        QuestionLifecycleState.ARCHIVED,
                        application.adminQuestionService()
                                .findQuestion(question.questionId())
                                .orElseThrow()
                                .lifecycleState()
                );
                refreshedQuestionTable.getSelectionModel().selectFirst();
                Button viewQuestionButton = control(
                        refreshedBankRoot, "#editButton", Button.class
                );
                assertEquals(
                        RESOURCES.getString("questionBank.view"),
                        viewQuestionButton.getText()
                );
                assertFalse(viewQuestionButton.isDisabled());
                viewQuestionButton.fire();
                Parent archivedQuestionRoot = stage.getScene().getRoot();
                archivedQuestionRoot.applyCss();
                archivedQuestionRoot.layout();
                assertFalse(control(
                        archivedQuestionRoot, "#promptField", TextArea.class
                ).isEditable());
                assertEquals(
                        authoredVersion.prompt(),
                        control(
                                archivedQuestionRoot, "#promptField", TextArea.class
                        ).getText()
                );
                control(
                        archivedQuestionRoot, "#editorBackButton", Button.class
                ).fire();
                assertSame(refreshedBankRoot, stage.getScene().getRoot());
                control(refreshedBankRoot, "#backButton", Button.class).fire();
                assertSame(startRoot, stage.getScene().getRoot());

                control(startRoot, "#assessmentBuilderButton", Button.class).fire();
                Parent refreshedAssessmentListRoot = stage.getScene().getRoot();
                assertNotSame(assessmentListRoot, refreshedAssessmentListRoot);
                @SuppressWarnings("unchecked")
                TableView<AssessmentListItemPresentation> assessmentTable = control(
                        refreshedAssessmentListRoot,
                        "#assessmentsTable",
                        TableView.class
                );
                assessmentTable.getSelectionModel().selectFirst();
                control(
                        refreshedAssessmentListRoot, "#openButton", Button.class
                ).fire();
                Parent publishedRoot = stage.getScene().getRoot();
                publishedRoot.applyCss();
                publishedRoot.layout();
                @SuppressWarnings("unchecked")
                ListView<AssessmentQuestionPresentation> historicalQuestions = control(
                        publishedRoot, "#selectedQuestionsList", ListView.class
                );
                assertEquals(1, historicalQuestions.getItems().size());
                assertEquals(
                        authoredVersion.versionId(),
                        historicalQuestions.getItems().getFirst().versionId()
                );
                assertFalse(control(
                        publishedRoot, "#titleField", TextField.class
                ).isEditable());

                control(publishedRoot, "#newDraftButton", Button.class).fire();
                assertTrue(control(
                        publishedRoot, "#titleField", TextField.class
                ).isEditable());
                @SuppressWarnings("unchecked")
                ListView<AssessmentQuestionPresentation> refreshedAvailable = control(
                        publishedRoot, "#availableQuestionsList", ListView.class
                );
                assertTrue(refreshedAvailable.getItems().isEmpty());
                assertEquals(1, historicalQuestions.getItems().size());
                control(publishedRoot, "#publishButton", Button.class).fire();
                assertEquals(
                        RESOURCES.getString(
                                "assessmentBuilder.preflight.QUESTION_NOT_ACTIVE"
                        ),
                        control(publishedRoot, "#statusLabel", Label.class).getText()
                );
                assertEquals(
                        1,
                        application.adminAssessmentService()
                                .listVersions(assessment.assessmentId())
                                .size()
                );
            } finally {
                stage.close();
            }
        });
    }

    private static ApplicationControllerFactory adminAuthoringFactory(
            CatalogueApplicationContext catalogue,
            ApplicationDatabaseContext application,
            MediaSourceChooser mediaSourceChooser,
            QuestionArchiveConfirmation archiveConfirmation,
            AssessmentActionConfirmation actionConfirmation,
            Path assetRoot
    ) {
        QuizSessionCoordinator coordinator = sessionCoordinator(
                catalogue,
                () -> application.currentUserSession().currentUserIdOr(
                        QuizSessionCoordinator.ANONYMOUS_USER_ID
                )
        );
        return ApplicationControllerFactory.available(catalogue, coordinator, application.examResultService(), application.accountSessionService(), application.currentUserResultsService(), application.publishedAssessmentQueryService(), Optional.of(new AdminQuestionBankUiDependencies(
                application.adminQuestionService(),
                application.adminMediaService(),
                mediaSourceChooser,
                archiveConfirmation
        )),
        Optional.of(new AdminAssessmentUiDependencies(
                application.adminAssessmentService(),
                actionConfirmation
        )),
        new FileSystemPassportImageLocator(assetRoot),
        ignored -> true,
        RESOURCES);
    }

    private static ApplicationControllerFactory assessmentBuilderFactory(
            CatalogueApplicationContext catalogue,
            ApplicationDatabaseContext application,
            AssessmentActionConfirmation actionConfirmation,
            Path assetRoot
    ) {
        QuizSessionCoordinator coordinator = sessionCoordinator(
                catalogue,
                () -> application.currentUserSession().currentUserIdOr(
                        QuizSessionCoordinator.ANONYMOUS_USER_ID
                )
        );
        return ApplicationControllerFactory.available(catalogue, coordinator, application.examResultService(), application.accountSessionService(), application.currentUserResultsService(), application.publishedAssessmentQueryService(), Optional.empty(),
        Optional.of(new AdminAssessmentUiDependencies(
                application.adminAssessmentService(),
                actionConfirmation
        )),
        new FileSystemPassportImageLocator(assetRoot),
        ignored -> true,
        RESOURCES);
    }

    private static AssessmentActionConfirmation alwaysConfirmAssessments() {
        return new AssessmentActionConfirmation() {
            @Override
            public boolean confirmPublish(String title, int questionCount) {
                return true;
            }

            @Override
            public boolean confirmArchive(String title) {
                return true;
            }
        };
    }

    private static void assertAssessmentBuilderDenied(
            Stage stage,
            NavigationService navigation,
            ApplicationControllerFactory factory
    ) {
        navigation.resetTo(View.START);
        Parent startRoot = stage.getScene().getRoot();
        Button adminButton = control(
                startRoot, "#assessmentBuilderButton", Button.class
        );
        assertFalse(adminButton.isVisible());
        assertFalse(adminButton.isManaged());
        assertThrows(
                NavigationException.class,
                () -> navigation.show(View.ASSESSMENT_LIST)
        );
        assertSame(startRoot, stage.getScene().getRoot());
        assertThrows(
                AuthorizationException.class,
                () -> factory.create(AssessmentListController.class, navigation)
        );
        assertThrows(
                AuthorizationException.class,
                () -> factory.create(AssessmentBuilderController.class, navigation)
        );
    }

    private static ApplicationControllerFactory questionBankFactory(
            CatalogueApplicationContext catalogue,
            ApplicationDatabaseContext application,
            MediaSourceChooser mediaSourceChooser,
            QuestionArchiveConfirmation archiveConfirmation,
            Path assetRoot
    ) {
        QuizSessionCoordinator coordinator = sessionCoordinator(
                catalogue,
                () -> application.currentUserSession().currentUserIdOr(
                        QuizSessionCoordinator.ANONYMOUS_USER_ID
                )
        );
        return ApplicationControllerFactory.available(catalogue, coordinator, application.examResultService(), application.accountSessionService(), application.currentUserResultsService(), application.publishedAssessmentQueryService(), Optional.of(new AdminQuestionBankUiDependencies(
                application.adminQuestionService(),
                application.adminMediaService(),
                mediaSourceChooser,
                archiveConfirmation
        )),
        new FileSystemPassportImageLocator(assetRoot),
        ignored -> true,
        RESOURCES);
    }

    private static User loginAdministrator(
            ApplicationDatabaseContext application,
            String username
    ) {
        Instant now = Instant.parse("2026-10-08T09:00:00Z");
        User administrator = application.userRepository().create(new NewUser(
                username, "Question Bank Administrator", "encoded-test-hash",
                UserRole.ADMIN, now
        ));
        application.currentUserSession().login(AuthenticatedUser.from(administrator));
        return administrator;
    }

    private static QuestionVersionInput authoredInput(String prompt) {
        return new QuestionVersionInput(AuthoredQuestionType.THEORETICAL, prompt, Optional.empty(), Optional.empty(), Optional.empty(), List.of(
                new QuestionOption(
                        "option:" + prompt + ":correct", 0, "Correct", true,
                        Optional.empty()
                ),
                new QuestionOption(
                        "option:" + prompt + ":wrong", 1, "Wrong", false,
                        Optional.empty()
                )
        ), Optional.empty(), ua.passporttrainer.model.QuestionApplicability.unclassified());
    }

    private static Path writeUiImage(Path path, int width, int height) throws Exception {
        BufferedImage image = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
        assertTrue(ImageIO.write(image, "png", path.toFile()));
        return path;
    }

    private static void assertQuestionBankDenied(
            Stage stage,
            NavigationService navigation,
            ApplicationControllerFactory factory
    ) {
        navigation.resetTo(View.START);
        Parent startRoot = stage.getScene().getRoot();
        Button adminButton = control(startRoot, "#questionBankButton", Button.class);
        assertFalse(adminButton.isVisible());
        assertFalse(adminButton.isManaged());
        assertThrows(
                NavigationException.class,
                () -> navigation.show(View.QUESTION_BANK)
        );
        assertSame(startRoot, stage.getScene().getRoot());
        assertThrows(
                AuthorizationException.class,
                () -> factory.create(QuestionBankController.class, navigation)
        );
        assertThrows(NavigationException.class, () -> navigation.show(View.CATALOGUE_MEDIA_PICKER));
        assertThrows(AuthorizationException.class,
                () -> factory.create(ua.passporttrainer.controller.CatalogueMediaPickerController.class, navigation));
    }

    private TrainingUi openTrainingConfiguration(
            CatalogueApplicationContext context,
            QuizSessionCoordinator coordinator,
            PassportImageLocator imageLocator,
            SessionAbandonmentConfirmation abandonmentConfirmation
    ) {
        Stage stage = new Stage();
        ApplicationControllerFactory factory = ApplicationControllerFactory.available(context, coordinator, examResultService(), accountSessionService(), currentUserResultsService(), publishedAssessmentQueryService(), Optional.empty(),
        imageLocator,
        abandonmentConfirmation,
        RESOURCES);
        NavigationService navigation = new NavigationService(stage, RESOURCES, factory);
        navigation.show(View.START);
        stage.show();
        Parent startRoot = stage.getScene().getRoot();
        control(startRoot, "#modeSelectionButton", Button.class).fire();
        Parent modeRoot = stage.getScene().getRoot();
        control(modeRoot, "#trainingButton", Button.class).fire();
        Parent configurationRoot = stage.getScene().getRoot();
        return new TrainingUi(stage, navigation, modeRoot, configurationRoot);
    }

    private static void configureQuestionType(
            Parent configurationRoot,
            QuizQuestionType selectedType,
            int questionCount
    ) {
        control(
                configurationRoot, "#passportToCountryCheckBox", CheckBox.class
        ).setSelected(selectedType == QuizQuestionType.PASSPORT_TO_COUNTRY);
        control(
                configurationRoot, "#countryToPassportCheckBox", CheckBox.class
        ).setSelected(selectedType == QuizQuestionType.COUNTRY_TO_PASSPORT);
        control(
                configurationRoot, "#documentTypeCheckBox", CheckBox.class
        ).setSelected(selectedType == QuizQuestionType.DOCUMENT_TYPE);
        control(
                configurationRoot, "#findOrdinaryPassportCheckBox", CheckBox.class
        ).setSelected(selectedType == QuizQuestionType.FIND_ORDINARY_PASSPORT);
        @SuppressWarnings("unchecked")
        Spinner<Integer> spinner = control(
                configurationRoot, "#questionCountSpinner", Spinner.class
        );
        spinner.getValueFactory().setValue(questionCount);
    }

    private static List<ToggleButton> questionOptions(Parent questionRoot) {
        questionRoot.applyCss();
        return questionRoot.lookupAll(".question-option").stream()
                .map(ToggleButton.class::cast)
                .toList();
    }

    private static String visibleLabelText(Parent root) {
        root.applyCss();
        return java.util.stream.Stream.concat(root.lookupAll(".label").stream(), questionOptions(root).stream())
                .filter(javafx.scene.Node::isVisible).map(javafx.scene.control.Labeled.class::cast)
                .map(javafx.scene.control.Labeled::getText).collect(java.util.stream.Collectors.joining("\n"));
    }

    private static void assertProfessionalQuestionLabels(Parent root) {
        String visible = visibleLabelText(root);
        assertFalse(visible.toLowerCase(java.util.Locale.ROOT).contains("звичайний паспорт"));
        assertFalse(visible.contains("національний документ, що посвідчує особу"));
        assertFalse(visible.contains("не дипломатичний") || visible.contains("не службовий"));
        for (var code : ua.passporttrainer.model.DocumentType.values()) {
            assertFalse(visible.contains(code.name()), code.name());
        }
    }

    private static void selectQuestionOption(Parent questionRoot, String optionId) {
        ToggleButton option = questionOptions(questionRoot).stream()
                .filter(candidate -> optionId.equals(candidate.getUserData()))
                .findFirst()
                .orElseThrow();
        option.setSelected(true);
    }

    private static Parent navigationRootAfterBack(NavigationService navigation, Stage stage) {
        navigation.goBack();
        return stage.getScene().getRoot();
    }

    private static void awaitFxCondition(BooleanSupplier condition) throws Exception {
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(10);
        while (System.nanoTime() < deadline) {
            AtomicBoolean satisfied = new AtomicBoolean();
            onFxThread(() -> satisfied.set(condition.getAsBoolean()));
            if (satisfied.get()) {
                return;
            }
            Thread.sleep(20);
        }
        throw new AssertionError("JavaFX condition was not satisfied within 10 seconds");
    }

    private static QuizSessionCoordinator sessionCoordinator(CatalogueApplicationContext context) {
        return sessionCoordinator(context, () -> QuizSessionCoordinator.ANONYMOUS_USER_ID);
    }

    private static QuizSessionCoordinator sessionCoordinator(
            CatalogueApplicationContext context,
            LongSupplier currentUserIdSupplier
    ) {
        AtomicLong sessionIds = new AtomicLong(1L);
        AtomicLong seeds = new AtomicLong(100L);
        return new QuizSessionCoordinator(
                new GeneratedQuestionSetProvider(context.quizGenerationService()),
                new QuizSessionLifecycleService(Clock.fixed(Instant.EPOCH, ZoneOffset.UTC)),
                currentUserIdSupplier,
                sessionIds::getAndIncrement,
                seeds::getAndIncrement
        );
    }

    private static AssessmentVersion publishExamination(
            ApplicationDatabaseContext application, List<QuestionVersion> questions,
            Optional<Duration> duration, OptionalInt threshold
    ) {
        String id = application.adminAssessmentService().createDraftAssessment(
                "Published examination", Optional.of("An immutable authored attempt"))
                .assessment().assessmentId();
        for (var question : questions) application.adminAssessmentService().selectQuestion(id, question.versionId());
        application.adminAssessmentService().configurePolicies(id, AssessmentOrderingPolicy.FIXED,
                false, duration, threshold);
        return application.adminAssessmentService().publish(id);
    }

    private ExaminationUi openExaminationUi(
            Path root, ApplicationDatabaseContext application, MutableClock clock
    ) throws Exception {
        return openExaminationUi(root, application, clock, application.publishedAssessmentQueryService());
    }

    private ExaminationUi openExaminationUi(
            Path root, ApplicationDatabaseContext application, MutableClock clock,
            PublishedAssessmentQueryService publishedAssessments
    ) throws Exception {
        Path cataloguePath = root.resolve("runtime-catalogue.sqlite");
        CatalogueTestSupport.importCatalogue(cataloguePath);
        var catalogue = CatalogueApplicationContext.openReadOnly(cataloguePath);
        var locator = new FileSystemPassportImageLocator(root);
        AtomicLong ids = new AtomicLong(880);
        var generatedProvider = new GeneratedQuestionSetProvider(catalogue.quizGenerationService());
        var authoredProvider = new AuthoredQuestionSetProvider(publishedAssessments,
                application.mediaRepository(), application.managedMediaResolver(), locator);
        var coordinator = new QuizSessionCoordinator(new RoutingQuestionSetProvider(
                generatedProvider, authoredProvider,
                new ua.passporttrainer.service.HybridQuestionSetProvider(publishedAssessments, authoredProvider, generatedProvider)),
                new QuizSessionLifecycleService(clock),
                () -> application.currentUserSession().currentUserIdOr(0L), ids::incrementAndGet, () -> 123L);
        AtomicReference<ExaminationUi> result = new AtomicReference<>();
        onFxThread(() -> {
            Stage stage = new Stage();
            var factory = ApplicationControllerFactory.available(
                    catalogue, coordinator, application.examResultService(), application.accountSessionService(),
                    application.currentUserResultsService(), publishedAssessments,
                    Optional.empty(), Optional.empty(), locator, mode -> true, RESOURCES);
            var navigation = new NavigationService(stage, RESOURCES, factory);
            navigation.show(View.START);
            stage.setWidth(1100);
            stage.setHeight(800);
            stage.show();
            control(stage.getScene().getRoot(), "#modeSelectionButton", Button.class).fire();
            control(stage.getScene().getRoot(), "#examinationButton", Button.class).fire();
            result.set(new ExaminationUi(stage, navigation, coordinator));
        });
        return result.get();
    }

    private record ExaminationUi(Stage stage, NavigationService navigation, QuizSessionCoordinator coordinator) { }

    private ua.passporttrainer.service.PublishedAssessmentQueryService publishedAssessmentQueryService() {
        try {
            return ApplicationDatabaseContext.open(
                    temporaryDirectory.resolve("runtime-query.sqlite"),
                    temporaryDirectory.resolve("runtime-query-media")
            ).publishedAssessmentQueryService();
        } catch (Exception failure) {
            throw new IllegalStateException("Temporary runtime query fixture could not open", failure);
        }
    }

    private static ExamResultService examResultService() {
        return new ExamResultService(new TestResultRepository(false));
    }

    private static CurrentUserResultsService currentUserResultsService() {
        CurrentUserSession currentUserSession = new CurrentUserSession();
        UserRepository userRepository = new TestUserRepository();
        return new CurrentUserResultsService(
                currentUserSession,
                new AuthorizationService(currentUserSession, userRepository),
                new StatisticsService(new TestResultRepository(false))
        );
    }

    private static AccountSessionService accountSessionService() {
        UserRepository repository = new TestUserRepository();
        PasswordHasher passwordHasher = new TestPasswordHasher();
        Clock clock = Clock.fixed(Instant.EPOCH, ZoneOffset.UTC);
        return new AccountSessionService(
                new UserAccountService(repository, passwordHasher, clock),
                new AuthenticationService(repository, passwordHasher, clock),
                new CurrentUserSession()
        );
    }

    private static final class TestUserRepository implements UserRepository {

        private final Map<Long, User> users = new HashMap<>();
        private long nextId = 1L;

        @Override
        public boolean hasUsers() {
            return !users.isEmpty();
        }

        @Override
        public Optional<User> findById(long id) {
            return Optional.ofNullable(users.get(id));
        }

        @Override
        public Optional<User> findByUsername(String canonicalUsername) {
            return users.values().stream()
                    .filter(user -> user.username().equals(canonicalUsername))
                    .findFirst();
        }

        @Override
        public User create(NewUser newUser) {
            User user = new User(
                    nextId++,
                    newUser.username(),
                    newUser.displayName(),
                    newUser.passwordHash(),
                    newUser.role(),
                    true,
                    newUser.createdAt(),
                    newUser.createdAt()
            );
            users.put(user.id(), user);
            return user;
        }

        @Override
        public Optional<User> createIfEmpty(NewUser newUser) {
            return hasUsers() ? Optional.empty() : Optional.of(create(newUser));
        }

        @Override
        public User update(User user) {
            users.put(user.id(), user);
            return user;
        }
    }

    private static final class TestPasswordHasher implements PasswordHasher {

        @Override
        public String hash(char[] rawPassword) {
            return "test:" + String.valueOf(rawPassword);
        }

        @Override
        public boolean matches(char[] rawPassword, String encodedHash) {
            return encodedHash.equals(hash(rawPassword));
        }

        @Override
        public boolean needsRehash(String encodedHash) {
            return false;
        }
    }

    private static final class TestResultRepository implements ResultRepository {

        private boolean failNextSave;
        private ExamResult result;
        private int saveAttempts;

        private TestResultRepository(boolean failNextSave) {
            this.failNextSave = failNextSave;
        }

        @Override
        public ExamResult save(ExamResult candidate) {
            saveAttempts++;
            if (failNextSave) {
                failNextSave = false;
                throw new RepositoryAccessException("Simulated result save failure");
            }
            if (result == null) {
                result = candidate;
            }
            return result;
        }

        @Override
        public Optional<ExamResult> findById(long id) {
            return result != null && result.id() == id
                    ? Optional.of(result)
                    : Optional.empty();
        }

        @Override
        public List<ExamResult> findByUserId(long userId) {
            return result != null && result.userId() != null && result.userId() == userId
                    ? List.of(result)
                    : List.of();
        }
    }

    private static PassportRepository emptyPassportRepository() {
        return new PassportRepository() {
            @Override public List<ua.passporttrainer.model.LearningImage> findLearningImages() { return List.of(); }
            @Override
            public Optional<PassportDocument> findById(String id) {
                return Optional.empty();
            }

            @Override
            public List<PassportDocument> findByCountryId(String countryId) {
                return List.of();
            }

            @Override
            public List<PassportImage> findImagesByDocumentId(String passportDocumentId) {
                return List.of();
            }

            @Override
            public List<QuizCandidate> findQuizEligibleCandidates() {
                return List.of();
            }
        };
    }


    private static ResourceBundle resourcesWithoutMapGroupLabel() {
        return new ResourceBundle() {
            @Override
            protected Object handleGetObject(String key) {
                if ("map.group.europe".equals(key)) {
                    return null;
                }
                return RESOURCES.containsKey(key) ? RESOURCES.getObject(key) : null;
            }

            @Override
            public Enumeration<String> getKeys() {
                return java.util.Collections.enumeration(
                        RESOURCES.keySet().stream()
                                .filter(key -> !"map.group.europe".equals(key))
                                .toList()
                );
            }
        };
    }

    private static Bounds sceneBounds(SVGPath path) {
        return path.localToScene(path.getBoundsInLocal());
    }

    private static void assertContained(Bounds viewport, Bounds content, String description) {
        assertTrue(
                viewport.getMinX() <= content.getMinX()
                        && viewport.getMinY() <= content.getMinY()
                        && viewport.getMaxX() >= content.getMaxX()
                        && viewport.getMaxY() >= content.getMaxY(),
                description + " is outside the focused viewport"
        );
    }

    private static void assertReadableMetadata(Parent root, Label label) {
        var foreground = (javafx.scene.paint.Color) label.getTextFill();
        var paint = ((Region) root).getBackground().getFills().getFirst().getFill();
        var backdrops = paint instanceof javafx.scene.paint.LinearGradient gradient
                ? gradient.getStops().stream().map(javafx.scene.paint.Stop::getColor).toList()
                : List.of((javafx.scene.paint.Color) paint);
        for (var backdrop : backdrops) {
            double alpha = foreground.getOpacity();
            double text = relativeLuminance(
                    foreground.getRed() * alpha + backdrop.getRed() * (1 - alpha),
                    foreground.getGreen() * alpha + backdrop.getGreen() * (1 - alpha),
                    foreground.getBlue() * alpha + backdrop.getBlue() * (1 - alpha));
            double background = relativeLuminance(backdrop.getRed(), backdrop.getGreen(), backdrop.getBlue());
            double contrast = (Math.max(text, background) + 0.05) / (Math.min(text, background) + 0.05);
            assertTrue(contrast >= 4.5, "Terminology metadata must remain readable against the actual theme backdrop");
        }
    }

    private static double relativeLuminance(double red, double green, double blue) {
        return 0.2126 * linearChannel(red) + 0.7152 * linearChannel(green) + 0.0722 * linearChannel(blue);
    }

    private static double linearChannel(double value) {
        return value <= 0.04045 ? value / 12.92 : Math.pow((value + 0.055) / 1.055, 2.4);
    }

    private static void assertVisibleGeometry(
            Parent root,
            String selector,
            Bounds viewport,
            String description
    ) {
        SVGPath path = control(root, selector, SVGPath.class);
        Matcher matcher = SVG_NUMBER.matcher(path.getContent());
        boolean visible = false;
        while (matcher.find()) {
            double x = Double.parseDouble(matcher.group());
            if (!matcher.find()) {
                break;
            }
            double y = Double.parseDouble(matcher.group());
            Point2D point = path.localToScene(x, y);
            if (viewport.contains(point)) {
                visible = true;
                break;
            }
        }
        assertTrue(visible, description + " has no visible geometry in the focused viewport");
    }

    private static MouseEvent mouseEvent(
            javafx.event.EventType<MouseEvent> type,
            MouseButton button,
            int clickCount
    ) {
        return new MouseEvent(
                type,
                0, 0, 0, 0,
                button,
                clickCount,
                false, false, false, false,
                button == MouseButton.PRIMARY,
                false, false, false, false, true,
                null
        );
    }

    @org.junit.jupiter.api.AfterEach
    void closeNativeTestWindows() throws Exception {
        onFxThread(() -> {
            for (var window : List.copyOf(javafx.stage.Window.getWindows())) {
                window.hide();
                if (window instanceof Stage stage) stage.setScene(null);
            }
        });
    }

    private static <T> T control(Parent root, String selector, Class<T> type) {
        root.applyCss();
        return type.cast(root.lookup(selector));
    }

    private record TrainingUi(
            Stage stage,
            NavigationService navigation,
            Parent modeRoot,
            Parent configurationRoot
    ) {
    }

    private record OpenFlow(
            Stage stage,
            NavigationService navigation,
            Parent startRoot,
            Parent catalogueRoot,
            Parent passportRoot,
            Parent detailsRoot,
            ImageView imageView
    ) {
    }

    private static void onFxThread(ThrowingRunnable action) throws Exception {
        CountDownLatch finished = new CountDownLatch(1);
        AtomicReference<Throwable> failure = new AtomicReference<>();
        Platform.runLater(() -> {
            try {
                action.run();
            } catch (Throwable throwable) {
                failure.set(throwable);
            } finally {
                finished.countDown();
            }
        });
        assertTrue(finished.await(10, TimeUnit.SECONDS), "JavaFX operation did not finish");
        Throwable throwable = failure.get();
        if (throwable instanceof Exception exception) {
            throw exception;
        }
        if (throwable instanceof Error error) {
            throw error;
        }
    }

    @FunctionalInterface
    private interface ThrowingRunnable {
        void run() throws Exception;
    }
}
