package ua.passporttrainer.ui;

import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

import javafx.application.Platform;

/**
 * Starts the JavaFX toolkit once per test JVM.
 *
 * <p>Several UI test classes share one Surefire fork, and JavaFX cannot be restarted after
 * {@link Platform#exit()}, so test classes start it through this helper and never exit it;
 * the forked JVM terminates the toolkit when the test run ends.
 */
final class JavaFxTestToolkit {

    private static boolean started;

    private JavaFxTestToolkit() {
    }

    static synchronized void start() throws InterruptedException {
        if (started) {
            return;
        }
        CountDownLatch ready = new CountDownLatch(1);
        Platform.startup(ready::countDown);
        if (!ready.await(10, TimeUnit.SECONDS)) {
            throw new AssertionError("JavaFX toolkit did not start");
        }
        Platform.setImplicitExit(false);
        started = true;
    }
}
