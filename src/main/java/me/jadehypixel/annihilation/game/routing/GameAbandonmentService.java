package me.jadehypixel.annihilation.game.routing;

import me.jadehypixel.annihilation.game.instance.GameInstance;
import me.jadehypixel.annihilation.game.instance.GameLifecycleState;
import me.jadehypixel.annihilation.game.instance.GameTaskScope;

import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.function.IntSupplier;

/**
 * Starts one instance-scoped abandonment deadline only while a running match
 * has no online participants.
 */
public final class GameAbandonmentService {
    private final Scheduler scheduler;
    private final Map<UUID, Deadline> deadlines =
            new LinkedHashMap<>();
    private Duration grace;

    public GameAbandonmentService(Duration grace, Scheduler scheduler) {
        this.grace = requireGrace(grace);
        this.scheduler = Objects.requireNonNull(scheduler, "scheduler");
    }

    public synchronized void replaceGrace(Duration grace) {
        this.grace = requireGrace(grace);
    }

    public synchronized boolean update(
            GameInstance game,
            IntSupplier onlineParticipants,
            Runnable abandon
    ) {
        GameInstance checkedGame = Objects.requireNonNull(game, "game");
        IntSupplier checkedPopulation = Objects.requireNonNull(
                onlineParticipants, "onlineParticipants");
        Runnable checkedAbandon = Objects.requireNonNull(abandon, "abandon");
        if (checkedGame.lifecycle() != GameLifecycleState.RUNNING
                || checkedPopulation.getAsInt() > 0) {
            cancel(checkedGame.id());
            return false;
        }
        if (deadlines.containsKey(checkedGame.id())) {
            return false;
        }
        GameTaskScope.CancellableTask task = scheduler.schedule(
                grace,
                () -> expire(
                        checkedGame,
                        checkedPopulation,
                        checkedAbandon));
        try {
            checkedGame.tasks().track(task);
        } catch (RuntimeException failure) {
            task.cancel();
            throw failure;
        }
        deadlines.put(
                checkedGame.id(), new Deadline(checkedGame, task));
        return true;
    }

    public synchronized boolean pending(UUID gameId) {
        return deadlines.containsKey(Objects.requireNonNull(
                gameId, "gameId"));
    }

    public synchronized boolean cancel(UUID gameId) {
        UUID checkedGame = Objects.requireNonNull(gameId, "gameId");
        Deadline deadline = deadlines.remove(checkedGame);
        if (deadline == null) {
            return false;
        }
        deadline.task().cancel();
        deadline.game().tasks().release(deadline.task());
        return true;
    }

    public synchronized void clear() {
        deadlines.values().forEach(deadline -> {
            deadline.task().cancel();
            deadline.game().tasks().release(deadline.task());
        });
        deadlines.clear();
    }

    private void expire(
            GameInstance game,
            IntSupplier onlineParticipants,
        Runnable abandon
    ) {
        synchronized (this) {
            Deadline deadline =
                    deadlines.remove(game.id());
            if (deadline == null) {
                return;
            }
            game.tasks().release(deadline.task());
        }
        if (game.lifecycle() == GameLifecycleState.RUNNING
                && onlineParticipants.getAsInt() == 0) {
            abandon.run();
        }
    }

    private static Duration requireGrace(Duration grace) {
        Duration checked = Objects.requireNonNull(grace, "grace");
        if (checked.isZero() || checked.isNegative()) {
            throw new IllegalArgumentException(
                    "Abandonment grace must be positive");
        }
        return checked;
    }

    @FunctionalInterface
    public interface Scheduler {
        GameTaskScope.CancellableTask schedule(
                Duration delay,
                Runnable action);
    }

    private record Deadline(
            GameInstance game,
            GameTaskScope.CancellableTask task
    ) {
        private Deadline {
            Objects.requireNonNull(game, "game");
            Objects.requireNonNull(task, "task");
        }
    }
}
