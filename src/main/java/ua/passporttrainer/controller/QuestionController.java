package ua.passporttrainer.controller;

import java.net.URI;
import java.text.MessageFormat;
import java.util.ArrayList;
import java.util.List;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.ResourceBundle;

import javafx.animation.KeyFrame;
import javafx.beans.binding.Bindings;
import javafx.animation.Timeline;
import javafx.application.Platform;
import javafx.fxml.FXML;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.ContentDisplay;
import javafx.scene.control.Label;
import javafx.scene.control.ProgressIndicator;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.ToggleButton;
import javafx.scene.control.ToggleGroup;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.ColumnConstraints;
import javafx.scene.layout.Priority;
import javafx.scene.layout.HBox;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import ua.passporttrainer.model.QuizMode;
import ua.passporttrainer.model.QuizQuestion;
import ua.passporttrainer.model.GeographicScope;
import ua.passporttrainer.presentation.ScopePresentation;
import ua.passporttrainer.image.PassportImageLocator;
import ua.passporttrainer.navigation.NavigationService;
import ua.passporttrainer.navigation.View;
import ua.passporttrainer.presentation.QuestionOptionPresentation;
import ua.passporttrainer.presentation.QuestionPresentation;
import ua.passporttrainer.presentation.QuestionPresentationMapper;
import ua.passporttrainer.presentation.ImageInspection;
import ua.passporttrainer.presentation.ResponsivePresentation;
import ua.passporttrainer.service.AccountSessionService;
import ua.passporttrainer.service.QuizAnswerSubmissionResult;
import ua.passporttrainer.service.QuizSessionCoordinator;
import ua.passporttrainer.service.QuizSessionProgress;
import ua.passporttrainer.service.QuizSessionTimedOutException;

/** Presents and advances one coordinator-owned quiz session without grading answers. */
public final class QuestionController {

    private final NavigationService navigationService;
    private final QuizSessionCoordinator sessionCoordinator;
    private final AccountSessionService accountSessionService;
    private final QuestionPresentationMapper presentationMapper;
    private final PassportImageLocator imageLocator;
    private final SessionAbandonmentConfirmation abandonmentConfirmation;
    private final ResourceBundle resources;

    private final ScopePresentation scopePresentation;
    private GeographicScope returnScope = GeographicScope.world();
    @FXML private Label scopeContextLabel;

    public void showScope(GeographicScope scope) {
        returnScope = Objects.requireNonNull(scope, "scope");
        scopeContextLabel.setText(scopePresentation.label(
                sessionCoordinator.executionDescriptor().orElseThrow().geographicScope()));
    }
    private final ToggleGroup optionGroup = new ToggleGroup();
    private final Map<String, ToggleButton> optionControls = new LinkedHashMap<>();
    private final List<StackPane> optionImageViewports = new ArrayList<>();
    private boolean answerSubmitted;
    private boolean completionReady;
    private boolean imageFailure;
    private int pendingImages;
    private long imageLoadVersion;
    private QuizQuestion renderedQuestion;
    private QuizMode mode;
    private Timeline countdown;
    private boolean resultShown;
    private boolean promptHasImage;
    private boolean optionsHaveImages;
    private int optionColumns;
    private boolean sideBySide;
    @FXML private ScrollPane questionScroll;
    @FXML private GridPane questionContentGrid;
    @FXML private Button inspectImageButton;
    @FXML private ScrollPane questionHeaderScroll;
    @FXML private VBox questionHeading;

    @FXML
    private BorderPane questionRoot;

    @FXML
    private Label progressLabel;
    @FXML
    private Label remainingTimeLabel;
    @FXML
    private Label promptLabel;
    @FXML
    private Label feedbackLabel;
    @FXML
    private Label errorLabel;
    @FXML
    private Label subjectTextLabel;
    @FXML
    private StackPane subjectImagePane;
    @FXML
    private ImageView subjectImageView;
    @FXML
    private ProgressIndicator subjectLoadingIndicator;
    @FXML
    private VBox textOptionsBox;
    @FXML
    private GridPane imageOptionsGrid;
    @FXML
    private Button submitButton;
    @FXML
    private Button nextButton;

