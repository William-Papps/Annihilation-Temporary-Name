package me.jadehypixel.annihilation.classes.impl.defender;

import me.jadehypixel.annihilation.nexus.NexusSnapshot;
import me.jadehypixel.annihilation.team.TeamId;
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

class DefenderRulesTest {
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
    void usesAnInclusiveSphericalFiftyBlockBoundary() {
        NexusSnapshot nexus = snapshot(75);

        assertTrue(DefenderRules.isWithinNexusRadius(
                new Location(world, 30.0D, 64.0D, 40.0D), nexus, 50.0D));
        assertFalse(DefenderRules.isWithinNexusRadius(
                new Location(world, 30.1D, 64.0D, 40.0D), nexus, 50.0D));
        assertFalse(DefenderRules.isWithinNexusRadius(
                new Location(server.addSimpleWorld("other"), 0.0D, 64.0D, 0.0D),
                nexus,
                50.0D));
    }

    @Test
    void roundsTenPercentOfMissingNexusHealthUpToWholePlayerHp() {
        assertEquals(0.0D, DefenderRules.maximumHealthBonus(snapshot(75), 0.10D));
        assertEquals(1.0D, DefenderRules.maximumHealthBonus(snapshot(74), 0.10D));
        assertEquals(1.0D, DefenderRules.maximumHealthBonus(snapshot(65), 0.10D));
        assertEquals(2.0D, DefenderRules.maximumHealthBonus(snapshot(64), 0.10D));
        assertEquals(6.0D, DefenderRules.maximumHealthBonus(snapshot(23), 0.10D));
        assertEquals(0.0D, DefenderRules.maximumHealthBonus(snapshot(80), 0.10D));
    }

    @Test
    void rejectsInvalidRuleInputs() {
        assertThrows(IllegalArgumentException.class, () -> DefenderRules.isWithinNexusRadius(
                new Location(world, 0.0D, 64.0D, 0.0D), snapshot(75), -1.0D));
        assertThrows(IllegalArgumentException.class,
                () -> DefenderRules.maximumHealthBonus(snapshot(75), -0.1D));
    }

    private NexusSnapshot snapshot(int health) {
        Location nexus = new Location(world, 0.0D, 64.0D, 0.0D);
        return new NexusSnapshot(TeamId.RED, nexus, nexus, health, 75);
    }
}
