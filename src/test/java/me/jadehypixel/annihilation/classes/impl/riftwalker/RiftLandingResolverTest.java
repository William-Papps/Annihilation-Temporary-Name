package me.jadehypixel.annihilation.classes.impl.riftwalker;

import me.jadehypixel.annihilation.nexus.NexusSnapshot;
import me.jadehypixel.annihilation.team.TeamId;
import org.bukkit.Location;
import org.bukkit.Material;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.world.WorldMock;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RiftLandingResolverTest {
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
    void projectsEnemyLandFromNexusThroughTheConfiguredBasePoint() {
        NexusSnapshot snapshot = snapshot();

        Location projected = RiftLandingResolver.projectedEnemyLand(snapshot, 10.0D);

        assertEquals(10.0D, projected.getX(), 0.000_001D);
        assertEquals(64.0D, projected.getY(), 0.000_001D);
        assertEquals(0.0D, projected.getZ(), 0.000_001D);
    }

    @Test
    void findsAStableTwoBlockLandingNearTheProjectedGround() {
        world.getBlockAt(10, 63, 0).setType(Material.STONE, false);

        Location landing = RiftLandingResolver.paper()
                .enemyLand(snapshot(), 10.0D, 0, 0)
                .orElseThrow();

        assertEquals(10.5D, landing.getX(), 0.000_001D);
        assertEquals(64.0D, landing.getY(), 0.000_001D);
        assertEquals(0.5D, landing.getZ(), 0.000_001D);
        assertTrue(landing.getBlock().getType().isAir());
    }

    @Test
    void prefersTheMapAuthoredEnemyLanding() {
        world.getBlockAt(20, 69, 30).setType(Material.STONE, false);
        NexusSnapshot snapshot = new NexusSnapshot(
                TeamId.BLUE,
                new Location(world, 0.0D, 6.0D, 0.0D),
                new Location(world, 2.0D, 64.0D, 0.0D),
                new Location(world, 20.5D, 70.0D, 30.5D),
                75,
                75);

        Location landing = RiftLandingResolver.paper()
                .enemyLand(snapshot, 10.0D, 0, 0)
                .orElseThrow();

        assertEquals(20.5D, landing.getX(), 0.000_001D);
        assertEquals(70.0D, landing.getY(), 0.000_001D);
        assertEquals(30.5D, landing.getZ(), 0.000_001D);
    }

    private NexusSnapshot snapshot() {
        return new NexusSnapshot(
                TeamId.BLUE,
                new Location(world, 0.0D, 6.0D, 0.0D),
                new Location(world, 2.0D, 64.0D, 0.0D),
                75,
                75);
    }
}
