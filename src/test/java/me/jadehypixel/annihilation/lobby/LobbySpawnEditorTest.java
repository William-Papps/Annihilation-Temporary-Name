package me.jadehypixel.annihilation.lobby;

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

class LobbySpawnEditorTest {
    @TempDir
    Path directory;

    private WorldMock lobby;
    private WorldMock voting;

    @BeforeEach
    void setUp() {
        lobby = MockBukkit.mock().addSimpleWorld("lobby");
        voting = MockBukkit.getMock().addSimpleWorld("voting");
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    @Test
    void writesNumberedLobbySpawnAndCanRestore() throws Exception {
        Path file = writeLobbyConfig("""
                config-version: 1
                worlds:
                  lobby: lobby
                  voting: voting
                spawns:
                  lobby:
                    - {x: 1.5, y: 64.0, z: 2.5}
                  voting: {x: 5.5, y: 70.0, z: 6.5}
                """);
        String original = Files.readString(file, StandardCharsets.UTF_8);
        LobbySpawnEditor editor = new LobbySpawnEditor(
                directory,
                Clock.fixed(Instant.parse("2026-07-28T01:02:03Z"), ZoneOffset.UTC));

        LobbySpawnEditor.EditResult edit = editor.writeSpawn(
                LobbyArea.LOBBY,
                4,
                new Location(lobby, 10.25D, 72.0D, -8.75D));

        YamlConfiguration saved = YamlConfiguration.loadConfiguration(file.toFile());
        List<Map<?, ?>> spawns = saved.getMapList("spawns.lobby");
        assertEquals(4, spawns.size());
        assertEquals(Map.of("x", 1.5D, "y", 64.0D, "z", 2.5D), spawns.get(0));
        assertEquals(Map.of("x", 1.5D, "y", 64.0D, "z", 2.5D), spawns.get(1));
        assertEquals(Map.of("x", 1.5D, "y", 64.0D, "z", 2.5D), spawns.get(2));
        assertEquals(Map.of("x", 10.25D, "y", 72.0D, "z", -8.75D), spawns.get(3));
        assertTrue(Files.isRegularFile(edit.backup()));

        editor.restore(edit);

        assertEquals(original, Files.readString(file, StandardCharsets.UTF_8));
    }

    @Test
    void writesVotingSpawnAndWorldName() throws Exception {
        Path file = writeLobbyConfig("""
                config-version: 1
                worlds:
                  lobby: lobby
                  voting: voting
                spawns:
                  lobby:
                    - {x: 1.5, y: 64.0, z: 2.5}
                  voting: {x: 5.5, y: 70.0, z: 6.5}
                """);
        LobbySpawnEditor editor = new LobbySpawnEditor(directory);

        editor.writeSpawn(
                LobbyArea.VOTING,
                1,
                new Location(voting, -60.5D, 6.0D, -67.5D));
        editor.writeWorld(LobbyArea.VOTING, "new_voting");

        YamlConfiguration saved = YamlConfiguration.loadConfiguration(file.toFile());
        assertEquals(-60.5D, saved.getDouble("spawns.voting.x"));
        assertEquals(6.0D, saved.getDouble("spawns.voting.y"));
        assertEquals(-67.5D, saved.getDouble("spawns.voting.z"));
        assertEquals("new_voting", saved.getString("worlds.voting"));
    }

    @Test
    void replacesEveryLobbySpawnWhenOneGlobalLocationIsConfigured() throws Exception {
        Path file = writeLobbyConfig("""
                config-version: 1
                worlds:
                  lobby: lobby
                  voting: voting
                spawns:
                  lobby:
                    - {x: 1.5, y: 64.0, z: 2.5}
                    - {x: 2.5, y: 64.0, z: 2.5}
                    - {x: 3.5, y: 64.0, z: 2.5}
                    - {x: 4.5, y: 64.0, z: 2.5}
                  voting: {x: 5.5, y: 70.0, z: 6.5}
                """);
        LobbySpawnEditor editor = new LobbySpawnEditor(directory);

        editor.writeAllLobbySpawns(new Location(lobby, -12.25D, 75.0D, 18.75D));

        List<Map<?, ?>> spawns = YamlConfiguration.loadConfiguration(file.toFile())
                .getMapList("spawns.lobby");
        assertEquals(4, spawns.size());
        for (Map<?, ?> spawn : spawns) {
            assertEquals(Map.of("x", -12.25D, "y", 75.0D, "z", 18.75D), spawn);
        }
    }

    @Test
    void rejectsWrongWorldAndInvalidSlot() throws Exception {
        writeLobbyConfig("""
                config-version: 1
                worlds:
                  lobby: lobby
                  voting: voting
                spawns:
                  lobby:
                    - {x: 1.5, y: 64.0, z: 2.5}
                  voting: {x: 5.5, y: 70.0, z: 6.5}
                """);
        LobbySpawnEditor editor = new LobbySpawnEditor(directory);

        assertThrows(IllegalArgumentException.class, () -> editor.writeSpawn(
                LobbyArea.LOBBY,
                5,
                new Location(lobby, 1.0D, 2.0D, 3.0D)));
        assertThrows(IllegalArgumentException.class, () -> editor.writeSpawn(
                LobbyArea.LOBBY,
                1,
                new Location(voting, 1.0D, 2.0D, 3.0D)));
        assertThrows(IllegalArgumentException.class, () ->
                editor.writeWorld(LobbyArea.LOBBY, "../bad"));
    }

    private Path writeLobbyConfig(String contents) throws Exception {
        Path file = directory.resolve("lobby.yml");
        Files.writeString(file, contents, StandardCharsets.UTF_8);
        return file;
    }
}
