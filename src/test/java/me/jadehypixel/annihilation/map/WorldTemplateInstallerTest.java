package me.jadehypixel.annihilation.map;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class WorldTemplateInstallerTest {
    @TempDir
    Path temporaryDirectory;

    @Test
    void installsBundledCoastalTemplateWithRequiredArenaRegions() throws IOException {
        try (var archive = getClass().getClassLoader().getResourceAsStream(
                CoastalMapBootstrap.TEMPLATE_RESOURCE)) {
            assertTrue(archive != null, "bundled Coastal archive must exist");
            assertEquals(
                    WorldTemplateInstaller.InstallResult.INSTALLED,
                    WorldTemplateInstaller.install(
                            archive, temporaryDirectory, "annihilation_coastal"));
        }

        Path world = temporaryDirectory.resolve("annihilation_coastal");
        assertTrue(Files.isRegularFile(world.resolve("level.dat")));
        assertTrue(Files.size(world.resolve("level.dat")) > 1_000L);
        assertTrue(Files.size(world.resolve("region/r.-4.0.mca")) > 1_000_000L);
        assertTrue(Files.size(world.resolve("region/r.-4.1.mca")) > 1_000_000L);
        assertTrue(Files.size(world.resolve("region/r.-3.0.mca")) > 1_000_000L);
        assertTrue(Files.size(world.resolve("region/r.-3.1.mca")) > 1_000_000L);
    }

    @Test
    void neverOverwritesAnExistingWorld() throws IOException {
        Path existing = temporaryDirectory.resolve("annihilation_coastal");
        Files.createDirectories(existing);
        byte[] original = "existing".getBytes(StandardCharsets.UTF_8);
        Files.write(existing.resolve("level.dat"), original);

        assertEquals(
                WorldTemplateInstaller.InstallResult.ALREADY_PRESENT,
                WorldTemplateInstaller.install(
                        new ByteArrayInputStream(validArchive()),
                        temporaryDirectory,
                        "annihilation_coastal"));
        assertArrayEquals(original, Files.readAllBytes(existing.resolve("level.dat")));
    }

    @Test
    void rejectsZipTraversalAndCleansItsStagingDirectory() throws IOException {
        byte[] malicious = archiveWithEntry("../escaped.txt", "bad");

        assertThrows(IOException.class, () -> WorldTemplateInstaller.install(
                new ByteArrayInputStream(malicious), temporaryDirectory, "arena"));

        assertFalse(Files.exists(temporaryDirectory.resolve("escaped.txt")));
        try (var children = Files.list(temporaryDirectory)) {
            assertTrue(children.findAny().isEmpty());
        }
    }

    @Test
    void rejectsUnsafeWorldNames() {
        assertThrows(IllegalArgumentException.class,
                () -> WorldTemplateInstaller.validateWorldName("../world"));
        assertThrows(IllegalArgumentException.class,
                () -> WorldTemplateInstaller.validateWorldName("world/path"));
        assertEquals("annihilation_coastal",
                WorldTemplateInstaller.validateWorldName(" annihilation_coastal "));
    }

    private static byte[] validArchive() throws IOException {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try (ZipOutputStream zip = new ZipOutputStream(bytes)) {
            add(zip, "level.dat", "level");
            add(zip, "region/r.0.0.mca", "region");
        }
        return bytes.toByteArray();
    }

    private static byte[] archiveWithEntry(String name, String value) throws IOException {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try (ZipOutputStream zip = new ZipOutputStream(bytes)) {
            add(zip, name, value);
        }
        return bytes.toByteArray();
    }

    private static void add(ZipOutputStream zip, String name, String value) throws IOException {
        zip.putNextEntry(new ZipEntry(name));
        zip.write(value.getBytes(StandardCharsets.UTF_8));
        zip.closeEntry();
    }
}