    public QuestionController(
            NavigationService navigationService,
            QuizSessionCoordinator sessionCoordinator,
            AccountSessionService accountSessionService,
            QuestionPresentationMapper presentationMapper,
            PassportImageLocator imageLocator,
            SessionAbandonmentConfirmation abandonmentConfirmation,
            ResourceBundle resources
    ) {
        this.navigationService = Objects.requireNonNull(navigationService, "navigationService");
        this.sessionCoordinator = Objects.requireNonNull(sessionCoordinator, "sessionCoordinator");
        this.accountSessionService = Objects.requireNonNull(
                accountSessionService, "accountSessionService"
        );
        this.presentationMapper = Objects.requireNonNull(presentationMapper, "presentationMapper");
        this.imageLocator = Objects.requireNonNull(imageLocator, "imageLocator");
        this.abandonmentConfirmation = Objects.requireNonNull(
                abandonmentConfirmation, "abandonmentConfirmation"
        );
        this.resources = Objects.requireNonNull(resources, "resources");
        this.scopePresentation = new ScopePresentation(resources);
    }

    @FXML
    private void initialize() {
        Objects.requireNonNull(progressLabel, "progressLabel was not injected");
        Objects.requireNonNull(remainingTimeLabel, "remainingTimeLabel was not injected");
        Objects.requireNonNull(promptLabel, "promptLabel was not injected");
        Objects.requireNonNull(feedbackLabel, "feedbackLabel was not injected");
        Objects.requireNonNull(errorLabel, "errorLabel was not injected");
        Objects.requireNonNull(subjectTextLabel, "subjectTextLabel was not injected");
        Objects.requireNonNull(subjectImagePane, "subjectImagePane was not injected");
        Objects.requireNonNull(subjectImageView, "subjectImageView was not injected");
        Objects.requireNonNull(subjectLoadingIndicator, "subjectLoadingIndicator was not injected");
        Objects.requireNonNull(textOptionsBox, "textOptionsBox was not injected");
        Objects.requireNonNull(imageOptionsGrid, "imageOptionsGrid was not injected");
        Objects.requireNonNull(submitButton, "submitButton was not injected");
        Objects.requireNonNull(nextButton, "nextButton was not injected");
        mode = sessionCoordinator.session().orElseThrow(
                () -> new IllegalStateException("Question view requires an active session")
        ).mode();
        if (mode == QuizMode.LEARNING) {
            throw new IllegalStateException("Learning does not use the question view");
        }
        submitButton.setText(resources.getString(modeKey("submit")));


        ResponsivePresentation.attach(questionRoot);
        ResponsivePresentation.bindHeader(questionHeaderScroll, questionHeading, questionRoot);
        ResponsivePresentation.bindDocument(subjectImageView, subjectImagePane);
        inspectImageButton.disableProperty().bind(subjectLoadingIndicator.visibleProperty()
                .or(Bindings.isNull(subjectImageView.imageProperty())));
        questionScroll.viewportBoundsProperty().addListener(observable -> layoutResponsiveContent());
        subjectImageView.setAccessibleText(resources.getString("question.imageSubjectAccessible"));
        optionGroup.selectedToggleProperty().addListener((observable, previous, current) -> updateSubmitState());
        if (sessionCoordinator.pollCompletion().isEmpty()) {
            showCurrentQuestion();
        }
        renderRemainingTime();
        if (sessionCoordinator.deadline().isPresent()) {
            countdown = new Timeline(new KeyFrame(javafx.util.Duration.seconds(1), event -> {
                if (questionRoot.getScene() == null || questionRoot.getScene().getWindow() == null
                        || !questionRoot.getScene().getWindow().isShowing()) {
                    countdown.stop();
                    return;
                }
                refreshRemainingTime();
            }));
            countdown.setCycleCount(Timeline.INDEFINITE);
            questionRoot.sceneProperty().addListener((observable, previous, current) -> {
                if (current == null) {
                    countdown.stop();
                } else {
                    countdown.playFromStart();
                    Platform.runLater(this::refreshRemainingTime);
                }
            });
        }
    }

