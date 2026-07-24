package me.jadehypixel.annihilation.classes.impl.wizard;

import org.bukkit.Location;
import org.bukkit.util.Vector;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.world.WorldMock;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class WizardRulesTest {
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
    void currentRadiusIsAnExactThreeDimensionalBoundary() {
        Location impact = new Location(world, 0.0D, 64.0D, 0.0D);

        assertTrue(WizardRules.isInsideRadius(
                impact, new Location(world, 1.0D, 64.0D, 0.0D), 1.0D));
        assertFalse(WizardRules.isInsideRadius(
                impact, new Location(world, 1.01D, 64.0D, 0.0D), 1.0D));
        assertFalse(WizardRules.isInsideRadius(
                impact, new Location(world, 0.8D, 64.8D, 0.0D), 1.0D));
    }

    @Test
    void whirlwindExcludesAlliesAndMovementImmuneEnemies() {
        assertTrue(WizardRules.targetsEnemy(WizardSpell.INFERNO, true, true));
        assertTrue(WizardRules.targetsEnemy(WizardSpell.WHIRLWIND, true, false));
        assertFalse(WizardRules.targetsEnemy(WizardSpell.WHIRLWIND, true, true));
        assertFalse(WizardRules.targetsEnemy(WizardSpell.WHIRLWIND, false, false));
    }

    @Test
    void whirlwindMovesHorizontallyAwayAndAlwaysAddsPublishedLaunchAxis() {
        Vector velocity = WizardRules.whirlwindVelocity(
                new Vector(0.0D, 64.0D, 0.0D),
                new Vector(3.0D, 65.0D, 4.0D),
                1.25D,
                0.75D);

        assertEquals(0.75D, velocity.getX(), 1.0E-9D);
        assertEquals(0.75D, velocity.getY(), 1.0E-9D);
        assertEquals(1.0D, velocity.getZ(), 1.0E-9D);
        assertEquals(new Vector(0.0D, 0.75D, 0.0D), WizardRules.whirlwindVelocity(
                new Vector(1.0D, 2.0D, 1.0D),
                new Vector(1.0D, 2.0D, 1.0D),
                1.25D,
                0.75D));
    }
}
