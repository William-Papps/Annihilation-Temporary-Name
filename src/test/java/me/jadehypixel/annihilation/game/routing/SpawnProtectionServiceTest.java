package me.jadehypixel.annihilation.game.routing;

import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicLong;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SpawnProtectionServiceTest {
    @Test
    void expiresAndCanBeRevokedWhenAPlayerAttacksOrLeavesSpawn() {
        AtomicLong clock = new AtomicLong(1_000L);
        SpawnProtectionService protection =
                new SpawnProtectionService(clock::get);
        UUID playerId = UUID.randomUUID();

        protection.grant(playerId, Duration.ofSeconds(5));
        assertTrue(protection.protectedNow(playerId));

        clock.set(5_999L);
        assertTrue(protection.protectedNow(playerId));
        clock.set(6_000L);
        assertFalse(protection.protectedNow(playerId));

        protection.grant(playerId, Duration.ofSeconds(5));
        assertTrue(protection.revoke(playerId));
        assertFalse(protection.protectedNow(playerId));
    }
}