    @FXML
    private void submitAnswer() {
        if (finishIfCompleted()) {
            return;
        }
        if (answerSubmitted || optionGroup.getSelectedToggle() == null || submitButton.isDisabled()) {
            return;
        }
        String selectedOptionId = (String) optionGroup.getSelectedToggle().getUserData();
        QuizAnswerSubmissionResult result;
        try {
            result = sessionCoordinator.submitAnswer(selectedOptionId);
        } catch (IllegalArgumentException | IllegalStateException failure) {
            if (!finishIfCompleted()) {
                setError(resources.getString(modeKey("answerRejected")));
            }
            return;
        }

        answerSubmitted = true;
        completionReady = result.completionReady();
        optionControls.values().forEach(control -> control.setDisable(true));
        if (result instanceof QuizAnswerSubmissionResult.Feedback feedback) {
            showFeedback(feedback);
        }
        submitButton.setDisable(true);
        nextButton.setDisable(false);
    }

    @FXML
    private void showNextQuestion() {
        if (finishIfCompleted()) {
            return;
        }
        if (!answerSubmitted || nextButton.isDisabled()) {
            return;
        }
        if (completionReady) {
            sessionCoordinator.complete();
            showResult();
            return;
        }
        try {
            sessionCoordinator.advance();
        } catch (QuizSessionTimedOutException failure) {
            finishIfCompleted();
            return;
        }
        showCurrentQuestion();
    }

    @FXML
    private void requestBack() {
        if (finishIfCompleted()) {
            return;
        }
        boolean confirmed = abandonmentConfirmation.confirmAbandonment(mode);
        if (finishIfCompleted() || !confirmed) {
            return;
        }
        sessionCoordinator.abandon();
        if (finishIfCompleted()) {
            return;
        }
        stopCountdown();
        navigationService.goBack();
    }

    @FXML
    private void logout() {
        requestAccountExit(false);
    }

    @FXML
    private void switchUser() {
        requestAccountExit(true);
    }

    private void requestAccountExit(boolean switchingUser) {
        if (finishIfCompleted()) {
            return;
        }
        boolean confirmed = abandonmentConfirmation.confirmAbandonment(mode);
        if (finishIfCompleted() || !confirmed) {
            return;
        }
        sessionCoordinator.abandon();
        if (finishIfCompleted()) {
            return;
        }
        stopCountdown();
        if (switchingUser) {
            accountSessionService.switchUser();
        } else {
            accountSessionService.logout();
        }
        navigationService.resetTo(View.LOGIN);
    }

    /** Refreshes presentation from runtime-owned time/completion; useful for view restoration. */
    public void refreshRemainingTime() {
        if (resultShown || questionRoot.getScene() == null) {
            return;
        }
        if (!finishIfCompleted()) {
            renderRemainingTime();
        }
    }

    private void renderRemainingTime() {
        var remaining = sessionCoordinator.remainingTime();
        setVisible(remainingTimeLabel, remaining.isPresent());
        if (remaining.isPresent()) {
            var duration = remaining.orElseThrow();
            long seconds = duration.getSeconds() + (duration.getNano() > 0 ? 1 : 0);
            long secondsPart = seconds % 60;
            String value = seconds / 60 + ":" + (secondsPart < 10 ? "0" : "") + secondsPart;
            remainingTimeLabel.setText(MessageFormat.format(
                    resources.getString("examination.remainingTime"), value));
        }
    }

    private boolean finishIfCompleted() {
        if (resultShown) {
            return true;
        }
        if (sessionCoordinator.pollCompletion().isEmpty()) {
            return false;
        }
        showResult();
        return true;
    }

    private void showResult() {
        if (resultShown) {
            return;
        }
        resultShown = true;
        stopCountdown();
        switch (mode) {
            case TRAINING -> navigationService.replace(View.TRAINING_RESULT,
                    TrainingResultController.class, controller -> controller.showScope(returnScope));
            case EXAMINATION -> navigationService.replace(View.EXAMINATION_RESULT,
                    ExaminationResultController.class, controller -> controller.showScope(returnScope));
            case LEARNING -> throw new IllegalStateException("Learning does not use the question view");
        }
    }

    private void stopCountdown() {
        if (countdown != null) {
            countdown.stop();
        }
    }

