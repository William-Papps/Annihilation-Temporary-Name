package me.jadehypixel.annihilation.combat;

import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CombatTagTrackerTest {
    @Test
    void storesAnAbsoluteExpiryAndNeverShortensIt() {
        MutableClock clock = new MutableClock();
        CombatTagTracker tags = new CombatTagTracker(clock);
        UUID player = UUID.randomUUID();

        tags.tag(player, Duration.ofSeconds(5));
        clock.advance(Duration.ofSeconds(2));
        tags.tag(player, Duration.ofSeconds(1));
        clock.advance(Duration.ofSeconds(2));

        assertTrue(tags.isTagged(player));
        clock.advance(Duration.ofSeconds(2));
        assertFalse(tags.isTagged(player));
    }

    @Test
    void clearRemovesAStillActiveTag() {
        CombatTagTracker tags = new CombatTagTracker();
        UUID player = UUID.randomUUID();
        tags.tag(player, Duration.ofMinutes(1));

        tags.clear(player);

        assertFalse(tags.isTagged(player));
    }

    private static final class MutableClock extends Clock {
        private Instant now = Instant.parse("2026-07-30T00:00:00Z");

        void advance(Duration duration) {
            now = now.plus(duration);
        }

        @Override
        public ZoneOffset getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(java.time.ZoneId zone) {
            return this;
        }

        @Override
        public Instant instant() {
            return now;
        }
    }
}
