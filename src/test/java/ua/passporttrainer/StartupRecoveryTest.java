package ua.passporttrainer;

import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.Duration;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;
import java.util.regex.Pattern;

import javafx.application.Platform;
import javafx.scene.Parent;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.stage.Stage;
import javafx.scene.Scene;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.DialogPane;
import javafx.scene.layout.StackPane;
import javafx.stage.Window;
import org.junit.jupiter.api.Test;
import ua.passporttrainer.controller.JavaFxAssessmentActionConfirmation;
import ua.passporttrainer.controller.JavaFxQuestionArchiveConfirmation;
import ua.passporttrainer.controller.JavaFxSessionAbandonmentConfirmation;
import ua.passporttrainer.model.QuizMode;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Forked toolkits isolate failed static resource initialization from other native UI tests. */
class StartupRecoveryTest {
    @TempDir Path directory;

    @ParameterizedTest
    @ValueSource(strings = {"missing-terminology", "invalid-terminology", "invalid-geography", "blocked-data", "overlapping-roots"})
    void startupFailureIsVisibleFailClosedAndNonSensitive(String scenario) throws Exception {
        Path profile = Files.createDirectories(directory.resolve("sensitive-path-marker"));
        Path classes = Path.of(PassportTrainerApplication.class.getProtectionDomain().getCodeSource().getLocation().toURI());
        Path isolatedClasses = directory.resolve("classes");
        try (var entries = Files.walk(classes)) {
            for (Path source : entries.toList()) {
                Path target = isolatedClasses.resolve(classes.relativize(source));
                if (Files.isDirectory(source)) Files.createDirectories(target);
                else Files.copy(source, target, StandardCopyOption.COPY_ATTRIBUTES);
            }
        }
        if (scenario.equals("missing-terminology")) {
            Files.delete(isolatedClasses.resolve("terminology/documents-v1.tsv"));
        } else if (scenario.equals("invalid-terminology")) {
            Files.writeString(isolatedClasses.resolve("terminology/registry.properties"),
                    "revision=CORRUPTED\ndocumentsSha256=invalid\n");
        } else if (scenario.equals("invalid-geography")) {
            Files.writeString(isolatedClasses.resolve("geography/registry.properties"), "revision=CORRUPTED\n");
        }
        Path assets = Path.of("Зразки паспортних документів").toAbsolutePath();
        Path database = profile.resolve("application.sqlite");
        Path media = profile.resolve("media");
        if (scenario.equals("blocked-data")) {
            Path blocked = Files.writeString(profile.resolve("blocked-parent"), "retained");
            database = blocked.resolve("application.sqlite");
        } else if (scenario.equals("overlapping-roots")) {
            assets = Files.createDirectories(profile.resolve("fixture-assets"));
            media = assets.resolve("media");
        }
        String classpath = isolatedClasses + File.pathSeparator + String.join(File.pathSeparator,
                Arrays.stream(System.getProperty("java.class.path").split(Pattern.quote(File.pathSeparator)))
                        .filter(entry -> !Path.of(entry).toAbsolutePath().normalize().equals(classes.toAbsolutePath().normalize()))
                        .toList());
        String executable = System.getProperty("os.name", "").startsWith("Windows") ? "java.exe" : "java";
        List<String> command = List.of(Path.of(System.getProperty("java.home"), "bin", executable).toString(),
                "-cp", classpath,
                "-Dpassporttrainer.catalogue.path=" + Path.of("data/passport-catalogue/passport-catalogue.sqlite").toAbsolutePath(),
                "-Dpassporttrainer.assets.root=" + assets,
                "-Dpassporttrainer.application.database.path=" + database,
                "-Dpassporttrainer.application.media.root=" + media,
                Probe.class.getName());
        executeProbe(command, scenario);
        if (scenario.equals("missing-terminology")) {
            Files.copy(classes.resolve("terminology/documents-v1.tsv"),
                    isolatedClasses.resolve("terminology/documents-v1.tsv"));
            var repairedCommand = new java.util.ArrayList<>(command);
            repairedCommand.add("repaired");
            executeProbe(repairedCommand, "repaired-terminology");
        }
        if (scenario.equals("blocked-data")) {
            assertEquals("retained", Files.readString(profile.resolve("blocked-parent")));
        }
    }

