package me.jadehypixel.annihilation.game.rejoin;

import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import me.jadehypixel.annihilation.map.GameMapDefinition;
import me.jadehypixel.annihilation.map.MapBlockPosition;
import me.jadehypixel.annihilation.map.MapPoint;
import me.jadehypixel.annihilation.map.MapRegion;
import me.jadehypixel.annihilation.map.TeamMapDefinition;
import me.jadehypixel.annihilation.team.TeamId;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RejoinLocationResolverTest {
    private ServerMock server;
    private World world;
    private GameMapDefinition map;
    private Location fallback;
    private final RejoinLocationResolver resolver =
            new RejoinLocationResolver(location ->
                    location.getBlockY() == 65);

    @BeforeEach
    void setUp() {
        server = MockBukkit.mock();
        world = server.addSimpleWorld("runtime_arena");
        world.getBlockAt(2, 64, 2).setType(Material.STONE);
        world.getBlockAt(-5, 64, 0).setType(Material.STONE);
        fallback = new Location(world, -4.5D, 65.0D, 0.5D);
        TeamMapDefinition red = new TeamMapDefinition(
                TeamId.RED,
                new MapPoint(-4.5D, 65.0D, 0.5D),
                new MapBlockPosition(-5, 60, 0),
                List.of(MapRegion.verticalColumn(-8, -2, -3, 3)));
        TeamMapDefinition blue = new TeamMapDefinition(
                TeamId.BLUE,
                new MapPoint(4.5D, 65.0D, 0.5D),
                new MapBlockPosition(5, 60, 0),
                List.of(MapRegion.verticalColumn(2, 8, -3, 3)));
        map = new GameMapDefinition(
                "test",
                "Test",
                world.getName(),
                new MapPoint(0.5D, 65.0D, 0.5D),
                List.of(MapRegion.verticalColumn(-10, 10, -10, 10)),
                120,
                List.of(red, blue),
                List.of());
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    @Test
    void retainsAValidSavedStandAndViewDirection() {
        RejoinLocationResolver.Resolution result = resolver.resolve(
                map,
                world,
                new PlayerStateSnapshot.SavedLocation(
                        world.getName(),
                        2.5D,
                        65.0D,
                        2.5D,
                        37.0F,
                        -12.0F),
                fallback);

        assertFalse(result.usedFallback());
        assertEquals(2.5D, result.location().getX());
        assertEquals(37.0F, result.location().getYaw());
        assertEquals(-12.0F, result.location().getPitch());
    }

    @Test
    void unsafeOrForeignSavedLocationsUseTeamSpawn() {
        RejoinLocationResolver.Resolution unsafe = resolver.resolve(
                map,
                world,
                new PlayerStateSnapshot.SavedLocation(
                        world.getName(),
                        9.5D,
                        90.0D,
                        9.5D,
                        0.0F,
                        0.0F),
                fallback);
        RejoinLocationResolver.Resolution foreign = resolver.resolve(
                map,
                world,
                new PlayerStateSnapshot.SavedLocation(
                        "deleted_world",
                        2.5D,
                        65.0D,
                        2.5D,
                        0.0F,
                        0.0F),
                fallback);

        assertTrue(unsafe.usedFallback());
        assertTrue(foreign.usedFallback());
        assertEquals(fallback, unsafe.location());
        assertEquals(fallback, foreign.location());
    }
}
