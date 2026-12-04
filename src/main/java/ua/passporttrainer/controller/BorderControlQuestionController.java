package ua.passporttrainer.controller;

import java.net.URI;
import java.time.Duration;
import java.text.MessageFormat;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.ResourceBundle;

import javafx.animation.Animation;
import javafx.animation.FadeTransition;
import javafx.animation.KeyFrame;
import javafx.animation.Timeline;
import javafx.fxml.FXML;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ProgressBar;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.ToggleButton;
import javafx.scene.control.ToggleGroup;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import ua.passporttrainer.image.PassportImageLocator;
import ua.passporttrainer.model.BorderControlOption;
import ua.passporttrainer.model.BorderControlQuestion;
import ua.passporttrainer.model.QuizMode;
import ua.passporttrainer.navigation.NavigationService;
import ua.passporttrainer.navigation.View;
import ua.passporttrainer.service.BorderControlAnswerResult;
import ua.passporttrainer.service.BorderControlTestService;
import ua.passporttrainer.service.BorderControlTestSession;

/** Presents one service-owned border-control question with its passport image and feedback. */
public final class BorderControlQuestionController {

    private final NavigationService navigationService;
    private final BorderControlTestService testService;
    private final PassportImageLocator imageLocator;
    private final SessionAbandonmentConfirmation abandonmentConfirmation;
    private final ResourceBundle resources;

    private final ToggleGroup optionGroup = new ToggleGroup();
    private final Map<String, ToggleButton> optionControls = new LinkedHashMap<>();
    private boolean answerSubmitted;
    private boolean lastQuestion;
    private boolean imageFailure;
    private Timeline timer;

    private static final double IMAGE_WIDTH = 300.0;
    private static final double IMAGE_HEIGHT = 320.0;
    private static final double ZOOMED_IMAGE_WIDTH = 620.0;
    private static final double ZOOMED_IMAGE_HEIGHT = 640.0;

    @FXML
    private BorderPane rootPane;
    @FXML
    private Label modeChip;
    @FXML
    private Label correctChip;
    @FXML
    private Label incorrectChip;
    @FXML
    private Label streakChip;
    @FXML
    private Label timerChip;
    @FXML
    private ProgressBar progressBar;
    @FXML
    private VBox questionContent;
    @FXML
    private ToggleButton zoomButton;

    @FXML
    private Label progressLabel;
    @FXML
    private Label topicLabel;
    @FXML
    private Label promptLabel;
    @FXML
    private Label errorLabel;
    @FXML
    private ScrollPane contentScrollPane;
    @FXML
    private StackPane documentImagePane;
    @FXML
    private ImageView documentImageView;
    @FXML
    private VBox optionsBox;
    @FXML
    private VBox feedbackBox;
    @FXML
    private Label feedbackLabel;
    @FXML
    private Label explanationLabel;
    @FXML
    private Label legalBasisLabel;
    @FXML
    private Button submitButton;
    @FXML
    private Button nextButton;

    public BorderControlQuestionController(
            NavigationService navigationService,
            BorderControlTestService testService,
            PassportImageLocator imageLocator,
            SessionAbandonmentConfirmation abandonmentConfirmation,
            ResourceBundle resources
    ) {
        this.navigationService = Objects.requireNonNull(navigationService, "navigationService");
        this.testService = Objects.requireNonNull(testService, "testService");
        this.imageLocator = Objects.requireNonNull(imageLocator, "imageLocator");
        this.abandonmentConfirmation = Objects.requireNonNull(
                abandonmentConfirmation, "abandonmentConfirmation"
        );
        this.resources = Objects.requireNonNull(resources, "resources");
    }

    @FXML
    private void initialize() {
        Objects.requireNonNull(progressLabel, "progressLabel was not injected");
        Objects.requireNonNull(topicLabel, "topicLabel was not injected");
        Objects.requireNonNull(promptLabel, "promptLabel was not injected");
        Objects.requireNonNull(errorLabel, "errorLabel was not injected");
        Objects.requireNonNull(contentScrollPane, "contentScrollPane was not injected");
        Objects.requireNonNull(documentImagePane, "documentImagePane was not injected");
        Objects.requireNonNull(documentImageView, "documentImageView was not injected");
        Objects.requireNonNull(optionsBox, "optionsBox was not injected");
        Objects.requireNonNull(feedbackBox, "feedbackBox was not injected");
        Objects.requireNonNull(feedbackLabel, "feedbackLabel was not injected");
        Objects.requireNonNull(explanationLabel, "explanationLabel was not injected");
        Objects.requireNonNull(legalBasisLabel, "legalBasisLabel was not injected");
        Objects.requireNonNull(submitButton, "submitButton was not injected");
        Objects.requireNonNull(nextButton, "nextButton was not injected");
        Objects.requireNonNull(rootPane, "rootPane was not injected");
        Objects.requireNonNull(progressBar, "progressBar was not injected");
        Objects.requireNonNull(zoomButton, "zoomButton was not injected");
        BorderControlTestSession session = testService.currentSession().orElseThrow(
                () -> new IllegalStateException("Border-control question view requires an active test")
        );
        setVisible(modeChip, session.mistakesReview());
        rootPane.addEventFilter(KeyEvent.KEY_PRESSED, this::handleShortcut);
        startTimer();
        documentImageView.setAccessibleText(resources.getString("borderControl.imageAccessible"));
        optionGroup.selectedToggleProperty().addListener((observable, previous, current) -> updateSubmitState());
        showCurrentQuestion();
    }

