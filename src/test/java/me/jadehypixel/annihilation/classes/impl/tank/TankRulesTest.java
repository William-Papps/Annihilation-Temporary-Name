package me.jadehypixel.annihilation.classes.impl.tank;

import me.jadehypixel.annihilation.classes.OfficialClassIds;
import me.jadehypixel.annihilation.classes.config.ClassConfig;
import org.bukkit.event.entity.EntityDamageEvent;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TankRulesTest {
    private final TankSettings settings = TankSettings.from(
            new ClassConfig(OfficialClassIds.TANK, ignored -> null));

    @Test
    void onlyLandingAndFatalServerDamageBypassTheStance() {
        assertTrue(TankRules.bypassesDefensiveStance(
                EntityDamageEvent.DamageCause.FALL));
        assertTrue(TankRules.bypassesDefensiveStance(
                EntityDamageEvent.DamageCause.VOID));
        assertTrue(TankRules.bypassesDefensiveStance(
                EntityDamageEvent.DamageCause.KILL));
        assertTrue(TankRules.bypassesDefensiveStance(
                EntityDamageEvent.DamageCause.WORLD_BORDER));
        assertFalse(TankRules.bypassesDefensiveStance(
                EntityDamageEvent.DamageCause.ENTITY_ATTACK));
        assertFalse(TankRules.bypassesDefensiveStance(
                EntityDamageEvent.DamageCause.LAVA));
    }

    @Test
    void staminaUsesIncomingDamageWithOnePointMinimumAndGradualRecovery() {
        assertEquals(1.0D, TankRules.staminaDrain(0.0D, settings));
        assertEquals(7.5D, TankRules.staminaDrain(7.5D, settings));
        assertEquals(0.05D, TankRules.recoverStamina(0.0D, settings), 0.000_001D);
        assertEquals(30.0D, TankRules.recoverStamina(30.0D, settings));
    }
}
