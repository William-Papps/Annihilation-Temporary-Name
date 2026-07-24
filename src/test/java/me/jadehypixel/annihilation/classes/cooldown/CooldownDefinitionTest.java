package me.jadehypixel.annihilation.classes.cooldown;

import me.jadehypixel.annihilation.classes.OfficialClassIds;
import org.junit.jupiter.api.Test;

import java.time.Duration;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class CooldownDefinitionTest {
    @Test
    void keepsStartSemanticsSeparateFromScope() {
        CooldownDefinition leap = new CooldownDefinition(
                OfficialClassIds.ASSASSIN,
                "Leap",
                Duration.ofSeconds(40),
                CooldownStart.ON_ACTIVATION
        );

        CooldownKey key = leap.key(CooldownScope.PLAYER, "player-a");

        assertEquals("leap", key.abilityId());
        assertEquals(CooldownScope.PLAYER, key.scope());
        assertEquals(CooldownStart.ON_ACTIVATION, leap.start());
    }

    @Test
    void rejectsNegativeDurationsAndInvalidAbilityIds() {
        assertThrows(IllegalArgumentException.class, () -> new CooldownDefinition(
                OfficialClassIds.ASSASSIN,
                "bad ability",
                Duration.ofSeconds(1),
                CooldownStart.ON_SUCCESS));
        assertThrows(IllegalArgumentException.class, () -> new CooldownDefinition(
                OfficialClassIds.ASSASSIN,
                "leap",
                Duration.ofSeconds(-1),
                CooldownStart.ON_SUCCESS));
    }
}
