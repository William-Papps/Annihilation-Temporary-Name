package me.jadehypixel.annihilation.movement;

import me.jadehypixel.annihilation.classes.scheduler.ClassScheduler;
import me.jadehypixel.annihilation.classes.scheduler.ScheduledTask;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TimedFallDamageImmunityTrackerTest {
    @Test
    void refreshingAPlayerInvalidatesTheOldExpiryWithoutLeakingImmunity() {
        FallDamageImmunityService immunities = new FallDamageImmunityService();
        RecordingScheduler scheduler = new RecordingScheduler();
        TimedFallDamageImmunityTracker tracker =
                new TimedFallDamageImmunityTracker(immunities, scheduler);
        UUID playerId = UUID.randomUUID();

        tracker.grant(playerId, 100L);
        RecordingTask firstExpiry = scheduler.tasks.getFirst();
        tracker.grant(playerId, 200L);

        assertTrue(firstExpiry.isCancelled());
        assertTrue(immunities.isImmune(playerId));
        firstExpiry.runEvenIfCancelled();
        assertTrue(immunities.isImmune(playerId));

        scheduler.tasks.getLast().run();
        assertFalse(immunities.isImmune(playerId));
        assertFalse(tracker.isTracked(playerId));
    }

    @Test
    void zeroTicksRevokesAndClearReleasesEveryTrackedGrant() {
        FallDamageImmunityService immunities = new FallDamageImmunityService();
        RecordingScheduler scheduler = new RecordingScheduler();
        TimedFallDamageImmunityTracker tracker =
                new TimedFallDamageImmunityTracker(immunities, scheduler);
        UUID first = UUID.randomUUID();
        UUID second = UUID.randomUUID();

        tracker.grant(first, 20L);
        tracker.grant(first, 0L);
        assertFalse(immunities.isImmune(first));

        tracker.grant(first, 20L);
        tracker.grant(second, 20L);
        tracker.clear();
        assertFalse(immunities.isImmune(first));
        assertFalse(immunities.isImmune(second));
        assertThrows(IllegalArgumentException.class, () -> tracker.grant(first, -1L));
    }

    private static final class RecordingScheduler implements ClassScheduler {
        private final List<RecordingTask> tasks = new ArrayList<>();

        @Override
        public ScheduledTask runLater(long delayTicks, Runnable action) {
            RecordingTask task = new RecordingTask(action);
            tasks.add(task);
            return task;
        }

        @Override
        public ScheduledTask runRepeating(long delayTicks, long periodTicks, Runnable action) {
            throw new UnsupportedOperationException("Repeating tasks are not used by this tracker");
        }
    }

    private static final class RecordingTask implements ScheduledTask {
        private final Runnable action;
        private boolean cancelled;

        private RecordingTask(Runnable action) {
            this.action = action;
        }

        private void run() {
            if (!cancelled) {
                action.run();
            }
        }

        private void runEvenIfCancelled() {
            action.run();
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
