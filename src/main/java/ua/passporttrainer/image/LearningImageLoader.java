package ua.passporttrainer.image;

import java.io.InputStream;
import java.util.HashSet;
import java.util.Set;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.FutureTask;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;

import javafx.application.Platform;
import javafx.scene.image.Image;

/** View-owned bounded decoding; no full-resolution catalogue cache or work on the JavaFX thread. */
public final class LearningImageLoader implements AutoCloseable {
    public record Result(Image image, boolean failed) { }
    public final class Ticket implements AutoCloseable {
        private final ThreadPoolExecutor executor;
        private FutureTask<Void> task;
        private boolean cancelled;

        private Ticket(ThreadPoolExecutor executor) { this.executor = executor; }

        @Override public void close() {
            cancelled = true;
            if (task != null) {
                task.cancel(true);
                executor.remove(task);
            }
            tickets.remove(this);
        }
    }

    private final PassportImageLocator locator;
    private final ThreadPoolExecutor thumbnails = executor(2, 24, "learning-thumbnail");
    private final ThreadPoolExecutor presentation = executor(1, 1, "learning-document");
    private final Set<Ticket> tickets = new HashSet<>();
    private boolean closed;

    public LearningImageLoader(PassportImageLocator locator) { this.locator = locator; }

    /** Invoke and cancel on the FX thread. At most two thumbnail decodes plus one selected decode. */
    public Ticket load(String relativePath, boolean thumbnail, Consumer<Result> completed) {
        if (closed) throw new IllegalStateException("Learning image loader is closed");
        ThreadPoolExecutor executor = thumbnail ? thumbnails : presentation;
        Ticket ticket = new Ticket(executor);
        tickets.add(ticket);
        ticket.task = new FutureTask<>(() -> {
            Result result;
            try (InputStream stream = locator.locate(relativePath).toURL().openStream()) {
                Image image = new Image(stream, thumbnail ? 144 : 1600, thumbnail ? 108 : 1200, true, true);
                result = new Result(image.isError() ? null : image, image.isError());
            } catch (Exception failure) {
                result = new Result(null, true);
            }
            if (!Thread.currentThread().isInterrupted()) {
                Result loaded = result;
                Platform.runLater(() -> {
                    tickets.remove(ticket);
                    if (!closed && !ticket.cancelled) completed.accept(loaded);
                });
            }
            return null;
        });
        try {
            executor.execute(ticket.task);
        } catch (RejectedExecutionException full) {
            ticket.close();
            // A saturated preview is recoverable by re-selection; it never removes its registered entry.
            completed.accept(new Result(null, true));
        }
        return ticket;
    }

    @Override public void close() {
        closed = true;
        for (Ticket ticket : Set.copyOf(tickets)) ticket.close();
        thumbnails.shutdownNow();
        presentation.shutdownNow();
    }

    private static ThreadPoolExecutor executor(int workers, int queueSize, String name) {
        return new ThreadPoolExecutor(workers, workers, 0L, TimeUnit.MILLISECONDS,
                new ArrayBlockingQueue<>(queueSize), runnable -> {
                    Thread worker = new Thread(runnable, name);
                    worker.setDaemon(true);
                    return worker;
                }, new ThreadPoolExecutor.AbortPolicy());
    }
}