    private void showCurrentQuestion() {
        imageLoadVersion++;
        answerSubmitted = false;
        completionReady = false;
        imageFailure = false;
        pendingImages = 0;
        optionControls.clear();
        optionGroup.getToggles().clear();
        optionImageViewports.clear();
        textOptionsBox.getChildren().clear();
        imageOptionsGrid.getChildren().clear();
        subjectImageView.setImage(null);
        subjectLoadingIndicator.progressProperty().unbind();
        subjectLoadingIndicator.setVisible(false);
        hide(feedbackLabel);
        feedbackLabel.getStyleClass().removeAll("feedback-correct", "feedback-incorrect");
        setError(null);
        submitButton.setDisable(true);
        nextButton.setDisable(true);

        QuestionPresentation presentation;
        try {
            renderedQuestion = sessionCoordinator.currentQuestion();
            presentation = presentationMapper.map(renderedQuestion);
        } catch (QuizSessionTimedOutException failure) {
            Platform.runLater(this::refreshRemainingTime);
            return;
        }
        QuizSessionProgress progress = sessionCoordinator.progress();
        progressLabel.setText(MessageFormat.format(
                resources.getString(modeKey("progress")),
                progress.currentQuestionNumber(),
                progress.totalQuestions()
        ));
        promptLabel.setText(presentation.prompt());
        nextButton.setText(resources.getString(
                progress.currentQuestionNumber() == progress.totalQuestions()
                        ? modeKey("finish")
                        : modeKey("next")
        ));

        showPresentation(presentation);
        updateSubmitState();
    }

    private void showPresentation(QuestionPresentation presentation) {
        var subject = presentation.subject();
        promptHasImage = subject.imageSubject() || subject.mediaLocation().isPresent();
        optionsHaveImages = presentation.options().stream()
                .anyMatch(option -> option.imageOption() || option.mediaLocation().isPresent());
        subjectTextLabel.setText(subject.text());
        setVisible(subjectTextLabel, !subject.text().isBlank()
                && !subject.text().equals(presentation.prompt()));
        setVisible(subjectImagePane, promptHasImage);
        setVisible(inspectImageButton, promptHasImage);
        setVisible(textOptionsBox, !optionsHaveImages);
        setVisible(imageOptionsGrid, optionsHaveImages);
        optionColumns = 0;
        if (promptHasImage) {
            if (subject.mediaLocation().isPresent()) {
                loadImage(subjectImageView, subjectLoadingIndicator,
                        subject.mediaLocation().orElseThrow(), imageLoadVersion);
            } else {
                loadImage(subjectImageView, subjectLoadingIndicator,
                        subject.imageRelativePath(), imageLoadVersion);
            }
        }
        for (int index = 0; index < presentation.options().size(); index++) {
            QuestionOptionPresentation option = presentation.options().get(index);
            ToggleButton control = new ToggleButton(optionsHaveImages ? "" : option.label());
            configureOptionControl(control, option);
            control.setMinWidth(0);
            control.setMaxWidth(Double.MAX_VALUE);
            control.setWrapText(true);
            Label marker = new Label(optionMarker(index));
            marker.getStyleClass().add("option-marker");
            String markerText = marker.getText();
            control.selectedProperty().addListener((observable, previous, selected) ->
                    marker.setText(selected ? "✓ " + markerText : markerText));
            if (!optionsHaveImages) {
                control.setGraphic(marker);
                control.setContentDisplay(ContentDisplay.LEFT);
                textOptionsBox.getChildren().add(control);
                ResponsivePresentation.register(questionRoot, control);
                continue;
            }
            control.getStyleClass().add("document-option-card");
            control.setContentDisplay(ContentDisplay.GRAPHIC_ONLY);
            Label caption = new Label(option.label());
            caption.setWrapText(true);
            caption.setMinWidth(0);
            caption.setMaxWidth(Double.MAX_VALUE);
            caption.getStyleClass().addAll("image-option-label", "answer-text");
            HBox heading = new HBox(12, marker, caption);
            heading.setAlignment(Pos.CENTER_LEFT);
            HBox.setHgrow(caption, Priority.ALWAYS);
            VBox card = new VBox(12, heading);
            card.setMinWidth(0);
            card.setAlignment(Pos.CENTER);
            card.prefWidthProperty().bind(Bindings.max(1, control.widthProperty().subtract(32)));
            if (option.imageOption() || option.mediaLocation().isPresent()) {
                ImageView image = new ImageView();
                image.setAccessibleText(java.text.MessageFormat.format(
                        resources.getString("question.imageOptionAccessible"), index + 1));
                ProgressIndicator loading = new ProgressIndicator();
                loading.setMaxSize(40, 40);
                StackPane viewport = new StackPane(image, loading);
                // Avoid a computed minimum feeding the previously fitted image height back into layout.
                viewport.setMinSize(0, 0);
                viewport.setPrefWidth(420);
                viewport.getStyleClass().add("question-option-image");
                optionImageViewports.add(viewport);
                ResponsivePresentation.bindDocument(image, viewport);
                Button inspect = new Button(resources.getString("imageInspection.openCompact"));
                inspect.setAccessibleText(MessageFormat.format(
                        resources.getString("imageInspection.optionAccessible"), index + 1));
                inspect.getStyleClass().add("image-inspection-button");
                inspect.disableProperty().bind(loading.visibleProperty()
                        .or(Bindings.isNull(image.imageProperty())));
                inspect.setOnAction(event -> ImageInspection.show(image, resources));
                heading.getChildren().add(inspect);
                card.getChildren().add(viewport);
                if (option.mediaLocation().isPresent()) {
                    loadImage(image, loading, option.mediaLocation().orElseThrow(), imageLoadVersion);
                } else {
                    loadImage(image, loading, option.imageRelativePath(), imageLoadVersion);
                }
            }
            control.setGraphic(card);
            ResponsivePresentation.register(questionRoot, control);
            imageOptionsGrid.getChildren().add(control);
        }
        questionScroll.setVvalue(0);
        layoutResponsiveContent();
    }

