package me.jadehypixel.annihilation.map;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Comparator;
import java.util.Objects;
import java.util.UUID;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

/** Installs an immutable bundled world template without exposing arbitrary filesystem paths. */
public final class WorldTemplateInstaller {
    private static final long MAXIMUM_UNCOMPRESSED_BYTES = 1024L * 1024L * 1024L;
    private static final int MAXIMUM_ENTRIES = 100_000;

    private WorldTemplateInstaller() {
    }

    public static InstallResult install(
            InputStream archive,
            Path worldContainer,
            String worldName
    ) throws IOException {
        Objects.requireNonNull(archive, "archive");
        Path container = Objects.requireNonNull(worldContainer, "worldContainer")
                .toAbsolutePath()
                .normalize();
        String checkedName = validateWorldName(worldName);
        Path target = container.resolve(checkedName).normalize();
        requireInside(container, target);
        if (Files.exists(target)) {
            if (!Files.isDirectory(target)) {
                throw new IOException("Arena world path is not a directory: " + target);
            }
            return InstallResult.ALREADY_PRESENT;
        }

        Files.createDirectories(container);
        Path staging = container.resolve("." + checkedName + ".installing-" + UUID.randomUUID())
                .normalize();
        requireInside(container, staging);
        Files.createDirectory(staging);
        try {
            extract(archive, staging);
            validateTemplate(staging);
            moveIntoPlace(staging, target);
            return InstallResult.INSTALLED;
        } catch (IOException | RuntimeException error) {
            try {
                deleteTree(staging);
            } catch (IOException cleanupError) {
                error.addSuppressed(cleanupError);
            }
            throw error;
        }
    }

    public static String validateWorldName(String worldName) {
        String checked = Objects.requireNonNull(worldName, "worldName").trim();
        if (checked.isEmpty() || !checked.matches("[A-Za-z0-9._-]+")
                || checked.equals(".") || checked.equals("..")) {
            throw new IllegalArgumentException("Invalid arena world name: " + worldName);
        }
        return checked;
    }

    public static void deleteInstalledWorld(
            Path worldContainer,
            String worldName
    ) throws IOException {
        Path container = Objects.requireNonNull(worldContainer, "worldContainer")
                .toAbsolutePath()
                .normalize();
        String checkedName = validateWorldName(worldName);
        Path target = container.resolve(checkedName).normalize();
        requireInside(container, target);
        deleteTree(target);
    }

    private static void extract(InputStream archive, Path staging) throws IOException {
        long extractedBytes = 0L;
        int entries = 0;
        byte[] buffer = new byte[16 * 1024];
        try (ZipInputStream zip = new ZipInputStream(archive)) {
            ZipEntry entry;
            while ((entry = zip.getNextEntry()) != null) {
                entries++;
                if (entries > MAXIMUM_ENTRIES) {
                    throw new IOException("World template contains too many entries");
                }
                Path destination = staging.resolve(entry.getName()).normalize();
                requireInside(staging, destination);
                if (entry.isDirectory()) {
                    Files.createDirectories(destination);
                    continue;
                }
                Path parent = destination.getParent();
                if (parent != null) {
                    Files.createDirectories(parent);
                }
                try (var output = Files.newOutputStream(destination)) {
                    int read;
                    while ((read = zip.read(buffer)) >= 0) {
                        if (read == 0) {
                            continue;
                        }
                        extractedBytes += read;
                        if (extractedBytes > MAXIMUM_UNCOMPRESSED_BYTES) {
                            throw new IOException("World template exceeds the extraction limit");
                        }
                        output.write(buffer, 0, read);
                    }
                }
            }
        }
    }

    private static void validateTemplate(Path staging) throws IOException {
        if (!Files.isRegularFile(staging.resolve("level.dat"))) {
            throw new IOException("World template is missing level.dat");
        }
        if (!Files.isDirectory(staging.resolve("region"))) {
            throw new IOException("World template is missing its region directory");
        }
    }

    private static void moveIntoPlace(Path staging, Path target) throws IOException {
        try {
            Files.move(staging, target, StandardCopyOption.ATOMIC_MOVE);
        } catch (AtomicMoveNotSupportedException ignored) {
            Files.move(staging, target);
        }
    }

    private static void requireInside(Path parent, Path child) throws IOException {
        if (!child.startsWith(parent) || child.equals(parent)) {
            throw new IOException("World template entry escapes its target directory: " + child);
        }
    }

    private static void deleteTree(Path root) throws IOException {
        if (!Files.exists(root)) {
            return;
        }
        IOException failure = null;
        try (var paths = Files.walk(root)) {
            for (Path path : paths.sorted(Comparator.reverseOrder()).toList()) {
                try {
                    Files.deleteIfExists(path);
                } catch (IOException error) {
                    if (failure == null) {
                        failure = error;
                    } else {
                        failure.addSuppressed(error);
                    }
                }
            }
        }
        if (failure != null) {
            throw failure;
        }
    }

    public enum InstallResult {
        INSTALLED,
        ALREADY_PRESENT
    }
}
