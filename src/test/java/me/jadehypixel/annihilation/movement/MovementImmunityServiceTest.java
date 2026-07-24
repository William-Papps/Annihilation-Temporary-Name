package me.jadehypixel.annihilation.movement;

import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MovementImmunityServiceTest {
    @Test
    void overlappingGrantsRemainUntilEveryRegistrationCloses() {
        MovementImmunityService service = new MovementImmunityService();
        UUID playerId = UUID.randomUUID();
        var first = service.grant(playerId);
        var second = service.grant(playerId);

        first.close();
        first.close();
        assertTrue(service.isImmune(playerId));

        second.close();
        assertFalse(service.isImmune(playerId));
    }

    @Test
    void clearRevokesEveryGrant() {
        MovementImmunityService service = new MovementImmunityService();
        UUID playerId = UUID.randomUUID();
        var oldGrant = service.grant(playerId);

        service.clear();

        assertFalse(service.isImmune(playerId));

        var newGrant = service.grant(playerId);
        oldGrant.close();
        assertTrue(service.isImmune(playerId));
        newGrant.close();
        assertFalse(service.isImmune(playerId));
    }
}