    private void layoutResponsiveContent() {
        double width = Math.min(2200, Math.max(0, questionScroll.getViewportBounds().getWidth() - 24));
        boolean horizontal = promptHasImage && !optionsHaveImages && width >= 1050;
        if (horizontal != sideBySide || questionContentGrid.getColumnConstraints().isEmpty()) {
            sideBySide = horizontal;
            questionContentGrid.getColumnConstraints().clear();
            if (horizontal) {
                questionContentGrid.getColumnConstraints().addAll(column(62), column(38));
            } else {
                questionContentGrid.getColumnConstraints().add(column(100));
            }
        }
        GridPane.setColumnIndex(subjectImagePane, 0);
        GridPane.setRowIndex(subjectImagePane, 0);
        GridPane.setColumnIndex(textOptionsBox, horizontal ? 1 : 0);
        GridPane.setRowIndex(textOptionsBox, horizontal || !promptHasImage ? 0 : 1);
        GridPane.setColumnIndex(imageOptionsGrid, 0);
        GridPane.setRowIndex(imageOptionsGrid, promptHasImage ? 1 : 0);
        subjectImagePane.setPrefHeight(Math.clamp(
                questionScroll.getViewportBounds().getHeight() - 24, 330, 880));
        if (optionsHaveImages) {
            int columns = width >= 900 ? 2 : 1;
            if (columns != optionColumns) {
                optionColumns = columns;
                imageOptionsGrid.getColumnConstraints().clear();
                for (int index = 0; index < columns; index++) {
                    imageOptionsGrid.getColumnConstraints().add(column(100.0 / columns));
                }
                for (int index = 0; index < imageOptionsGrid.getChildren().size(); index++) {
                    var control = imageOptionsGrid.getChildren().get(index);
                    GridPane.setColumnIndex(control, index % columns);
                    GridPane.setRowIndex(control, index / columns);
                    GridPane.setHgrow(control, Priority.ALWAYS);
                }
            }
            double rows = Math.ceil((double) imageOptionsGrid.getChildren().size() / optionColumns);
            double headingHeight = subjectTextLabel.isManaged()
                    ? subjectTextLabel.prefHeight(Math.min(1800, width)) + 18 : 0;
            // Reserve body insets, row gaps and the card heading/touch target outside the image.
            double availableHeight = questionScroll.getViewportBounds().getHeight() - 18 - headingHeight
                    - imageOptionsGrid.getVgap() * (rows - 1);
            double imageHeight = Math.clamp(availableHeight / rows - 96, 264, 600);
            for (StackPane viewport : optionImageViewports) {
                viewport.setPrefHeight(imageHeight);
            }
        }
    }

    private static ColumnConstraints column(double percent) {
        ColumnConstraints column = new ColumnConstraints();
        column.setPercentWidth(percent);
        column.setMinWidth(0);
        column.setHgrow(Priority.ALWAYS);
        return column;
    }

    private static String optionMarker(int index) {
        return index < 26 ? Character.toString('A' + index) : Integer.toString(index + 1);
    }

    @FXML
    private void inspectImage() {
        ImageInspection.show(subjectImageView, resources);
    }