    @FXML
    private void submitAnswer() {
        if (answerSubmitted || optionGroup.getSelectedToggle() == null || submitButton.isDisabled()) {
            return;
        }
        String selectedOptionId = (String) optionGroup.getSelectedToggle().getUserData();
        BorderControlAnswerResult result;
        try {
            result = testService.submitAnswer(selectedOptionId);
        } catch (IllegalArgumentException | IllegalStateException failure) {
            setError(resources.getString("borderControl.answerRejected"));
            return;
        }
        answerSubmitted = true;
        lastQuestion = result.lastQuestion();
        updateScoreChips();
        if (lastQuestion) {
            stopTimer();
        }
        optionControls.values().forEach(control -> control.setDisable(true));
        showFeedback(result);
        submitButton.setDisable(true);
        nextButton.setDisable(false);
        nextButton.setText(resources.getString(
                lastQuestion ? "borderControl.finish" : "borderControl.next"
        ));
    }

    @FXML
    private void showNext() {
        if (!answerSubmitted || nextButton.isDisabled()) {
            return;
        }
        if (lastQuestion) {
            stopTimer();
            navigationService.replace(View.BORDER_CONTROL_RESULT);
            return;
        }
        testService.advance();
        showCurrentQuestion();
    }

    @FXML
    private void requestBack() {
        if (!abandonmentConfirmation.confirmAbandonment(QuizMode.TRAINING)) {
            return;
        }
        stopTimer();
        testService.abandon();
        navigationService.goBack();
    }

    private void showCurrentQuestion() {
        BorderControlTestSession session = testService.currentSession().orElseThrow();
        BorderControlQuestion question = session.currentQuestion();
        answerSubmitted = false;
        lastQuestion = false;
        imageFailure = false;
        optionControls.clear();
        optionGroup.getToggles().clear();
        optionsBox.getChildren().clear();
        setVisible(feedbackBox, false);
        feedbackLabel.setText("");
        explanationLabel.setText("");
        legalBasisLabel.setText("");
        feedbackLabel.getStyleClass().removeAll("feedback-correct", "feedback-incorrect");
        setError(null);
        submitButton.setDisable(true);
        nextButton.setDisable(true);
        nextButton.setText(resources.getString("borderControl.next"));
        contentScrollPane.setVvalue(contentScrollPane.getVmin());

        progressBar.setProgress((double) (session.currentNumber() - 1) / session.totalQuestions());
        updateScoreChips();
        progressLabel.setText(MessageFormat.format(
                resources.getString("borderControl.progress"),
                session.currentNumber(),
                session.totalQuestions()
        ));
        topicLabel.setText(resources.getString("borderControl.topic." + question.topic().name()));
        promptLabel.setText(question.prompt());
        loadImage(question.imageRelativePath());

        for (BorderControlOption option : question.options()) {
            ToggleButton control = new ToggleButton(option.text());
            control.setToggleGroup(optionGroup);
            control.setUserData(option.id());
            control.setAccessibleText(option.text());
            control.setMaxWidth(Double.MAX_VALUE);
            control.setWrapText(true);
            control.getStyleClass().add("question-option");
            optionControls.put(option.id(), control);
            optionsBox.getChildren().add(control);
        }
        updateSubmitState();
        FadeTransition fade = new FadeTransition(javafx.util.Duration.millis(220), questionContent);
        fade.setFromValue(0.0);
        fade.setToValue(1.0);
        fade.play();
    }

    @FXML
    private void toggleZoom() {
        boolean zoomed = zoomButton.isSelected();
        documentImageView.setFitWidth(zoomed ? ZOOMED_IMAGE_WIDTH : IMAGE_WIDTH);
        documentImageView.setFitHeight(zoomed ? ZOOMED_IMAGE_HEIGHT : IMAGE_HEIGHT);
        documentImagePane.setPrefWidth(zoomed ? ZOOMED_IMAGE_WIDTH + 20.0 : 320.0);
        zoomButton.setText(resources.getString(zoomed ? "borderControl.zoomOut" : "borderControl.zoomIn"));
    }

