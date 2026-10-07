package ua.passporttrainer.controller;

import java.io.File;
import java.nio.file.Path;
import java.util.Objects;
import java.util.Optional;
import java.util.ResourceBundle;

import javafx.stage.FileChooser;
import javafx.stage.Window;

/** JavaFX file selection adapter; the backend remains authoritative for decoded-image validation. */
public final class JavaFxMediaSourceChooser implements MediaSourceChooser {

    private final ResourceBundle resources;

    public JavaFxMediaSourceChooser(ResourceBundle resources) {
        this.resources = Objects.requireNonNull(resources, "resources");
    }

    @Override
    public Optional<Path> chooseImage(Window owner) {
        FileChooser chooser = new FileChooser();
        chooser.setTitle(resources.getString("questionBank.media.chooseTitle"));
        chooser.getExtensionFilters().setAll(
                new FileChooser.ExtensionFilter(
                        resources.getString("questionBank.media.supportedFiles"),
                        "*.png", "*.jpg", "*.jpeg"
                ),
                new FileChooser.ExtensionFilter(
                        resources.getString("questionBank.media.allFiles"), "*.*"
                )
        );
        File selected = chooser.showOpenDialog(owner);
        return selected == null ? Optional.empty() : Optional.of(selected.toPath());
    }
}
