package me.jadehypixel.annihilation.map;

import org.bukkit.plugin.java.JavaPlugin;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Objects;

/**
 * Resolves operator-published templates before falling back to bundled resources.
 */
public final class MapTemplateRepository {
    private final JavaPlugin plugin;
    private final Path dataDirectory;

    public MapTemplateRepository(JavaPlugin plugin) {
        this.plugin = Objects.requireNonNull(plugin, "plugin");
        dataDirectory = plugin.getDataFolder().toPath().toAbsolutePath().normalize();
    }

    public TemplateSource open(String relativePath) throws IOException {
        String checked = requireSafeRelativePath(relativePath);
        Path external = dataDirectory.resolve(checked).normalize();
        if (!external.startsWith(dataDirectory)) {
            throw new IllegalArgumentException(
                    "Map template escapes the plugin data directory");
        }
        if (Files.isRegularFile(external)) {
            return new TemplateSource(Files.newInputStream(external), true, external);
        }
        InputStream bundled = plugin.getResource(checked);
        if (bundled == null) {
            throw new IOException("Map template does not exist: " + checked);
        }
        return new TemplateSource(bundled, false, null);
    }

    public boolean isExternal(String relativePath) {
        String checked = requireSafeRelativePath(relativePath);
        Path external = dataDirectory.resolve(checked).normalize();
        return external.startsWith(dataDirectory) && Files.isRegularFile(external);
    }

    public Path externalPath(String relativePath) {
        String checked = requireSafeRelativePath(relativePath);
        Path external = dataDirectory.resolve(checked).normalize();
        if (!external.startsWith(dataDirectory)) {
            throw new IllegalArgumentException(
                    "Map template escapes the plugin data directory");
        }
        return external;
    }

    private static String requireSafeRelativePath(String path) {
        String checked = Objects.requireNonNull(path, "path").trim();
        if (checked.isEmpty()
                || checked.startsWith("/")
                || checked.contains("..")
                || checked.contains("\\")
                || !checked.endsWith(".zip")) {
            throw new IllegalArgumentException(
                    "Map template must be a safe relative .zip path");
        }
        return checked;
    }

    public record TemplateSource(
            InputStream input,
            boolean external,
            Path externalPath
    ) implements AutoCloseable {
        public TemplateSource {
            Objects.requireNonNull(input, "input");
            if (external && externalPath == null) {
                throw new IllegalArgumentException(
                        "External template source requires its path");
            }
        }

        @Override
        public void close() throws IOException {
            input.close();
        }
    }
}
