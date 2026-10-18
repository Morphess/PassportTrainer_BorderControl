package ua.passporttrainer;

import java.lang.instrument.Instrumentation;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;

import javafx.application.Platform;
import javafx.scene.Parent;
import javafx.scene.control.Button;
import javafx.scene.control.TextInputControl;
import javafx.scene.control.ToggleButton;
import javafx.stage.Stage;
import javafx.stage.Window;

/** Test-only UI driver; the real Maven child owns classpath resolution and toolkit startup. */
public final class LauncherUiProbeAgent {
    private LauncherUiProbeAgent() { }

    public static void premain(String arguments, Instrumentation instrumentation) {
        if (!System.getProperty("sun.java.command", "").startsWith("ua.passporttrainer.Launcher")) return;
        // Do not resolve JavaFX in Maven's own JVM, where application dependencies are not installed.
        try {
            Class.forName(LauncherUiProbeAgent.class.getName() + "$Ui").getMethod("start").invoke(null);
        } catch (ReflectiveOperationException failure) {
            System.out.println("LAUNCHER_UI_FAILURE=DRIVER_START");
            System.exit(2);
        }
    }

    public static final class Ui {
        private Ui() { }

        public static void start() {
            var claimed = new AtomicBoolean();
            var watcher = Executors.newSingleThreadScheduledExecutor(task -> {
                Thread thread = new Thread(task, "isolated-launcher-ui-probe");
                thread.setDaemon(true);
                return thread;
            });
            long limit = System.nanoTime() + TimeUnit.SECONDS.toNanos(40);
            watcher.scheduleWithFixedDelay(() -> {
                if (claimed.get()) return;
                if (System.nanoTime() > limit) {
                    System.out.println("LAUNCHER_UI_FAILURE=FIRST_RUN_NOT_READY");
                    System.exit(2);
                }
                try {
                    Platform.runLater(() -> {
                        if (claimed.get()) return;
                        for (Window window : List.copyOf(Window.getWindows())) {
                            if (!(window instanceof Stage stage) || stage.getScene() == null) continue;
                            Parent root = stage.getScene().getRoot();
                            root.applyCss(); root.layout();
                            if (!(root.lookup("#createAdministratorButton") instanceof Button create)) continue;
                            if (!claimed.compareAndSet(false, true)) return;
                            watcher.shutdown();
                            try {
                                String credential = UUID.randomUUID() + "Aa9!";
                                field(root, "#usernameField").setText("launchgateadmin");
                                field(root, "#displayNameField").setText("Isolated launcher gate");
                                field(root, "#passwordField").setText(credential);
                                field(root, "#passwordConfirmationField").setText(credential);
                                create.fire();
                                Parent home = stage.getScene().getRoot();
                                home.applyCss(); home.layout();
                                if (!(home.lookup("#scopeWORLD") instanceof ToggleButton world) || !world.isSelected()
                                        || !((Button) home.lookup("#questionBankButton")).isVisible()) {
                                    throw new AssertionError("First-admin creation failed");
                                }
                                ((Button) home.lookup("#logoutButton")).fire();
                                Parent login = stage.getScene().getRoot();
                                login.applyCss(); login.layout();
                                field(login, "#usernameField").setText("launchgateadmin");
                                field(login, "#passwordField").setText(credential);
                                ((Button) login.lookup("#loginButton")).fire();
                                Parent authenticated = stage.getScene().getRoot();
                                authenticated.applyCss(); authenticated.layout();
                                if (!(authenticated.lookup("#scopeWORLD") instanceof ToggleButton selected)
                                        || !selected.isSelected()) throw new AssertionError("Administrator login failed");
                                System.out.println("LAUNCHER_UI_PASS");
                                stage.close();
                                Platform.exit();
                            } catch (Throwable failure) {
                                System.out.println("LAUNCHER_UI_FAILURE=" + failure.getClass().getSimpleName());
                                System.exit(2);
                            }
                            return;
                        }
                    });
                } catch (IllegalStateException toolkitNotStarted) {
                    // Wait for Application.launch rather than initializing a second toolkit.
                }
            }, 0, 50, TimeUnit.MILLISECONDS);
        }

        private static TextInputControl field(Parent root, String selector) {
            return (TextInputControl) root.lookup(selector);
        }
    }
}
