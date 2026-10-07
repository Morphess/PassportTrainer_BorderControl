package ua.passporttrainer.controller;

import java.nio.file.Path;
import java.util.Optional;

import javafx.stage.Window;

/** Selects an external source image; managed validation and storage remain in AdminMediaService. */
@FunctionalInterface
public interface MediaSourceChooser {

    Optional<Path> chooseImage(Window owner);
}
