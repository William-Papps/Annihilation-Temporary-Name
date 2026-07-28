package me.jadehypixel.annihilation.portal;

import me.jadehypixel.annihilation.team.TeamId;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;

class MapFeatureStoreTest {
    @TempDir
    Path directory;

    @Test
    void persistsClassAndMultipleBossPortalsInActiveMapYaml() throws Exception {
        Path maps = directory.resolve("maps");
        Files.createDirectories(maps);
        Files.writeString(maps.resolve("test.yml"), """
                config-version: 1
                id: test
                teams:
                  red:
                    spawn: {x: 0, y: 64, z: 0}
                """);
        MapFeatureStore store = new MapFeatureStore(
                directory, "maps/test.yml", "test");
        BlockBox red = new BlockBox("arena", 1, 1, 60, 63, 5, 5);
        store.saveClassPortal(TeamId.RED, red);
        store.saveBossPortal(new BossPortalAnchor(
                "central", "arena", 10, 64, 10));
        store.saveBossPortal(new BossPortalAnchor(
                "east", "arena", 30, 64, 10));

        MapFeatureStore.Snapshot snapshot = store.load("boss_world");

        assertEquals(red, snapshot.classPortals().get(TeamId.RED));
        assertEquals(2, snapshot.bossPortals().size());
        assertEquals(10, snapshot.bossPortals().get("central").x());
        assertFalse(Files.readString(maps.resolve("test.yml"))
                .contains("uuid:"));
    }

    @Test
    void rejectsClassPortalForTeamMissingFromMap() throws Exception {
        Path maps = directory.resolve("maps");
        Files.createDirectories(maps);
        Files.writeString(maps.resolve("test.yml"), """
                config-version: 1
                id: test
                teams:
                  red: {}
                """);
        MapFeatureStore store = new MapFeatureStore(
                directory, "maps/test.yml", "test");

        assertThrows(IllegalArgumentException.class, () ->
                store.saveClassPortal(
                        TeamId.BLUE,
                        new BlockBox("arena", 1, 1, 60, 63, 5, 5)));
    }

    @Test
    void retargetsPortableArenaFeatureWorlds() {
        var yaml = new org.bukkit.configuration.file.YamlConfiguration();
        yaml.set("teams.red.class-portal.world", "source");
        yaml.set("boss-system.portals.central.world.name", "source");
        yaml.set("boss-system.portals.central.world.uuid", "obsolete");
        yaml.set("boss-system.world.name", "annihilation_boss");

        MapFeatureStore.retargetArenaWorld(yaml, "published_arena");

        assertEquals(
                "published_arena",
                yaml.getString("teams.red.class-portal.world"));
        assertEquals(
                "published_arena",
                yaml.getString("boss-system.portals.central.world.name"));
        assertFalse(yaml.contains(
                "boss-system.portals.central.world.uuid"));
        assertEquals(
                "annihilation_boss",
                yaml.getString("boss-system.world.name"));
    }
}
