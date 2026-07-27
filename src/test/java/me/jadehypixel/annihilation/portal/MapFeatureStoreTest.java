package me.jadehypixel.annihilation.portal;

import me.jadehypixel.annihilation.team.TeamId;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;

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
                """);
        MapFeatureStore store = new MapFeatureStore(
                directory, "maps/test.yml", "test");
        BlockBox red = new BlockBox("arena", 1, 1, 60, 63, 5, 5);
        store.saveClassPortal(TeamId.RED, red);
        store.saveBossPortal(new BossPortalAnchor(
                "central", "arena", UUID.randomUUID(), 10, 64, 10));
        store.saveBossPortal(new BossPortalAnchor(
                "east", "arena", UUID.randomUUID(), 30, 64, 10));

        MapFeatureStore.Snapshot snapshot = store.load("boss_world");

        assertEquals(red, snapshot.classPortals().get(TeamId.RED));
        assertEquals(2, snapshot.bossPortals().size());
        assertEquals(10, snapshot.bossPortals().get("central").x());
    }
}
