package me.jadehypixel.annihilation.game;

import me.jadehypixel.annihilation.classes.cooldown.MonotonicClock;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class FreshSpawnServiceTest {
    @Test
    void spawnIsFreshOnlyInsideTheRequestedWindow() {
        FakeClock clock = new FakeClock();
        FreshSpawnService service = new FreshSpawnService(clock);
        UUID playerId = UUID.randomUUID();
        service.recordSpawn(playerId);

        assertTrue(service.isFresh(playerId, Duration.ofSeconds(30)));
        clock.advance(Duration.ofSeconds(29));
        assertTrue(service.isFresh(playerId, Duration.ofSeconds(30)));
        clock.advance(Duration.ofSeconds(1));
        assertFalse(service.isFresh(playerId, Duration.ofSeconds(30)));
    }

    @Test
    void zeroWindowAndUnknownPlayersAreNotFresh() {
        FreshSpawnService service = new FreshSpawnService();
        UUID playerId = UUID.randomUUID();
        service.recordSpawn(playerId);

        assertFalse(service.isFresh(playerId, Duration.ZERO));
        assertFalse(service.isFresh(UUID.randomUUID(), Duration.ofSeconds(30)));
    }

    @Test
    void explicitClearEndsProtection() {
        FreshSpawnService service = new FreshSpawnService();
        UUID playerId = UUID.randomUUID();
        service.recordSpawn(playerId);

        assertTrue(service.clear(playerId));
        assertFalse(service.isFresh(playerId, Duration.ofSeconds(30)));
        assertFalse(service.clear(playerId));
    }

    private static final class FakeClock implements MonotonicClock {
        private long now;

        @Override
        public long nanoTime() {
            return now;
        }

        private void advance(Duration duration) {
            now += duration.toNanos();
        }
    }
}
