package ua.passporttrainer.controller;

import java.net.URI;
import java.text.MessageFormat;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.ResourceBundle;

import javafx.fxml.FXML;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.ToggleButton;
import javafx.scene.control.ToggleGroup;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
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
        testService.currentSession().orElseThrow(
                () -> new IllegalStateException("Border-control question view requires an active test")
        );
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
