package ua.passporttrainer.ui;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Path;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.ResourceBundle;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.atomic.AtomicReference;

import javafx.application.Platform;
import javafx.scene.Parent;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.RadioButton;
import javafx.scene.control.ToggleButton;
import javafx.scene.image.ImageView;
import javafx.stage.Stage;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import ua.passporttrainer.catalogue.CatalogueApplicationContext;
import ua.passporttrainer.controller.ApplicationControllerFactory;
import ua.passporttrainer.controller.SessionAbandonmentConfirmation;
import ua.passporttrainer.database.ApplicationDatabaseContext;
import ua.passporttrainer.image.FileSystemPassportImageLocator;
import ua.passporttrainer.model.BorderControlQuestion;
import ua.passporttrainer.model.QuizMode;
import ua.passporttrainer.navigation.NavigationService;
import ua.passporttrainer.navigation.View;
import ua.passporttrainer.repository.resource.ClasspathBorderControlQuestionRepository;
import ua.passporttrainer.service.BorderControlTestService;
import ua.passporttrainer.service.BorderControlTestSession;
import ua.passporttrainer.service.GeneratedQuestionSetProvider;
import ua.passporttrainer.service.QuizSessionCoordinator;
import ua.passporttrainer.service.QuizSessionLifecycleService;

class BorderControlUiSmokeTest {

    private static final ResourceBundle RESOURCES = ResourceBundle.getBundle("i18n.messages");
    private static final Path PRODUCTION_CATALOGUE =
            Path.of("data", "passport-catalogue", "passport-catalogue.sqlite");
    private static final Path PRODUCTION_ASSETS = Path.of("Зразки паспортних документів");

    @TempDir
    Path temporaryDirectory;

    @BeforeAll
    static void startJavaFx() throws InterruptedException {
        JavaFxTestToolkit.start();
    }