    @Test
    void confirmationsRemainOwnedAndCancelNeverApprovesOrLeavesDialogs() throws Exception {
        String executable = System.getProperty("os.name", "").startsWith("Windows") ? "java.exe" : "java";
        executeProbe(List.of(Path.of(System.getProperty("java.home"), "bin", executable).toString(),
                "-cp", System.getProperty("java.class.path"), ConfirmationProbe.class.getName()), "owned-confirmations");
    }

    @Test
    void realMavenLauncherCreatesAdministratorAndLogsBackInWithRuntimeDependencies() throws Exception {
        Path agent = directory.resolve("launcher-ui-probe.jar");
        var manifest = new java.util.jar.Manifest();
        manifest.getMainAttributes().putValue("Manifest-Version", "1.0");
        manifest.getMainAttributes().putValue("Premain-Class", LauncherUiProbeAgent.class.getName());
        try (var jar = new java.util.jar.JarOutputStream(Files.newOutputStream(agent), manifest)) {
            for (String name : List.of(LauncherUiProbeAgent.class.getName(), LauncherUiProbeAgent.class.getName() + "$Ui")) {
                String resource = name.replace('.', '/') + ".class";
                jar.putNextEntry(new java.util.jar.JarEntry(resource));
                try (var source = java.util.Objects.requireNonNull(
                        LauncherUiProbeAgent.class.getClassLoader().getResourceAsStream(resource))) {
                    source.transferTo(jar);
                }
                jar.closeEntry();
            }
        }
        List<String> command = System.getProperty("os.name", "").startsWith("Windows")
                ? List.of("cmd", "/d", "/c", "mvnw.cmd", "exec:exec") : List.of("./mvnw", "exec:exec");
        Path output = directory.resolve("launcher-output.log");
        var builder = new ProcessBuilder(command).redirectErrorStream(true).redirectOutput(output.toFile());
        builder.environment().put("JAVA_HOME", System.getProperty("java.home"));
        builder.environment().put("JAVA_TOOL_OPTIONS",
                "-javaagent:\"" + agent + "\""
                        + " -Dpassporttrainer.application.database.path=\"" + directory.resolve("launcher.sqlite") + "\""
                        + " -Dpassporttrainer.application.media.root=\"" + directory.resolve("launcher-media") + "\"");
        Process child = builder.start();
        boolean finished = child.waitFor(120, TimeUnit.SECONDS);
        if (!finished) {
            child.descendants().forEach(ProcessHandle::destroyForcibly);
            child.destroyForcibly().waitFor();
        }
        String logged = Files.readString(output);
        assertTrue(finished, "The real Maven launcher must complete its bounded first-admin/login flow");
        String diagnosis = logged.lines().filter(line -> line.startsWith("LAUNCHER_UI_"))
                .collect(java.util.stream.Collectors.joining("; "));
        assertEquals(0, child.exitValue(), "Real launcher failed: " + diagnosis);
        assertTrue(logged.contains("LAUNCHER_UI_PASS"), "First-admin creation, hashing, persistence and login must succeed");
    }

    private static void executeProbe(List<String> command, String scenario) throws Exception {
        Process child = new ProcessBuilder(command).redirectErrorStream(true).start();
        boolean finished = child.waitFor(Duration.ofSeconds(35).toMillis(), TimeUnit.MILLISECONDS);
        if (!finished) child.destroyForcibly().waitFor();
        String output = new String(child.getInputStream().readAllBytes(), java.nio.charset.StandardCharsets.UTF_8);
        assertTrue(finished, "Native probe must terminate without a startup/dialog loop");
        assertEquals(0, child.exitValue(), "Native probe failed for " + scenario);
        assertTrue(output.contains("STARTUP_RECOVERY_PASS"), "Native safety checks must complete");
    }

