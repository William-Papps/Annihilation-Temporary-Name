package me.jadehypixel.annihilation.boss;

import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;

class BossDamageTrackerTest {
    @Test
    void clampsOverkillToRemainingHealth() {
        MutableClock clock = new MutableClock();
        BossDamageTracker tracker = new BossDamageTracker(clock);
        UUID encounter = UUID.randomUUID();
        UUID player = UUID.randomUUID();
        tracker.begin(encounter);

        assertEquals(4.0D, tracker.credit(encounter, player, 20.0D, 4.0D));
        assertEquals(4.0D, tracker.snapshots().get(player).totalDamage());
        assertEquals(1, tracker.snapshots().get(player).hits());
    }

    @Test
    void ignoresDamageFromAnotherEncounter() {
        BossDamageTracker tracker = new BossDamageTracker();
        tracker.begin(UUID.randomUUID());

        assertEquals(0.0D, tracker.credit(
                UUID.randomUUID(), UUID.randomUUID(), 5.0D, 20.0D));
        assertEquals(0, tracker.snapshots().size());
    }

    @Test
    void tiedTotalUsesEarliestFinalContributionThenUuid() {
        MutableClock clock = new MutableClock();
        BossDamageTracker tracker = new BossDamageTracker(clock);
        UUID encounter = UUID.randomUUID();
        UUID early = UUID.fromString("00000000-0000-0000-0000-000000000002");
        UUID late = UUID.fromString("00000000-0000-0000-0000-000000000001");
        tracker.begin(encounter);

        tracker.credit(encounter, early, 5.0D, 100.0D);
        clock.advanceMillis(10);
        tracker.credit(encounter, late, 5.0D, 100.0D);

        assertEquals(early, tracker.winner().orElseThrow());
    }

    private static final class MutableClock extends Clock {
        private Instant now = Instant.parse("2026-01-01T00:00:00Z");

        void advanceMillis(long millis) {
            now = now.plusMillis(millis);
        }

        @Override
        public ZoneId getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(ZoneId zone) {
            return this;
        }

        @Override
        public Instant instant() {
            return now;
        }
    }
}