    @Test
    void completesAnImageBasedContinentTestWithExplanationsAndLegalBasis() throws Exception {
        CatalogueApplicationContext catalogue = CatalogueApplicationContext.openReadOnly(PRODUCTION_CATALOGUE);
        ApplicationDatabaseContext application =
                ApplicationDatabaseContext.open(temporaryDirectory.resolve("application.sqlite"));
        BorderControlTestService testService = new BorderControlTestService(
                ClasspathBorderControlQuestionRepository.loadDefault(), () -> 2026L
        );
        AtomicReference<QuizMode> confirmedMode = new AtomicReference<>();

        onFxThread(() -> {
            Stage stage = new Stage();
            try {
                NavigationService navigation = navigation(
                        stage, catalogue, application, testService, mode -> {
                            confirmedMode.set(mode);
                            return true;
                        }
                );
                navigation.show(View.START);
                stage.show();

                control(stage.getScene().getRoot(), "#modeSelectionButton", Button.class).fire();
                Parent modeRoot = stage.getScene().getRoot();
                Button borderControlButton = control(modeRoot, "#borderControlButton", Button.class);
                assertFalse(borderControlButton.isDisabled());
                borderControlButton.fire();

                Parent selectionRoot = stage.getScene().getRoot();
                RadioButton all = control(selectionRoot, "#scope-all", RadioButton.class);
                assertTrue(all.isSelected());
                selectionRoot.applyCss();
                List<String> scopes = selectionRoot.lookupAll(".border-control-scope-option").stream()
                        .map(node -> node.getId())
                        .toList();
                assertEquals(
                        List.of("scope-all", "scope-EUROPE", "scope-ASIA", "scope-AFRICA",
                                "scope-NORTH_AMERICA", "scope-SOUTH_AMERICA", "scope-AUSTRALIA",
                                "scope-OCEANIA"),
                        scopes
                );
                control(selectionRoot, "#scope-AUSTRALIA", RadioButton.class).setSelected(true);
                control(selectionRoot, "#startButton", Button.class).fire();

                BorderControlTestSession session = testService.currentSession().orElseThrow();
                int total = session.totalQuestions();
                assertTrue(total >= 5, "Australia should have at least five questions");
                assertTrue(session.questions().stream()
                        .allMatch(question -> question.continentId().equals("continent:australia")));

                boolean answerWrong = true;
                while (true) {
                    Parent questionRoot = stage.getScene().getRoot();
                    BorderControlQuestion question = session.currentQuestion();
                    ImageView image = control(questionRoot, "#documentImageView", ImageView.class);
                    assertNotNull(image.getImage(), question.id() + " image was not loaded");
                    assertFalse(image.getImage().isError(), question.id());
                    assertEquals(question.prompt(), control(questionRoot, "#promptLabel", Label.class).getText());
                    assertFalse(control(questionRoot, "#feedbackBox", javafx.scene.layout.VBox.class).isVisible());

                    String chosen = answerWrong
                            ? question.options().stream()
                                    .map(option -> option.id())
                                    .filter(id -> !id.equals(question.correctOptionId()))
                                    .findFirst()
                                    .orElseThrow()
                            : question.correctOptionId();
                    selectOption(questionRoot, chosen);
                    control(questionRoot, "#submitButton", Button.class).fire();

                    assertTrue(control(questionRoot, "#feedbackBox", javafx.scene.layout.VBox.class).isVisible());
                    String explanation = control(questionRoot, "#explanationLabel", Label.class).getText();
                    assertTrue(explanation.contains(question.explanation()), explanation);
                    String legalBasis = control(questionRoot, "#legalBasisLabel", Label.class).getText();
                    assertTrue(legalBasis.contains(question.legalBasis()), legalBasis);
                    assertEquals(
                            answerWrong,
                            control(questionRoot, "#feedbackLabel", Label.class)
                                    .getStyleClass().contains("feedback-incorrect")
                    );
                    assertTrue(control(questionRoot, "#submitButton", Button.class).isDisabled());

                    answerWrong = false;
                    boolean last = session.completed();
                    control(questionRoot, "#nextButton", Button.class).fire();
                    if (last) {
                        break;
                    }
                    assertSame(questionRoot, stage.getScene().getRoot());
                }

                Parent resultRoot = stage.getScene().getRoot();
                assertEquals(Integer.toString(total - 1), control(resultRoot, "#correctCountLabel", Label.class).getText());
                assertEquals("1", control(resultRoot, "#incorrectCountLabel", Label.class).getText());
                assertEquals(Integer.toString(total), control(resultRoot, "#totalCountLabel", Label.class).getText());
                assertEquals(
                        Math.round((total - 1) * 100.0 / total) + "%",
                        control(resultRoot, "#percentageLabel", Label.class).getText()
                );
                assertTrue(control(resultRoot, "#scopeLabel", Label.class).getText().contains("Австралія"));
                assertFalse(control(resultRoot, "#gradeLabel", Label.class).getText().isBlank());
                assertEquals(1, resultRoot.lookupAll(".mistake-card").size());
                assertFalse(resultRoot.lookupAll(".topic-row").isEmpty());
                Button retryMistakes = control(resultRoot, "#retryMistakesButton", Button.class);
                assertTrue(retryMistakes.isVisible());

                retryMistakes.fire();
                BorderControlTestSession review = testService.currentSession().orElseThrow();
                assertTrue(review.mistakesReview());
                assertEquals(1, review.totalQuestions());
                Parent reviewRoot = stage.getScene().getRoot();
                assertTrue(control(reviewRoot, "#modeChip", Label.class).isVisible());
                selectOption(reviewRoot, review.currentQuestion().correctOptionId());
                control(reviewRoot, "#submitButton", Button.class).fire();
                control(reviewRoot, "#nextButton", Button.class).fire();
                resultRoot = stage.getScene().getRoot();
                assertEquals("100%", control(resultRoot, "#percentageLabel", Label.class).getText());
                assertFalse(control(resultRoot, "#retryMistakesButton", Button.class).isVisible());
                assertTrue(resultRoot.lookupAll(".mistake-card").isEmpty());

                control(resultRoot, "#repeatButton", Button.class).fire();
                Parent repeatedRoot = stage.getScene().getRoot();
                control(repeatedRoot, "#documentImageView", ImageView.class);
                assertEquals(0, testService.currentSession().orElseThrow().answeredCount());

                control(repeatedRoot, "#backButton", Button.class).fire();
                assertEquals(QuizMode.TRAINING, confirmedMode.get());
                assertTrue(testService.currentSession().isEmpty());
                control(stage.getScene().getRoot(), "#startButton", Button.class);
            } finally {
                stage.close();
            }
        });
    }

