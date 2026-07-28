package me.jadehypixel.annihilation.map;

import java.io.BufferedOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

/** Creates an immutable, player-data-free template from an unloaded world. */
public final class WorldTemplatePackager {
    private static final long MAXIMUM_SOURCE_BYTES = 1024L * 1024L * 1024L;
    private static final int MAXIMUM_FILES = 100_000;
    private static final Set<String> EXCLUDED_ROOTS = Set.of(
            "playerdata", "stats", "advancements", "entities");
    private static final Set<String> EXCLUDED_FILES = Set.of(
            "session.lock", "uid.dat");

    private WorldTemplatePackager() {
    }

    public static PackageResult packageWorld(Path worldDirectory, Path target)
            throws IOException {
        Path source = Objects.requireNonNull(worldDirectory, "worldDirectory")
                .toAbsolutePath()
                .normalize();
        Path checkedTarget = Objects.requireNonNull(target, "target")
                .toAbsolutePath()
                .normalize();
        validateWorld(source);
        Files.createDirectories(checkedTarget.getParent());

        List<Path> files;
        try (var paths = Files.walk(source)) {
            files = paths.filter(Files::isRegularFile)
                    .filter(path -> included(source, path))
                    .sorted(Comparator.comparing(path ->
                            source.relativize(path).toString()))
                    .toList();
        }
        if (files.size() > MAXIMUM_FILES) {
            throw new IOException("World contains too many template files");
        }
        long sourceBytes = 0L;
        for (Path file : files) {
            sourceBytes = Math.addExact(sourceBytes, Files.size(file));
            if (sourceBytes > MAXIMUM_SOURCE_BYTES) {
                throw new IOException("World exceeds the template size limit");
            }
        }

        Path temporary = Files.createTempFile(
                checkedTarget.getParent(),
                checkedTarget.getFileName().toString(),
                ".tmp");
        try {
            try (OutputStream fileOutput = Files.newOutputStream(temporary);
                    ZipOutputStream zip = new ZipOutputStream(
                            new BufferedOutputStream(fileOutput))) {
                for (Path file : files) {
                    String entryName = source.relativize(file)
                            .toString()
                            .replace('\\', '/');
                    zip.putNextEntry(new ZipEntry(entryName));
                    Files.copy(file, zip);
                    zip.closeEntry();
                }
            }
            moveAtomically(temporary, checkedTarget);
        } finally {
            Files.deleteIfExists(temporary);
        }
        return new PackageResult(files.size(), sourceBytes, Files.size(checkedTarget));
    }

    private static boolean included(Path source, Path file) {
        Path relative = source.relativize(file);
        if (relative.getNameCount() == 0) {
            return false;
        }
        String root = relative.getName(0).toString();
        return !EXCLUDED_ROOTS.contains(root)
                && !EXCLUDED_FILES.contains(relative.getFileName().toString());
    }

    private static void validateWorld(Path source) throws IOException {
        if (!Files.isDirectory(source)) {
            throw new IOException("Workshop world directory does not exist: " + source);
        }
        if (!Files.isRegularFile(source.resolve("level.dat"))) {
            throw new IOException("Workshop world is missing level.dat");
        }
        if (!Files.isDirectory(source.resolve("region"))) {
            throw new IOException("Workshop world is missing region data");
        }
    }

    private static void moveAtomically(Path source, Path target) throws IOException {
        try {
            Files.move(
                    source,
                    target,
                    StandardCopyOption.ATOMIC_MOVE,
                    StandardCopyOption.REPLACE_EXISTING);
        } catch (AtomicMoveNotSupportedException ignored) {
            Files.move(source, target, StandardCopyOption.REPLACE_EXISTING);
        }
    }

    public record PackageResult(
            int fileCount,
            long sourceBytes,
            long archiveBytes
    ) {
    }
}
