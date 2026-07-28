package me.jadehypixel.annihilation.map.setup;

import me.jadehypixel.annihilation.team.TeamId;
import org.bukkit.Location;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.world.WorldMock;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MapDefinitionEditorTest {
    @TempDir
    Path directory;

    private WorldMock world;

    @BeforeEach
    void setUp() {
        world = MockBukkit.mock().addSimpleWorld("arena");
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    @Test
    void atomicallyWritesAndCanRestoreAnAnchor() throws Exception {
        Path map = directory.resolve("maps/test.yml");
        Files.createDirectories(map.getParent());
        String original = """
                config-version: 1
                id: test
                world:
                  name: arena
                teams:
                  red:
                    spawn: {x: 1.5, y: 64.0, z: 2.5}
                """;
        Files.writeString(map, original, StandardCharsets.UTF_8);
        MapDefinitionEditor editor = new MapDefinitionEditor(
                directory,
                Clock.fixed(Instant.parse("2026-07-27T01:02:03Z"), ZoneOffset.UTC));

        MapDefinitionEditor.EditResult edit = editor.write(
                "maps/test.yml",
                "test",
                TeamId.RED,
                MapAnchorType.SPAWN,
                new Location(world, 10.25D, 70.0D, -8.75D));

        YamlConfiguration saved = YamlConfiguration.loadConfiguration(map.toFile());
        assertEquals(10.25D, saved.getDouble("teams.red.spawn.x"));
        assertEquals(70.0D, saved.getDouble("teams.red.spawn.y"));
        assertEquals(-8.75D, saved.getDouble("teams.red.spawn.z"));
        assertTrue(Files.isRegularFile(edit.backup()));

        editor.restore(edit);

        assertEquals(original, Files.readString(map, StandardCharsets.UTF_8));
    }

    @Test
    void rejectsTraversalAndWrongWorldEdits() throws Exception {
        Path map = directory.resolve("maps/test.yml");
        Files.createDirectories(map.getParent());
        Files.writeString(map, """
                id: test
                world:
                  name: another_world
                teams:
                  red: {}
                """);
        MapDefinitionEditor editor = new MapDefinitionEditor(directory);
        Location location = new Location(world, 0.0D, 64.0D, 0.0D);

        assertThrows(IllegalArgumentException.class, () -> editor.write(
                "../test.yml", "test", TeamId.RED, MapAnchorType.SPAWN, location));
        assertThrows(IllegalArgumentException.class, () -> editor.write(
                "maps/test.yml", "test", TeamId.RED, MapAnchorType.SPAWN, location));
    }

    @Test
    void movingNexusTranslatesItsProtectionRegion() throws Exception {
        Path map = directory.resolve("maps/test.yml");
        Files.createDirectories(map.getParent());
        Files.writeString(map, """
                id: test
                world:
                  name: arena
                teams:
                  red:
                    nexus: {x: 10, y: 64, z: -20}
                    protection:
                      minimum: {x: -2, y: -64, z: -32}
                      maximum: {x: 22, y: 320, z: -8}
                """);
        MapDefinitionEditor editor = new MapDefinitionEditor(directory);

        editor.write(
                "maps/test.yml",
                "test",
                TeamId.RED,
                MapAnchorType.NEXUS,
                new Location(world, 40.0D, 72.0D, 5.0D));

        YamlConfiguration saved =
                YamlConfiguration.loadConfiguration(map.toFile());
        assertEquals(40, saved.getInt("teams.red.nexus.x"));
        assertEquals(72, saved.getInt("teams.red.nexus.y"));
        assertEquals(5, saved.getInt("teams.red.nexus.z"));
        assertEquals(28, saved.getInt("teams.red.protection.minimum.x"));
        assertEquals(52, saved.getInt("teams.red.protection.maximum.x"));
        assertEquals(-7, saved.getInt("teams.red.protection.minimum.z"));
        assertEquals(17, saved.getInt("teams.red.protection.maximum.z"));
        assertEquals(-64, saved.getInt("teams.red.protection.minimum.y"));
        assertEquals(320, saved.getInt("teams.red.protection.maximum.y"));
    }

    @Test
    void writesNumberedSpawnAndBackfillsUnsetSlotsFromPrimary()
            throws Exception {
        Path map = directory.resolve("maps/test.yml");
        Files.createDirectories(map.getParent());
        Files.writeString(map, """
                id: test
                world:
                  name: arena
                teams:
                  red:
                    spawn: {x: 1.5, y: 64.0, z: 2.5}
                """);
        MapDefinitionEditor editor = new MapDefinitionEditor(directory);

        editor.write(
                "maps/test.yml",
                "test",
                TeamId.RED,
                MapAnchorType.SPAWN,
                4,
                new Location(world, 10.25D, 70.0D, -8.75D));

        YamlConfiguration saved =
                YamlConfiguration.loadConfiguration(map.toFile());
        List<Map<?, ?>> additional =
                saved.getMapList("teams.red.additional-spawns");
        assertEquals(3, additional.size());
        assertEquals(
                Map.of("x", 1.5D, "y", 64.0D, "z", 2.5D),
                additional.get(0));
        assertEquals(
                Map.of("x", 1.5D, "y", 64.0D, "z", 2.5D),
                additional.get(1));
        assertEquals(
                Map.of("x", 10.25D, "y", 70.0D, "z", -8.75D),
                additional.get(2));
    }

    @Test
    void writesAndRemovesNamedProtectedRegion() throws Exception {
        Path map = directory.resolve("maps/test.yml");
        Files.createDirectories(map.getParent());
        Files.writeString(map, """
                id: test
                world:
                  name: arena
                """);
        MapDefinitionEditor editor = new MapDefinitionEditor(directory);

        editor.writeProtectedRegion(
                "maps/test.yml",
                "test",
                "spawn_box",
                new Location(world, 10.0D, 70.0D, -8.0D),
                new Location(world, 4.0D, 64.0D, -2.0D));

        YamlConfiguration saved =
                YamlConfiguration.loadConfiguration(map.toFile());
        assertEquals(4, saved.getInt("protected-regions.spawn_box.minimum.x"));
        assertEquals(10, saved.getInt("protected-regions.spawn_box.maximum.x"));
        assertEquals(Integer.MIN_VALUE,
                saved.getInt("protected-regions.spawn_box.minimum.y"));
        assertEquals(Integer.MAX_VALUE,
                saved.getInt("protected-regions.spawn_box.maximum.y"));
        assertEquals(-8, saved.getInt("protected-regions.spawn_box.minimum.z"));
        assertEquals(-2, saved.getInt("protected-regions.spawn_box.maximum.z"));

        editor.removeProtectedRegion("maps/test.yml", "test", "spawn_box");

        YamlConfiguration removed =
                YamlConfiguration.loadConfiguration(map.toFile());
        assertTrue(!removed.contains("protected-regions"));
    }

    @Test
    void rejectsProtectedRegionWrongWorldOrInvalidId() throws Exception {
        Path map = directory.resolve("maps/test.yml");
        Files.createDirectories(map.getParent());
        Files.writeString(map, """
                id: test
                world:
                  name: arena
                """);
        WorldMock other = MockBukkit.getMock().addSimpleWorld("other");
        MapDefinitionEditor editor = new MapDefinitionEditor(directory);

        assertThrows(IllegalArgumentException.class, () -> editor.writeProtectedRegion(
                "maps/test.yml",
                "test",
                "bad id",
                new Location(world, 1, 64, 1),
                new Location(world, 2, 64, 2)));
        assertThrows(IllegalArgumentException.class, () -> editor.writeProtectedRegion(
                "maps/test.yml",
                "test",
                "safe_id",
                new Location(world, 1, 64, 1),
                new Location(other, 2, 64, 2)));
    }
}