    public static final class Probe {
        public static void main(String[] arguments) throws Exception {
            AtomicReference<Throwable> failure = new AtomicReference<>();
            CountDownLatch complete = new CountDownLatch(1);
            Platform.startup(() -> {
                Stage stage = new Stage();
                try {
                    new PassportTrainerApplication().start(stage);
                    Parent root = stage.getScene().getRoot();
                    root.applyCss(); root.layout();
                    if (arguments.length > 0 && arguments[0].equals("repaired")) {
                        if (!stage.isShowing() || !(root.lookup("#createAdministratorButton") instanceof Button create)
                                || create.isDisabled()) {
                            throw new AssertionError("Repaired resources must permit normal first-run setup after restart");
                        }
                        return;
                    }
                    if (!stage.isShowing() || !(root.lookup("#statusLabel") instanceof Label status) || !status.isVisible()) {
                        throw new AssertionError("Missing unavailable desktop");
                    }
                    for (String selector : List.of("#learningButton", "#trainingButton", "#examinationButton", "#catalogueButton")) {
                        if (!(root.lookup(selector) instanceof Button action) || !action.isDisabled()) {
                            throw new AssertionError("Startup failure must not enable learner actions");
                        }
                    }
                    String message = status.getText();
                    if (!message.matches("(?s).*[А-Яа-яІіЇїЄє].*") || message.contains("sensitive-path-marker")
                            || message.contains("Exception") || message.contains("/home/") || message.contains("C:\\")) {
                        throw new AssertionError("Startup failure must be localized without technical/private details");
                    }
                } catch (Throwable problem) {
                    failure.set(problem);
                } finally {
                    stage.close(); complete.countDown();
                }
            });
            if (!complete.await(25, TimeUnit.SECONDS)) throw new AssertionError("Startup did not settle");
            Platform.exit();
            if (failure.get() != null) {
                System.err.println("STARTUP_RECOVERY_FAILURE=" + failure.get().getClass().getSimpleName());
                System.exit(2);
            }
            System.out.println("STARTUP_RECOVERY_PASS");
        }
    }
    public static final class ConfirmationProbe {
        public static void main(String[] arguments) throws Exception {
            AtomicReference<Throwable> failure = new AtomicReference<>();
            CountDownLatch complete = new CountDownLatch(1);
            Platform.startup(() -> {
                Stage owner = new Stage();
                owner.setScene(new Scene(new StackPane(), 640, 480));
                owner.show();
                var resources = java.util.ResourceBundle.getBundle("i18n.messages");
                var assessment = new JavaFxAssessmentActionConfirmation(resources, owner);
                var question = new JavaFxQuestionArchiveConfirmation(resources, owner);
                var session = new JavaFxSessionAbandonmentConfirmation(resources, owner);
                List<java.util.function.BooleanSupplier> confirmations = List.of(
                        () -> assessment.confirmPublish("Isolated publication", 1),
                        () -> assessment.confirmArchive("Isolated publication"),
                        () -> question.confirmArchive("Isolated question"),
                        () -> session.confirmAbandonment(QuizMode.TRAINING),
                        () -> session.confirmAbandonment(QuizMode.EXAMINATION));
                try {
                    for (var confirmation : confirmations) {
                        boolean[] correctlyOwned = {false};
                        Platform.runLater(() -> {
                            Stage dialog = (Stage) Window.getWindows().stream()
                                    .filter(window -> window != owner && window.isShowing()).findFirst().orElseThrow();
                            correctlyOwned[0] = dialog.getOwner() == owner;
                            DialogPane pane = (DialogPane) dialog.getScene().getRoot();
                            var cancel = pane.getButtonTypes().stream()
                                    .filter(type -> type.getButtonData() == ButtonBar.ButtonData.CANCEL_CLOSE)
                                    .findFirst().orElseThrow();
                            ((Button) pane.lookupButton(cancel)).fire();
                        });
                        if (confirmation.getAsBoolean() || !correctlyOwned[0] || !owner.isShowing()
                                || Window.getWindows().stream().anyMatch(window -> window != owner && window.isShowing())) {
                            throw new AssertionError("Cancel must preserve the owner without approving or leaving a dialog");
                        }
                    }
                } catch (Throwable problem) {
                    failure.set(problem);
                } finally {
                    owner.close(); complete.countDown();
                }
            });
            if (!complete.await(25, TimeUnit.SECONDS)) throw new AssertionError("Dialog did not settle");
            Platform.exit();
            if (failure.get() != null) {
                System.err.println("CONFIRMATION_FAILURE=" + failure.get().getClass().getSimpleName());
                System.exit(2);
            }
            System.out.println("STARTUP_RECOVERY_PASS");
        }
    }
}
