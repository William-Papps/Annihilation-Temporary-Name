package me.jadehypixel.annihilation.classes.impl.riftwalker;

import me.jadehypixel.annihilation.nexus.NexusSnapshot;
import me.jadehypixel.annihilation.team.TeamId;
import org.bukkit.Location;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.world.WorldMock;

import java.time.Duration;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RiftWalkerRulesTest {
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
    void riftBoundaryUsesThreeDimensionalDistanceAndWorldIdentity() {
        Location origin = new Location(world, 0.0D, 64.0D, 0.0D);

        assertTrue(RiftWalkerRules.isInsideRift(
                origin, new Location(world, 3.0D, 64.0D, 0.0D), 3.0D));
        assertFalse(RiftWalkerRules.isInsideRift(
                origin, new Location(world, 0.0D, 67.01D, 0.0D), 3.0D));
        assertFalse(RiftWalkerRules.isInsideRift(
                origin,
                new Location(server.addSimpleWorld("other"), 0.0D, 64.0D, 0.0D),
                3.0D));
    }

    @Test
    void nexusRestrictionIsHorizontalAcrossEveryTeam() {
        NexusSnapshot red = snapshot(TeamId.RED, 10.0D, 6.0D, 10.0D);
        NexusSnapshot blue = snapshot(TeamId.BLUE, 100.0D, 6.0D, 100.0D);

        assertTrue(RiftWalkerRules.isNearAnyNexus(
                new Location(world, 22.0D, 100.0D, 10.0D), List.of(red, blue), 12.0D));
        assertFalse(RiftWalkerRules.isNearAnyNexus(
                new Location(world, 22.01D, 6.0D, 10.0D), List.of(red, blue), 12.0D));
    }

    @Test
    void cooldownScalesByEverySuccessfullyTransportedPlayer() {
        assertEquals(Duration.ofSeconds(30),
                RiftWalkerRules.cooldown(Duration.ofSeconds(30), 1));
        assertEquals(Duration.ofSeconds(120),
                RiftWalkerRules.cooldown(Duration.ofSeconds(30), 4));
    }

    private NexusSnapshot snapshot(TeamId team, double x, double y, double z) {
        return new NexusSnapshot(
                team,
                new Location(world, x, y, z),
                new Location(world, x + 2.0D, 20.0D, z + 2.0D),
                75,
                75);
    }
}