    private void configureOptionControl(
            ToggleButton control,
            QuestionOptionPresentation option
    ) {
        control.setToggleGroup(optionGroup);
        control.setUserData(option.optionId());
        control.setAccessibleText(option.label());
        control.getStyleClass().add("question-option");
        optionControls.put(option.optionId(), control);
    }

    private void loadImage(
            ImageView imageView,
            ProgressIndicator loadingIndicator,
            String imageRelativePath,
            long version
    ) {
        URI location;
        try {
            location = imageLocator.locate(imageRelativePath);
        } catch (RuntimeException failure) {
            pendingImages++;
            settleImage(version, loadingIndicator, true);
            return;
        }
        loadImage(imageView, loadingIndicator, location, version);
    }

    private void loadImage(
            ImageView imageView, ProgressIndicator loadingIndicator, URI location, long version
    ) {
        pendingImages++;
        loadingIndicator.progressProperty().unbind();
        loadingIndicator.setProgress(ProgressIndicator.INDETERMINATE_PROGRESS);
        loadingIndicator.setVisible(true);

        Image image = new Image(location.toString(), true);
        imageView.setImage(image);
        loadingIndicator.progressProperty().bind(image.progressProperty());
        boolean[] settled = {false};
        image.errorProperty().addListener((observable, previous, failed) -> {
            if (failed && !settled[0]) {
                settled[0] = true;
                imageView.setImage(null);
                settleImage(version, loadingIndicator, true);
            }
        });
        image.progressProperty().addListener((observable, previous, progress) -> {
            if (progress.doubleValue() >= 1.0 && !settled[0]) {
                settled[0] = true;
                settleImage(version, loadingIndicator, image.isError());
            }
        });
        if (image.isError() && !settled[0]) {
            settled[0] = true;
            imageView.setImage(null);
            settleImage(version, loadingIndicator, true);
        } else if ((!image.isBackgroundLoading() || image.getProgress() >= 1.0) && !settled[0]) {
            settled[0] = true;
            settleImage(version, loadingIndicator, image.isError());
        }
    }

    private void settleImage(
            long version,
            ProgressIndicator loadingIndicator,
            boolean failed
    ) {
        if (version != imageLoadVersion) {
            return;
        }
        loadingIndicator.progressProperty().unbind();
        loadingIndicator.setVisible(false);
        pendingImages--;
        if (failed) {
            imageFailure = true;
            setError(resources.getString(modeKey("imageUnavailable")));
        }
        updateSubmitState();
    }

    private void showFeedback(QuizAnswerSubmissionResult.Feedback feedback) {
        String disclosure = presentationMapper.disclosureForFeedback(renderedQuestion);
        feedbackLabel.setText(resources.getString(
                feedback.correct() ? "training.correct" : "training.incorrect"
        ) + (disclosure.isEmpty() ? "" : "\n" + disclosure));
        feedbackLabel.getStyleClass().add(
                feedback.correct() ? "feedback-correct" : "feedback-incorrect"
        );
        setVisible(feedbackLabel, true);

        ToggleButton accepted = optionControls.get(feedback.acceptedAnswerId());
        ToggleButton correct = optionControls.get(feedback.correctOptionId());
        if (accepted == null || correct == null) {
            throw new IllegalStateException("Coordinator feedback references an unknown option");
        }
        accepted.getStyleClass().add("selected-answer");
        correct.getStyleClass().add("correct-answer");
        if (!feedback.correct()) {
            accepted.getStyleClass().add("incorrect-answer");
        }
    }

    private void updateSubmitState() {
        submitButton.setDisable(
                answerSubmitted
                        || optionGroup.getSelectedToggle() == null
                        || pendingImages > 0
                        || imageFailure
        );
    }

    private void setError(String message) {
        boolean visible = message != null && !message.isBlank();
        errorLabel.setText(visible ? message : "");
        setVisible(errorLabel, visible);
    }

    private String modeKey(String suffix) {
        String prefix = switch (mode) {
            case TRAINING -> "training";
            case EXAMINATION -> "examination";
            case LEARNING -> throw new IllegalStateException(
                    "Learning does not use the question view"
            );
        };
        return prefix + '.' + suffix;
    }

    private static void hide(Label label) {
        label.setText("");
        setVisible(label, false);
    }

    private static void setVisible(javafx.scene.Node node, boolean visible) {
        node.setVisible(visible);
        node.setManaged(visible);
    }
}
