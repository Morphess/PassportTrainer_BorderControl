package ua.passporttrainer.presentation;

import java.text.MessageFormat;
import java.util.Objects;
import java.util.ResourceBundle;
import javafx.scene.control.ComboBox;
import javafx.scene.control.ListCell;
import javafx.scene.control.Label;
import ua.passporttrainer.model.QuizMode;
import ua.passporttrainer.model.AssessmentVersion;

/** Public publication metadata only; never questions, grading keys or internal source codes. */
public final class PublishedAssessmentPresentation {
    private final ResourceBundle resources;
    private final ScopePresentation scopes;

    public PublishedAssessmentPresentation(ResourceBundle resources) {
        this.resources = Objects.requireNonNull(resources, "resources");
        scopes = new ScopePresentation(resources);
    }

    public String label(AssessmentVersion version) {
        return MessageFormat.format(resources.getString("examination.authored.item"), version.title(),
                version.versionNumber(), version.totalQuestionCount(), policies(version))
                + " · " + scopes.label(version.geographicScope());
    }

    public String policies(AssessmentVersion version) {
        String duration = version.duration().map(value -> MessageFormat.format(
                resources.getString("examination.authored.duration"), value.toSeconds()))
                .orElseGet(() -> resources.getString("examination.authored.untimed"));
        String threshold = version.passThresholdPercent().isPresent()
                ? MessageFormat.format(resources.getString("examination.authored.threshold"), version.passThresholdPercent().getAsInt())
                : resources.getString("examination.authored.noThreshold");
        return resources.getString("examination.source." + version.source().name()) + " · " + duration + " · " + threshold;
    }

    public Label placeholder(String key) {
        Label label = new Label(resources.getString(key));
        label.setWrapText(true);
        label.setMaxWidth(500);
        return label;
    }

    public void configureProfileSelector(ComboBox<Boolean> selector, QuizMode mode) {
        selector.getItems().setAll(Boolean.FALSE, Boolean.TRUE);
        selector.setCellFactory(ignored -> profileCell(mode));
        selector.setButtonCell(profileCell(mode));
        selector.setValue(Boolean.FALSE);
    }

    private ListCell<Boolean> profileCell(QuizMode mode) {
        return new ListCell<>() {
            @Override
            protected void updateItem(Boolean advanced, boolean empty) {
                super.updateItem(advanced, empty);
                setText(empty || advanced == null ? null : resources.getString(!advanced
                        ? "assessment.profile.standard" : mode == QuizMode.TRAINING
                        ? "assessment.profile.training20" : "assessment.profile.examination30"));
            }
        };
    }
}