package me.jadehypixel.annihilation.map;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.Set;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class WorldTemplatePackagerTest {
    @TempDir
    Path directory;

    @Test
    void packagesPlayableWorldWithoutPlayerSpecificState() throws Exception {
        Path world = directory.resolve("workshop");
        Files.createDirectories(world.resolve("region"));
        Files.createDirectories(world.resolve("playerdata"));
        Files.createDirectories(world.resolve("stats"));
        Files.createDirectories(world.resolve("entities"));
        Files.writeString(world.resolve("level.dat"), "level");
        Files.writeString(world.resolve("region/r.0.0.mca"), "region");
        Files.writeString(world.resolve("playerdata/player.dat"), "private");
        Files.writeString(world.resolve("stats/player.json"), "{}");
        Files.writeString(world.resolve("entities/r.0.0.mca"), "entities");
        Files.writeString(world.resolve("session.lock"), "lock");
        Files.writeString(world.resolve("uid.dat"), "uid");
        Path archive = directory.resolve("published/map.zip");

        WorldTemplatePackager.PackageResult result =
                WorldTemplatePackager.packageWorld(world, archive);

        assertEquals(2, result.fileCount());
        assertTrue(result.sourceBytes() > 0L);
        assertTrue(result.archiveBytes() > 0L);
        Set<String> entries = zipEntries(archive);
        assertEquals(Set.of("level.dat", "region/r.0.0.mca"), entries);
        assertFalse(entries.stream().anyMatch(name ->
                name.startsWith("playerdata/")
                        || name.startsWith("stats/")
                        || name.startsWith("entities/")));

        Path installedContainer = directory.resolve("installed");
        try (InputStream input = Files.newInputStream(archive)) {
            assertEquals(
                    WorldTemplateInstaller.InstallResult.INSTALLED,
                    WorldTemplateInstaller.install(
                            input, installedContainer, "published_world"));
        }
        assertTrue(Files.isRegularFile(
                installedContainer.resolve("published_world/level.dat")));
        assertTrue(Files.isRegularFile(
                installedContainer.resolve(
                        "published_world/region/r.0.0.mca")));
    }

    private static Set<String> zipEntries(Path archive) throws Exception {
        Set<String> entries = new HashSet<>();
        try (ZipInputStream zip =
                new ZipInputStream(Files.newInputStream(archive))) {
            ZipEntry entry;
            while ((entry = zip.getNextEntry()) != null) {
                entries.add(entry.getName());
            }
        }
        return entries;
    }
}
