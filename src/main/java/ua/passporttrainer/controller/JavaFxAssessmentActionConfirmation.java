package ua.passporttrainer.controller;

import java.text.MessageFormat;
import java.util.Objects;
import java.util.ResourceBundle;

import javafx.scene.control.Alert;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.ButtonType;
import javafx.stage.Window;

/** Localized JavaFX confirmations for assessment publication and archive. */
public final class JavaFxAssessmentActionConfirmation implements AssessmentActionConfirmation {

    private final ResourceBundle resources;
    private final Window owner;

    public JavaFxAssessmentActionConfirmation(ResourceBundle resources, Window owner) {
        this.resources = Objects.requireNonNull(resources, "resources");
        this.owner = Objects.requireNonNull(owner, "owner");
    }

    @Override
    public boolean confirmPublish(String title, int questionCount) {
        return confirm(
                "assessmentBuilder.publish.title",
                "assessmentBuilder.publish.header",
                MessageFormat.format(
                        resources.getString("assessmentBuilder.publish.content"),
                        title,
                        questionCount
                ),
                "assessmentBuilder.publish.confirm"
        );
    }

    @Override
    public boolean confirmArchive(String title) {
        return confirm(
                "assessmentBuilder.archive.title",
                "assessmentBuilder.archive.header",
                MessageFormat.format(
                        resources.getString("assessmentBuilder.archive.content"), title
                ),
                "assessmentBuilder.archive.confirm"
        );
    }

    private boolean confirm(
            String titleKey,
            String headerKey,
            String content,
            String confirmKey
    ) {
        Alert alert = new Alert(Alert.AlertType.CONFIRMATION);
        alert.initOwner(owner);
        alert.setTitle(resources.getString(titleKey));
        alert.setHeaderText(resources.getString(headerKey));
        alert.setContentText(content);
        ButtonType confirm = new ButtonType(
                resources.getString(confirmKey), ButtonBar.ButtonData.OK_DONE
        );
        ButtonType cancel = new ButtonType(
                resources.getString("common.cancel"), ButtonBar.ButtonData.CANCEL_CLOSE
        );
        alert.getButtonTypes().setAll(confirm, cancel);
        return alert.showAndWait().filter(confirm::equals).isPresent();
    }
}
