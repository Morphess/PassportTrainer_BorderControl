package ua.passporttrainer.controller;

import java.text.MessageFormat;
import java.util.Objects;
import java.util.ResourceBundle;

import javafx.fxml.FXML;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ProgressBar;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;
import ua.passporttrainer.model.BorderControlOption;
import ua.passporttrainer.model.BorderControlQuestion;
import ua.passporttrainer.model.Continent;
import ua.passporttrainer.navigation.NavigationService;
import ua.passporttrainer.navigation.View;
import ua.passporttrainer.service.BorderControlGrade;
import ua.passporttrainer.service.BorderControlTestService;
import ua.passporttrainer.service.BorderControlTestSession;
import ua.passporttrainer.service.BorderControlTopicScore;
import ua.passporttrainer.service.ContinentService;

/** Shows the in-memory summary of a completed border-control test. */
public final class BorderControlResultController {

    private final NavigationService navigationService;
    private final BorderControlTestService testService;
    private final ContinentService continentService;
    private final ResourceBundle resources;

    @FXML
    private Label scopeLabel;
    @FXML
    private Label correctCountLabel;
    @FXML
    private Label incorrectCountLabel;
    @FXML
    private Label totalCountLabel;
    @FXML
    private Label percentageLabel;
    @FXML
    private Label gradeLabel;
    @FXML
    private Label durationLabel;
    @FXML
    private Label bestStreakLabel;
    @FXML
    private VBox topicsBox;
    @FXML
    private VBox mistakesBox;
    @FXML
    private Button retryMistakesButton;

    public BorderControlResultController(
            NavigationService navigationService,
            BorderControlTestService testService,
            ContinentService continentService,
            ResourceBundle resources
    ) {
        this.navigationService = Objects.requireNonNull(navigationService, "navigationService");
        this.testService = Objects.requireNonNull(testService, "testService");
        this.continentService = Objects.requireNonNull(continentService, "continentService");
        this.resources = Objects.requireNonNull(resources, "resources");
    }

    @FXML
    private void initialize() {
        Objects.requireNonNull(scopeLabel, "scopeLabel was not injected");
        Objects.requireNonNull(correctCountLabel, "correctCountLabel was not injected");
        Objects.requireNonNull(incorrectCountLabel, "incorrectCountLabel was not injected");
        Objects.requireNonNull(totalCountLabel, "totalCountLabel was not injected");
        Objects.requireNonNull(percentageLabel, "percentageLabel was not injected");
        BorderControlTestSession session = testService.currentSession()
                .filter(BorderControlTestSession::completed)
                .orElseThrow(() -> new IllegalStateException(
                        "Border-control result view requires a completed test"
                ));
        String scope = session.continentScope()
                .flatMap(continentId -> continentService.findAll().stream()
                        .filter(continent -> continent.id().equals(continentId))
                        .map(Continent::displayName)
                        .findFirst())
                .orElse(resources.getString("borderControl.result.allContinents"));
        if (session.mistakesReview()) {
            scope = MessageFormat.format(resources.getString("borderControl.result.mistakesReviewScope"), scope);
        }
        scopeLabel.setText(MessageFormat.format(resources.getString("borderControl.result.scope"), scope));
        int total = session.totalQuestions();
        int correct = session.correctCount();
        correctCountLabel.setText(Integer.toString(correct));
        incorrectCountLabel.setText(Integer.toString(total - correct));
        totalCountLabel.setText(Integer.toString(total));
        percentageLabel.setText(MessageFormat.format(
                resources.getString("borderControl.result.percentageValue"),
                Math.round(correct * 100.0 / total)
        ));
        BorderControlGrade grade = BorderControlGrade.of(correct, total);
        gradeLabel.setText(resources.getString("borderControl.result.grade." + grade.name()));
        gradeLabel.getStyleClass().add(switch (grade) {
            case EXCELLENT -> "grade-excellent";
            case GOOD -> "grade-good";
            case NEEDS_WORK -> "grade-needs-work";
        });
        durationLabel.setText(BorderControlQuestionController.formatDuration(session.elapsed()));
        bestStreakLabel.setText(Integer.toString(session.bestStreak()));
        session.topicScores().forEach(score -> topicsBox.getChildren().add(topicRow(score)));
        showMistakes(session);
        boolean hasMistakes = !session.mistakes().isEmpty();
        retryMistakesButton.setVisible(hasMistakes);
        retryMistakesButton.setManaged(hasMistakes);
    }

    private HBox topicRow(BorderControlTopicScore score) {
        Label name = new Label(resources.getString("borderControl.topic." + score.topic().name()));
        name.setMinWidth(260.0);
        name.setWrapText(true);
        ProgressBar bar = new ProgressBar(score.ratio());
        bar.setMaxWidth(Double.MAX_VALUE);
        bar.getStyleClass().add("border-control-progress");
        HBox.setHgrow(bar, Priority.ALWAYS);
        Label value = new Label(MessageFormat.format(
                resources.getString("borderControl.result.topicValue"), score.correct(), score.total()));
        value.setMinWidth(60.0);
        HBox row = new HBox(10.0, name, bar, value);
        row.setAlignment(Pos.CENTER_LEFT);
        row.getStyleClass().add("topic-row");
        return row;
    }

    private void showMistakes(BorderControlTestSession session) {
        if (session.mistakes().isEmpty()) {
            Label none = new Label(resources.getString("borderControl.result.noMistakes"));
            none.setWrapText(true);
            none.getStyleClass().add("feedback-correct");
            mistakesBox.getChildren().add(none);
            return;
        }
        for (BorderControlTestSession.Answer answer : session.mistakes()) {
            BorderControlQuestion question = answer.question();
            Label prompt = wrapped(question.prompt(), "section-title");
            Label selected = wrapped(MessageFormat.format(
                    resources.getString("borderControl.result.yourAnswer"),
                    optionText(question, answer.selectedOptionId())), "mistake-answer");
            selected.getStyleClass().add("feedback-incorrect");
            Label correctAnswer = wrapped(MessageFormat.format(
                    resources.getString("borderControl.result.correctAnswer"),
                    optionText(question, question.correctOptionId())), "feedback-correct");
            Label explanation = wrapped(MessageFormat.format(
                    resources.getString("borderControl.explanation"), question.explanation()), null);
            Label legal = wrapped(MessageFormat.format(
                    resources.getString("borderControl.legalBasis"), question.legalBasis()),
                    "border-control-legal-basis");
            VBox card = new VBox(4.0, prompt, selected, correctAnswer, explanation, legal);
            card.getStyleClass().add("mistake-card");
            mistakesBox.getChildren().add(card);
        }
    }

    private static String optionText(BorderControlQuestion question, String optionId) {
        return question.options().stream()
                .filter(option -> option.id().equals(optionId))
                .map(BorderControlOption::text)
                .findFirst()
                .orElse(optionId);
    }

    private static Label wrapped(String text, String styleClass) {
        Label label = new Label(text);
        label.setWrapText(true);
        if (styleClass != null) {
            label.getStyleClass().add(styleClass);
        }
        return label;
    }

    @FXML
    private void retryMistakes() {
        testService.retryMistakes();
        navigationService.replace(View.BORDER_CONTROL_QUESTION);
    }

    @FXML
    private void repeatTest() {
        testService.restart();
        navigationService.replace(View.BORDER_CONTROL_QUESTION);
    }

    @FXML
    private void chooseScope() {
        testService.abandon();
        navigationService.goBack();
    }

    @FXML
    private void openMainMenu() {
        testService.abandon();
        navigationService.resetTo(View.START);
    }
}
