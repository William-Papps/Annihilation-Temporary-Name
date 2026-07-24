package me.jadehypixel.annihilation.movement;

import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class FallDamageImmunityServiceTest {
    @Test
    void overlappingGrantsReleaseIndependently() {
        FallDamageImmunityService service = new FallDamageImmunityService();
        UUID playerId = UUID.randomUUID();
        FallDamageImmunityService.Registration first = service.grant(playerId);
        FallDamageImmunityService.Registration second = service.grant(playerId);

        first.close();
        assertTrue(service.isImmune(playerId));

        second.close();
        assertFalse(service.isImmune(playerId));
        second.close();
    }

    @Test
    void clearClosesOldRegistrationsWithoutAffectingNewOnes() {
        FallDamageImmunityService service = new FallDamageImmunityService();
        UUID playerId = UUID.randomUUID();
        FallDamageImmunityService.Registration old = service.grant(playerId);

        service.clear();

        assertTrue(old.isClosed());
        assertFalse(service.isImmune(playerId));
        FallDamageImmunityService.Registration current = service.grant(playerId);
        old.close();
        assertTrue(service.isImmune(playerId));
        current.close();
        assertFalse(service.isImmune(playerId));
    }
}
