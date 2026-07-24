package me.jadehypixel.annihilation.classes.impl.enchanter;

import org.bukkit.Location;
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

class EnchanterRulesTest {
    private ServerMock server;
    private WorldMock world;

    @BeforeEach
    void setUp() {
        server = MockBukkit.mock();
        world = server.addSimpleWorld("world");
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    @Test
    void auraUsesAnInclusiveSphericalBoundaryAndSameWorld() {
        Location source = new Location(world, 0.0D, 64.0D, 0.0D);

        assertTrue(EnchanterRules.isWithinAura(
                source, new Location(world, 6.0D, 64.0D, 8.0D), 10.0D));
        assertFalse(EnchanterRules.isWithinAura(
                source, new Location(world, 6.1D, 64.0D, 8.0D), 10.0D));
        assertFalse(EnchanterRules.isWithinAura(
                source,
                new Location(server.addSimpleWorld("other"), 0.0D, 64.0D, 0.0D),
                10.0D));
    }

    @Test
    void shieldProtectsOnlyDamageThatWouldPassTheSevenHpFloor() {
        EnchanterRules.ShieldResult crossing = EnchanterRules.shield(
                10.0D, 5.0D, 5, 7.0D, 1.0D, 30);
        assertEquals(3.0D, crossing.finalDamage(), 0.000_001D);
        assertEquals(2.0D, crossing.protectedDamage(), 0.000_001D);
        assertEquals(2, crossing.consumedLevels());

        EnchanterRules.ShieldResult above = EnchanterRules.shield(
                10.0D, 3.0D, 5, 7.0D, 1.0D, 30);
        assertEquals(3.0D, above.finalDamage(), 0.000_001D);
        assertEquals(0, above.consumedLevels());
    }

    @Test
    void shieldUsesWholeLevelsAndHonorsThePerDamageCap() {
        EnchanterRules.ShieldResult fractional = EnchanterRules.shield(
                7.0D, 0.25D, 5, 7.0D, 1.0D, 30);
        assertEquals(0.0D, fractional.finalDamage(), 0.000_001D);
        assertEquals(1, fractional.consumedLevels());

        EnchanterRules.ShieldResult capped = EnchanterRules.shield(
                7.0D, 50.0D, 100, 7.0D, 1.0D, 30);
        assertEquals(20.0D, capped.finalDamage(), 0.000_001D);
        assertEquals(30, capped.consumedLevels());
    }

    @Test
    void rejectsInvalidInputs() {
        assertThrows(IllegalArgumentException.class, () -> EnchanterRules.shield(
                7.0D, -1.0D, 1, 7.0D, 1.0D, 30));
        assertThrows(IllegalArgumentException.class, () -> EnchanterRules.isWithinAura(
                new Location(world, 0.0D, 0.0D, 0.0D),
                new Location(world, 0.0D, 0.0D, 0.0D),
                -1.0D));
    }
}
