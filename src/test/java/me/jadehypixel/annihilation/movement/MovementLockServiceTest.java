package me.jadehypixel.annihilation.movement;

import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MovementLockServiceTest {
    @Test
    void overlappingLocksReleaseIndependently() {
        MovementLockService service = new MovementLockService();
        UUID playerId = UUID.randomUUID();
        MovementLockService.Registration first = service.lock(playerId);
        MovementLockService.Registration second = service.lock(playerId);

        first.close();
        assertTrue(service.isLocked(playerId));

        second.close();
        assertFalse(service.isLocked(playerId));
        second.close();
    }

    @Test
    void clearClosesRegistrationsAndAllowsNewLocks() {
        MovementLockService service = new MovementLockService();
        UUID playerId = UUID.randomUUID();
        MovementLockService.Registration old = service.lock(playerId);

        service.clear();

        assertTrue(old.isClosed());
        assertFalse(service.isLocked(playerId));
        MovementLockService.Registration current = service.lock(playerId);
        old.close();
        assertTrue(service.isLocked(playerId));
        current.close();
        assertFalse(service.isLocked(playerId));
    }
}
