package me.jadehypixel.annihilation.classes.impl.vampire;

import me.jadehypixel.annihilation.classes.OfficialClassIds;
import me.jadehypixel.annihilation.classes.config.ClassConfig;
import org.bukkit.Location;
import org.bukkit.event.entity.EntityDamageEvent;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.world.WorldMock;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class VampireRulesTest {
    private WorldMock world;

    @BeforeEach
    void setUp() {
        ServerMock server = MockBukkit.mock();
        world = server.addSimpleWorld("world");
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    @Test
    void recognizesOnlyDirectMeleeAndSelectsWorldCycleChance() {
        VampireSettings settings = VampireSettings.from(
                new ClassConfig(OfficialClassIds.VAMPIRE, ignored -> null));

        assertTrue(VampireRules.isDirectMelee(EntityDamageEvent.DamageCause.ENTITY_ATTACK));
        assertTrue(VampireRules.isDirectMelee(EntityDamageEvent.DamageCause.ENTITY_SWEEP_ATTACK));
        assertFalse(VampireRules.isDirectMelee(EntityDamageEvent.DamageCause.PROJECTILE));
        assertEquals(0.15D, VampireRules.drainChance(true, settings));
        assertEquals(0.30D, VampireRules.drainChance(false, settings));
    }

    @Test
    void bloodSenseUsesAHorizontalCylinderWithIndependentVerticalRange() {
        Location origin = new Location(world, 0.0D, 64.0D, 0.0D);

        assertTrue(VampireRules.withinBloodSense(
                origin, new Location(world, 6.0D, 72.0D, 8.0D), 10.0D, 8.0D));
        assertFalse(VampireRules.withinBloodSense(
                origin, new Location(world, 6.1D, 64.0D, 8.0D), 10.0D, 8.0D));
        assertFalse(VampireRules.withinBloodSense(
                origin, new Location(world, 0.0D, 72.1D, 0.0D), 10.0D, 8.0D));
    }

    @Test
    void rearConeTracksTheTargetsHorizontalFacing() {
        Location target = new Location(world, 0.0D, 64.0D, 0.0D, 0.0F, 70.0F);

        assertTrue(VampireRules.isBehindTarget(
                new Location(world, 0.0D, 64.0D, -5.0D), target, 60.0D));
        assertFalse(VampireRules.isBehindTarget(
                new Location(world, 0.0D, 64.0D, 5.0D), target, 60.0D));
        assertFalse(VampireRules.isBehindTarget(target.clone(), target, 60.0D));
        assertThrows(IllegalArgumentException.class,
                () -> VampireRules.isBehindTarget(target, target, 181.0D));
    }
}
