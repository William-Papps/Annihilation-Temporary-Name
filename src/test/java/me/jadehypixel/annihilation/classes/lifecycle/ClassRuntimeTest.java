package me.jadehypixel.annihilation.classes.lifecycle;

import org.junit.jupiter.api.Test;

import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ClassRuntimeTest {
    @Test
    void lifetimesSurviveOnlyTheirDeclaredBoundaries() {
        ClassRuntime runtime = new ClassRuntime(UUID.randomUUID());
        AtomicInteger cleaned = new AtomicInteger();
        runtime.track(ResourceLifetime.LIFE, cleaned::incrementAndGet);
        runtime.track(ResourceLifetime.ACTIVE_CLASS, cleaned::incrementAndGet);
        runtime.track(ResourceLifetime.ROUND, cleaned::incrementAndGet);
        runtime.track(ResourceLifetime.MANUAL, cleaned::incrementAndGet);

        assertEquals(2, runtime.cleanup(UnequipReason.DEATH));
        assertEquals(2, cleaned.get());
        assertEquals(2, runtime.activeResourceCount());

        runtime.track(ResourceLifetime.ACTIVE_CLASS, cleaned::incrementAndGet);

        assertEquals(1, runtime.cleanup(UnequipReason.CLASS_CHANGE));
        assertEquals(3, cleaned.get());
        assertEquals(2, runtime.activeResourceCount());

        assertEquals(1, runtime.cleanup(UnequipReason.ROUND_END));
        assertEquals(4, cleaned.get());
        assertEquals(1, runtime.activeResourceCount());

        assertEquals(1, runtime.cleanup(UnequipReason.PLUGIN_DISABLE));
        assertEquals(5, cleaned.get());
        assertEquals(0, runtime.activeResourceCount());
    }

    @Test
    void individualCleanupIsIdempotent() {
        ClassRuntime runtime = new ClassRuntime(UUID.randomUUID());
        AtomicInteger calls = new AtomicInteger();
        RuntimeResource resource = runtime.track(ResourceLifetime.LIFE, calls::incrementAndGet);

        resource.close();
        resource.close();

        assertTrue(resource.isClosed());
        assertEquals(1, calls.get());
        assertEquals(0, runtime.activeResourceCount());
    }

    @Test
    void cleanupContinuesAfterOneResourceFails() {
        ClassRuntime runtime = new ClassRuntime(UUID.randomUUID());
        AtomicInteger successfulCleanup = new AtomicInteger();
        RuntimeResource failing = runtime.track(ResourceLifetime.LIFE, () -> {
            throw new IllegalStateException("expected");
        });
        RuntimeResource successful = runtime.track(ResourceLifetime.LIFE, successfulCleanup::incrementAndGet);

        assertThrows(IllegalStateException.class, () -> runtime.cleanup(UnequipReason.DEATH));

        assertTrue(failing.isClosed());
        assertTrue(successful.isClosed());
        assertEquals(1, successfulCleanup.get());
        assertEquals(0, runtime.activeResourceCount());
    }

    @Test
    void manualResourceDoesNotExpireOnDisconnect() {
        ClassRuntime runtime = new ClassRuntime(UUID.randomUUID());
        RuntimeResource resource = runtime.track(ResourceLifetime.MANUAL, () -> { });

        assertEquals(0, runtime.cleanup(UnequipReason.DISCONNECT));
        assertFalse(resource.isClosed());
    }
}
