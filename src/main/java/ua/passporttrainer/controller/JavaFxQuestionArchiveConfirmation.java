package ua.passporttrainer.controller;

import java.text.MessageFormat;
import java.util.Locale;
import java.util.Objects;
import java.util.ResourceBundle;

import javafx.scene.control.Alert;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.ButtonType;
import javafx.stage.Window;

/** JavaFX confirmation dialog for the irreversible Question Bank archive transition. */
public final class JavaFxQuestionArchiveConfirmation implements QuestionArchiveConfirmation {

    private final ResourceBundle resources;
    private final Locale locale;
    private final Window owner;

    public JavaFxQuestionArchiveConfirmation(ResourceBundle resources, Window owner) {
        this.resources = Objects.requireNonNull(resources, "resources");
        this.owner = Objects.requireNonNull(owner, "owner");
        Locale bundleLocale = resources.getLocale();
        locale = bundleLocale == null || bundleLocale.equals(Locale.ROOT)
                ? Locale.forLanguageTag("uk")
                : bundleLocale;
    }

    @Override
    public boolean confirmArchive(String prompt) {
        Objects.requireNonNull(prompt, "prompt");
        ButtonType archive = new ButtonType(
                resources.getString("questionBank.archive.confirm"),
                ButtonBar.ButtonData.OK_DONE
        );
        ButtonType cancel = new ButtonType(
                resources.getString("questionBank.archive.cancel"),
                ButtonBar.ButtonData.CANCEL_CLOSE
        );
        Alert alert = new Alert(Alert.AlertType.CONFIRMATION);
        alert.initOwner(owner);
        alert.setTitle(resources.getString("questionBank.archive.title"));
        alert.setHeaderText(resources.getString("questionBank.archive.header"));
        alert.setContentText(new MessageFormat(
                resources.getString("questionBank.archive.content"), locale
        ).format(new Object[]{prompt}));
        alert.getButtonTypes().setAll(archive, cancel);
        return alert.showAndWait().filter(archive::equals).isPresent();
    }
}
