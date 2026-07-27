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
}
