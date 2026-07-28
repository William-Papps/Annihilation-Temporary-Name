package me.jadehypixel.annihilation.game.instance;

import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.Map;
import java.util.Objects;

/**
 * Owns cancellable work for exactly one game. Closing one scope cannot affect
 * tasks registered to another scope.
 */
public final class GameTaskScope implements AutoCloseable {
    private final Map<CancellableTask, Boolean> tasks = new IdentityHashMap<>();
    private boolean closed;

    public synchronized <T extends CancellableTask> T track(T task) {
        T checked = Objects.requireNonNull(task, "task");
        if (closed) {
            checked.cancel();
            throw new IllegalStateException("Cannot register a task after the game scope closed");
        }
        tasks.put(checked, Boolean.TRUE);
        return checked;
    }

    public synchronized void release(CancellableTask task) {
        tasks.remove(Objects.requireNonNull(task, "task"));
    }

    public synchronized int activeTaskCount() {
        tasks.keySet().removeIf(CancellableTask::isCancelled);
        return tasks.size();
    }

    public synchronized boolean isClosed() {
        return closed;
    }

    @Override
    public synchronized void close() {
        if (closed) {
            return;
        }
        closed = true;
        RuntimeException failure = null;
        for (CancellableTask task : new ArrayList<>(tasks.keySet())) {
            try {
                task.cancel();
            } catch (RuntimeException error) {
                if (failure == null) {
                    failure = error;
                } else {
                    failure.addSuppressed(error);
                }
            }
        }
        tasks.clear();
        if (failure != null) {
            throw failure;
        }
    }

    public interface CancellableTask {
        void cancel();

        boolean isCancelled();
    }
}
