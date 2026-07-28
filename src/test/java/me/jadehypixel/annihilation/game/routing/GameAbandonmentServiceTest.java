package me.jadehypixel.annihilation.game.routing;

import me.jadehypixel.annihilation.game.instance.GameInstance;
import me.jadehypixel.annihilation.game.instance.GameLifecycleState;
import me.jadehypixel.annihilation.game.instance.GameTaskScope;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class GameAbandonmentServiceTest {
    @Test
    void oneRemainingPlayerNeverStartsAbandonment() {
        ManualScheduler scheduler = new ManualScheduler();
        GameAbandonmentService service = new GameAbandonmentService(
                Duration.ofSeconds(30), scheduler);
        GameInstance game = RoutingTestFixtures.runningPublicGame();

        assertFalse(service.update(game, () -> 1, () -> {
        }));
        assertFalse(service.pending(game.id()));
        assertEquals(0, scheduler.tasks.size());
    }

    @Test
    void zeroPlayersAbandonsOnlyAfterTheGraceExpires() {
        ManualScheduler scheduler = new ManualScheduler();
        GameAbandonmentService service = new GameAbandonmentService(
                Duration.ofSeconds(30), scheduler);
        GameInstance game = RoutingTestFixtures.runningPublicGame();
        AtomicInteger population = new AtomicInteger();

        assertTrue(service.update(
                game,
                population::get,
                () -> game.transitionTo(
                        GameLifecycleState.ABANDONED,
                        Instant.now())));
        assertTrue(service.pending(game.id()));
        assertEquals(Duration.ofSeconds(30), scheduler.delays.getFirst());

        scheduler.tasks.getFirst().run();

        assertEquals(
                GameLifecycleState.ABANDONED, game.lifecycle());
        assertFalse(service.pending(game.id()));
        assertTrue(game.tasks().isClosed());
    }

    @Test
    void rejoiningCancelsThePendingDeadline() {
        ManualScheduler scheduler = new ManualScheduler();
        GameAbandonmentService service = new GameAbandonmentService(
                Duration.ofSeconds(30), scheduler);
        GameInstance game = RoutingTestFixtures.runningPublicGame();
        AtomicInteger population = new AtomicInteger();
        AtomicInteger abandons = new AtomicInteger();
        service.update(game, population::get, abandons::incrementAndGet);

        population.set(1);
        assertFalse(service.update(
                game, population::get, abandons::incrementAndGet));
        assertEquals(0, game.tasks().activeTaskCount());
        scheduler.tasks.getFirst().run();

        assertEquals(0, abandons.get());
        assertFalse(service.pending(game.id()));
        assertEquals(GameLifecycleState.RUNNING, game.lifecycle());
    }

    private static final class ManualScheduler
            implements GameAbandonmentService.Scheduler {
        private final List<Duration> delays = new ArrayList<>();
        private final List<ManualTask> tasks = new ArrayList<>();

        @Override
        public GameTaskScope.CancellableTask schedule(
                Duration delay,
                Runnable action
        ) {
            delays.add(delay);
            ManualTask task = new ManualTask(action);
            tasks.add(task);
            return task;
        }
    }

    private static final class ManualTask
            implements GameTaskScope.CancellableTask {
        private final Runnable action;
        private boolean cancelled;

        private ManualTask(Runnable action) {
            this.action = action;
        }

        private void run() {
            if (!cancelled) {
                action.run();
            }
        }

        @Override
        public void cancel() {
            cancelled = true;
        }

        @Override
        public boolean isCancelled() {
            return cancelled;
        }
    }
}