    @Test
    void cancelledAbandonmentKeepsTheTestActive() throws Exception {
        CatalogueApplicationContext catalogue = CatalogueApplicationContext.openReadOnly(PRODUCTION_CATALOGUE);
        ApplicationDatabaseContext application =
                ApplicationDatabaseContext.open(temporaryDirectory.resolve("application-cancel.sqlite"));
        BorderControlTestService testService = new BorderControlTestService(
                ClasspathBorderControlQuestionRepository.loadDefault(), () -> 9L
        );

        onFxThread(() -> {
            Stage stage = new Stage();
            try {
                NavigationService navigation = navigation(
                        stage, catalogue, application, testService, ignored -> false
                );
                navigation.show(View.BORDER_CONTROL_SELECTION);
                stage.show();
                control(stage.getScene().getRoot(), "#scope-EUROPE", RadioButton.class).setSelected(true);
                control(stage.getScene().getRoot(), "#startButton", Button.class).fire();
                Parent questionRoot = stage.getScene().getRoot();

                control(questionRoot, "#backButton", Button.class).fire();

                assertSame(questionRoot, stage.getScene().getRoot());
                assertTrue(testService.currentSession().isPresent());
            } finally {
                stage.close();
            }
        });
    }

    @Test
    void defaultFactoryLoadsTheBundledBankAndEnablesTheMode() throws Exception {
        CatalogueApplicationContext catalogue = CatalogueApplicationContext.openReadOnly(PRODUCTION_CATALOGUE);
        ApplicationDatabaseContext application =
                ApplicationDatabaseContext.open(temporaryDirectory.resolve("application-default.sqlite"));

        onFxThread(() -> {
            Stage stage = new Stage();
            try {
                ApplicationControllerFactory factory = ApplicationControllerFactory.available(
                        catalogue,
                        coordinator(catalogue),
                        application.examResultService(),
                        application.accountSessionService(),
                        application.currentUserResultsService(),
                        new FileSystemPassportImageLocator(PRODUCTION_ASSETS),
                        ignored -> true,
                        RESOURCES
                );
                NavigationService navigation = new NavigationService(stage, RESOURCES, factory);
                navigation.show(View.MODE_SELECTION);
                stage.show();
                Button button = control(stage.getScene().getRoot(), "#borderControlButton", Button.class);
                assertFalse(button.isDisabled());
                button.fire();
                control(stage.getScene().getRoot(), "#scope-all", RadioButton.class);
            } finally {
                stage.close();
            }
        });
    }

    private static NavigationService navigation(
            Stage stage,
            CatalogueApplicationContext catalogue,
            ApplicationDatabaseContext application,
            BorderControlTestService testService,
            SessionAbandonmentConfirmation confirmation
    ) {
        ApplicationControllerFactory factory = ApplicationControllerFactory.available(
                catalogue,
                coordinator(catalogue),
                application.examResultService(),
                application.accountSessionService(),
                application.currentUserResultsService(),
                new FileSystemPassportImageLocator(PRODUCTION_ASSETS),
                confirmation,
                RESOURCES,
                testService
        );
        return new NavigationService(stage, RESOURCES, factory);
    }

    private static QuizSessionCoordinator coordinator(CatalogueApplicationContext catalogue) {
        AtomicLong ids = new AtomicLong(1L);
        return new QuizSessionCoordinator(
                new GeneratedQuestionSetProvider(catalogue.quizGenerationService()),
                new QuizSessionLifecycleService(Clock.fixed(Instant.EPOCH, ZoneOffset.UTC)),
                () -> QuizSessionCoordinator.ANONYMOUS_USER_ID,
                ids::getAndIncrement,
                ids::getAndIncrement
        );
    }

    private static void selectOption(Parent questionRoot, String optionId) {
        questionRoot.applyCss();
        ToggleButton option = questionRoot.lookupAll(".question-option").stream()
                .map(ToggleButton.class::cast)
                .filter(candidate -> optionId.equals(candidate.getUserData()))
                .findFirst()
                .orElseThrow();
        option.setSelected(true);
    }

    private static <T> T control(Parent root, String selector, Class<T> type) {
        root.applyCss();
        Object node = root.lookup(selector);
        assertNotNull(node, "Missing control " + selector);
        return type.cast(node);
    }

    private static void onFxThread(ThrowingRunnable action) throws Exception {
        CountDownLatch finished = new CountDownLatch(1);
        AtomicReference<Throwable> failure = new AtomicReference<>();
        AtomicBoolean ran = new AtomicBoolean();
        Platform.runLater(() -> {
            try {
                ran.set(true);
                action.run();
            } catch (Throwable throwable) {
                failure.set(throwable);
            } finally {
                finished.countDown();
            }
        });
        assertTrue(finished.await(30, TimeUnit.SECONDS), "JavaFX operation did not finish");
        assertTrue(ran.get());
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
