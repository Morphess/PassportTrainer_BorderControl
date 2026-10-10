package ua.passporttrainer.presentation;

import java.util.EnumMap;

import javafx.beans.binding.Bindings;
import javafx.beans.binding.DoubleBinding;
import javafx.beans.binding.ObjectBinding;
import javafx.beans.property.DoubleProperty;
import javafx.beans.property.SimpleDoubleProperty;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.control.ButtonBase;
import javafx.scene.control.Labeled;
import javafx.scene.control.ScrollPane;
import javafx.scene.image.ImageView;
import javafx.scene.layout.Region;
import javafx.scene.text.Font;
import javafx.scene.text.FontWeight;

/** Container-sized learner typography and uncropped document viewports, in logical units. */
public final class ResponsivePresentation {
    private static final String ATTACHED = ResponsivePresentation.class.getName();

    private enum Role {
        TITLE(28, 36, 44, FontWeight.BOLD),
        SECTION(22, 26, 32, FontWeight.BOLD),
        QUESTION(22, 28, 36, FontWeight.BOLD),
        ANSWER(18, 22, 28, FontWeight.NORMAL),
        METADATA(14, 16, 18, FontWeight.NORMAL),
        BUTTON(16, 18, 22, FontWeight.SEMI_BOLD),
        MARKER(18, 22, 28, FontWeight.BOLD);

        private final double minimum;
        private final double preferred;
        private final double maximum;
        private final FontWeight weight;

        Role(double minimum, double preferred, double maximum, FontWeight weight) {
            this.minimum = minimum;
            this.preferred = preferred;
            this.maximum = maximum;
            this.weight = weight;
        }

        double size(double scale) {
            return scale <= 1 ? minimum + (preferred - minimum) * scale
                    : preferred + (maximum - preferred) * (scale - 1);
        }
    }

    private ResponsivePresentation() { }

    public static void attach(Region root) {
        if (root.getProperties().containsKey(ATTACHED)) {
            return;
        }
        root.getStyleClass().add("responsive-learner");
        Sizing sizing = new Sizing(root);
        root.getProperties().put(ATTACHED, sizing);
        registerNodes(sizing, root);
    }

    /** Registers dynamically created answer cards with the same root-owned typography. */
    public static void register(Region root, Node node) {
        attach(root);
        registerNodes((Sizing) root.getProperties().get(ATTACHED), node);
    }

    private static void registerNodes(Sizing sizing, Node node) {
        if (node instanceof Labeled labeled) {
            if (!labeled.fontProperty().isBound()) {
                labeled.fontProperty().bind(sizing.font(role(labeled)));
            }
            if (labeled.getGraphic() != null) {
                registerNodes(sizing, labeled.getGraphic());
            }
        } else if (node instanceof ScrollPane scroll) {
            if (scroll.getContent() != null) {
                registerNodes(sizing, scroll.getContent());
            }
        } else if (node instanceof Parent parent) {
            for (Node child : parent.getChildrenUnmodifiable()) {
                registerNodes(sizing, child);
            }
        }
    }

    private static Role role(Labeled label) {
        var classes = label.getStyleClass();
        if (classes.contains("screen-title")) return Role.TITLE;
        if (classes.contains("section-title")) return Role.SECTION;
        if (classes.contains("question-text") || classes.contains("question-prompt")
                || classes.contains("question-subject-text")) return Role.QUESTION;
        if (classes.contains("option-marker")) return Role.MARKER;
        if (classes.contains("question-option") || classes.contains("answer-text")
                || classes.contains("question-feedback")) return Role.ANSWER;
        return label instanceof ButtonBase ? Role.BUTTON : Role.METADATA;
    }

    private static final class Sizing {
        private final DoubleProperty scale = new SimpleDoubleProperty();
        private final EnumMap<Role, ObjectBinding<Font>> fonts = new EnumMap<>(Role.class);

        Sizing(Region root) {
            Runnable refresh = () -> {
                // Bounded container scale, quantized to avoid per-pixel font allocation.
                double available = Math.min(root.getWidth() / 1800, root.getHeight() / 1000);
                scale.set(Math.round(Math.clamp((available - 0.55) / 0.45, 0, 2) * 32) / 32.0);
            };
            root.widthProperty().addListener(observable -> refresh.run());
            root.heightProperty().addListener(observable -> refresh.run());
            refresh.run();
        }

        ObjectBinding<Font> font(Role role) {
            return fonts.computeIfAbsent(role, key -> Bindings.createObjectBinding(
                    () -> Font.font(Font.getDefault().getFamily(), key.weight, key.size(scale.get())),
                    scale));
        }
    }

    public static void bindDocument(ImageView image, Region viewport) {
        image.setPreserveRatio(true);
        image.setSmooth(true);
        image.fitWidthProperty().bind(available(viewport, true));
        image.fitHeightProperty().bind(available(viewport, false));
    }

    /** Long headings scroll instead of consuming the image area or hiding footer actions. */
    public static void bindHeader(ScrollPane scroll, Region content, Region root) {
        scroll.prefHeightProperty().bind(Bindings.createDoubleBinding(() ->
                Math.max(0, Math.min(root.getHeight() * 0.4,
                        content.prefHeight(Math.max(1, root.getWidth()
                                - root.getInsets().getLeft() - root.getInsets().getRight())) + 4)),
                root.widthProperty(), root.heightProperty(), content.layoutBoundsProperty()));
    }

    private static DoubleBinding available(Region viewport, boolean width) {
        return Bindings.createDoubleBinding(() -> {
            var insets = viewport.getInsets();
            double space = width ? viewport.getWidth() - insets.getLeft() - insets.getRight()
                    : viewport.getHeight() - insets.getTop() - insets.getBottom();
            return Math.max(1, Math.min(width ? 1100 : 850, space));
        }, width ? viewport.widthProperty() : viewport.heightProperty(), viewport.insetsProperty());
    }
}
