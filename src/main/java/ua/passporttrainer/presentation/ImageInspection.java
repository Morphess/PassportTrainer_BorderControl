package ua.passporttrainer.presentation;

import java.util.ResourceBundle;

import javafx.beans.value.ChangeListener;
import javafx.geometry.Insets;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.input.KeyCode;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.StackPane;
import javafx.stage.Modality;
import javafx.stage.Stage;

/** A neutral owned image viewer: no answers, session state, navigation or timer ownership. */
public final class ImageInspection {
    private ImageInspection() { }

    public static void show(ImageView source, ResourceBundle resources) {
        Image loaded = source.getImage();
        Scene sourceScene = source.getScene();
        if (loaded == null || loaded.isError() || loaded.getProgress() < 1
                || sourceScene == null || sourceScene.getWindow() == null) {
            return;
        }
        Stage inspection = new Stage();
        inspection.initOwner(sourceScene.getWindow());
        inspection.initModality(Modality.WINDOW_MODAL);
        inspection.setTitle(resources.getString("imageInspection.title"));
        ImageView image = new ImageView(loaded);
        image.setAccessibleText(source.getAccessibleText());
        StackPane viewport = new StackPane(image);
        viewport.setMinSize(0, 0);
        viewport.getStyleClass().addAll("image-panel", "document-primary");
        ResponsivePresentation.bindDocument(image, viewport);
        Label notice = new Label(resources.getString("imageInspection.notice"));
        notice.setWrapText(true);
        notice.getStyleClass().add("support-label");
        Button close = new Button(resources.getString("imageInspection.close"));
        close.setCancelButton(true);
        close.setOnAction(event -> inspection.close());
        BorderPane root = new BorderPane(viewport, notice, null, close, null);
        root.setPadding(new Insets(18));
        BorderPane.setMargin(notice, new Insets(0, 0, 12, 0));
        BorderPane.setMargin(close, new Insets(12, 0, 0, 0));
        ResponsivePresentation.attach(root);
        Scene scene = new Scene(root);
        scene.getStylesheets().setAll(sourceScene.getStylesheets());
        scene.setOnKeyPressed(event -> {
            if (event.getCode() == KeyCode.ESCAPE) {
                inspection.close();
                event.consume();
            }
        });
        inspection.setScene(scene);
        inspection.setWidth(Math.clamp(sourceScene.getWindow().getWidth() * 0.9, 480, 1240));
        inspection.setHeight(Math.clamp(sourceScene.getWindow().getHeight() * 0.9, 360, 960));
        ChangeListener<Scene> detach = (observable, previous, current) -> {
            if (current != sourceScene) {
                inspection.close();
            }
        };
        ChangeListener<Image> replaced = (observable, previous, current) -> inspection.close();
        source.sceneProperty().addListener(detach);
        source.imageProperty().addListener(replaced);
        inspection.setOnHidden(event -> {
            source.sceneProperty().removeListener(detach);
            source.imageProperty().removeListener(replaced);
        });
        // Nonblocking: JavaFX pulses and the authoritative coordinator countdown keep running.
        inspection.show();
        close.requestFocus();
    }
}
