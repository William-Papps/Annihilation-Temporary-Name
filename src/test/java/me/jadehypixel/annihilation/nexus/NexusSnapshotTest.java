package me.jadehypixel.annihilation.nexus;

import me.jadehypixel.annihilation.team.TeamId;
import org.bukkit.Location;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.world.WorldMock;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class NexusSnapshotTest {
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
    void snapshotsDefensivelyCopyLocations() {
        Location nexus = new Location(world, 1.0D, 2.0D, 3.0D);
        NexusSnapshot snapshot = new NexusSnapshot(
                TeamId.RED, nexus, new Location(world, 4.0D, 5.0D, 6.0D), 42, 75);

        nexus.setX(99.0D);
        Location returned = snapshot.nexusLocation();
        returned.setX(88.0D);

        assertEquals(1.0D, snapshot.nexusLocation().getX());
        assertNotEquals(returned, snapshot.nexusLocation());
    }

    @Test
    void rejectsInvalidHealthAndWorldState() {
        WorldMock other = MockBukkit.getMock().addSimpleWorld("other");
        Location nexus = new Location(world, 0.0D, 64.0D, 0.0D);

        assertThrows(IllegalArgumentException.class, () -> new NexusSnapshot(
                TeamId.RED, nexus, new Location(other, 0.0D, 64.0D, 0.0D), 75, 75));
        assertThrows(IllegalArgumentException.class, () -> new NexusSnapshot(
                TeamId.RED, nexus, nexus, -1, 75));
        assertThrows(IllegalArgumentException.class, () -> new NexusSnapshot(
                TeamId.RED, nexus, nexus, 0, 0));
    }
}