    private void handleShortcut(KeyEvent event) {
        KeyCode code = event.getCode();
        int index = switch (code) {
            case DIGIT1, NUMPAD1 -> 0;
            case DIGIT2, NUMPAD2 -> 1;
            case DIGIT3, NUMPAD3 -> 2;
            case DIGIT4, NUMPAD4 -> 3;
            default -> -1;
        };
        if (index >= 0) {
            if (!answerSubmitted && index < optionsBox.getChildren().size()) {
                ToggleButton option = (ToggleButton) optionsBox.getChildren().get(index);
                option.setSelected(true);
                option.requestFocus();
            }
            event.consume();
            return;
        }
        if (code == KeyCode.ENTER && !(event.getTarget() instanceof Button)) {
            if (answerSubmitted) {
                showNext();
            } else {
                submitAnswer();
            }
            event.consume();
        } else if (code == KeyCode.Z && !event.isShortcutDown()) {
            zoomButton.setSelected(!zoomButton.isSelected());
            toggleZoom();
            event.consume();
        }
    }

    private void updateScoreChips() {
        BorderControlTestSession session = testService.currentSession().orElseThrow();
        correctChip.setText(MessageFormat.format(
                resources.getString("borderControl.chip.correct"), session.correctCount()));
        incorrectChip.setText(MessageFormat.format(
                resources.getString("borderControl.chip.incorrect"), session.incorrectCount()));
        streakChip.setText(MessageFormat.format(
                resources.getString("borderControl.chip.streak"), session.currentStreak()));
        if (answerSubmitted) {
            progressBar.setProgress((double) session.answeredCount() / session.totalQuestions());
        }
        updateTimerChip();
    }

    private void startTimer() {
        updateTimerChip();
        timer = new Timeline(new KeyFrame(javafx.util.Duration.seconds(1), event -> updateTimerChip()));
        timer.setCycleCount(Animation.INDEFINITE);
        timer.play();
        rootPane.sceneProperty().addListener((observable, previous, current) -> {
            if (current == null) {
                stopTimer();
            }
        });
    }

    private void stopTimer() {
        if (timer != null) {
            timer.stop();
        }
    }

    private void updateTimerChip() {
        testService.currentSession().ifPresent(session -> timerChip.setText(MessageFormat.format(
                resources.getString("borderControl.chip.timer"), formatDuration(session.elapsed()))));
    }

    static String formatDuration(Duration duration) {
        long seconds = Math.max(0L, duration.toSeconds());
        return String.format("%02d:%02d", seconds / 60, seconds % 60);
    }

    private void loadImage(String imageRelativePath) {
        documentImageView.setImage(null);
        try {
            URI location = imageLocator.locate(imageRelativePath);
            Image image = new Image(location.toString(), false);
            if (image.isError()) {
                markImageFailure();
                return;
            }
            documentImageView.setImage(image);
        } catch (RuntimeException failure) {
            markImageFailure();
        }
    }

    private void markImageFailure() {
        imageFailure = true;
        setError(resources.getString("borderControl.imageUnavailable"));
    }

    private void showFeedback(BorderControlAnswerResult result) {
        ToggleButton accepted = optionControls.get(result.selectedOptionId());
        ToggleButton correct = optionControls.get(result.correctOptionId());
        if (accepted == null || correct == null) {
            throw new IllegalStateException("Answer feedback references an unknown option");
        }
        accepted.getStyleClass().add("selected-answer");
        correct.getStyleClass().add("correct-answer");
        if (result.correct()) {
            feedbackLabel.setText(resources.getString("borderControl.correct"));
            feedbackLabel.getStyleClass().add("feedback-correct");
        } else {
            accepted.getStyleClass().add("incorrect-answer");
            feedbackLabel.setText(MessageFormat.format(
                    resources.getString("borderControl.incorrect"), correct.getText()
            ));
            feedbackLabel.getStyleClass().add("feedback-incorrect");
        }
        explanationLabel.setText(MessageFormat.format(
                resources.getString("borderControl.explanation"), result.explanation()
        ));
        legalBasisLabel.setText(MessageFormat.format(
                resources.getString("borderControl.legalBasis"), result.legalBasis()
        ));
        setVisible(feedbackBox, true);
        contentScrollPane.layout();
        contentScrollPane.setVvalue(contentScrollPane.getVmax());
    }

    private void updateSubmitState() {
        submitButton.setDisable(
                answerSubmitted || optionGroup.getSelectedToggle() == null || imageFailure
        );
    }

    private void setError(String message) {
        boolean visible = message != null && !message.isBlank();
        errorLabel.setText(visible ? message : "");
        setVisible(errorLabel, visible);
    }

    private static void setVisible(Node node, boolean visible) {
        node.setVisible(visible);
        node.setManaged(visible);
    }
}
