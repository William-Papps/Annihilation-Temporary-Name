package dev.annihilation.anticheat.common.integration;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.annihilation.anticheat.api.ActionLifetime;
import dev.annihilation.anticheat.api.ActionSource;
import dev.annihilation.anticheat.api.ActionStatus;
import dev.annihilation.anticheat.api.MotionVector;
import dev.annihilation.anticheat.api.PlayerKey;
import dev.annihilation.anticheat.api.TrustedActionHandle;
import dev.annihilation.anticheat.api.VelocityRequest;
import java.time.Duration;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicLong;
import org.junit.jupiter.api.Test;

class TrustedActionRegistryTest {
    @Test
    void typedActionAppliesAndExpiresWithoutAStickyExemption() {
        AtomicLong clock = new AtomicLong(1L);
        AtomicLong ticks = new AtomicLong(20L);
        TrustedActionRegistry registry = new TrustedActionRegistry(clock::get, ticks::get);
        PlayerKey player = new PlayerKey(UUID.fromString("00000000-0000-0000-0000-000000000001"));
        VelocityRequest request = new VelocityRequest(player,
                new ActionSource("AnnihilationPlugin", "acrobat.double_jump", "match-1"),
                new ActionLifetime(Duration.ofMillis(100)), new MotionVector(1.0D, 1.0D, 0.0D), false);
        TrustedActionHandle handle = registry.register(request);
        assertEquals(20L, handle.startTick());
        assertEquals(22L, handle.expiryTick());
        assertEquals(handle.id(), registry.activeViews(player).getFirst().id());
        assertTrue(handle.markApplied());
        assertEquals(1, registry.active(player).size());
        clock.addAndGet(Duration.ofMillis(101).toNanos());
        assertEquals(ActionStatus.EXPIRED, handle.status());
        assertTrue(registry.active(player).isEmpty());
    }

    @Test
    void diagnosticViewAcceptsANegativeNanoTimeOrigin() {
        AtomicLong clock = new AtomicLong(-1_000_000L);
        TrustedActionRegistry registry = new TrustedActionRegistry(clock::get, () -> 50L);
        PlayerKey player = new PlayerKey(UUID.fromString("00000000-0000-0000-0000-000000000002"));
        VelocityRequest request = new VelocityRequest(player,
                new ActionSource("AnnihilationPlugin", "launch_pad", "match-2"),
                new ActionLifetime(Duration.ofMillis(50)), new MotionVector(0.0D, 1.0D, 0.0D), false);

        TrustedActionHandle handle = registry.register(request);

        assertEquals(-1_000_000L, handle.registeredAtNanos());
        assertEquals(handle.id(), registry.activeViews(player).getFirst().id());
    }
}
