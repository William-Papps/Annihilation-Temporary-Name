package me.jadehypixel.annihilation.classes.config;

import me.jadehypixel.annihilation.config.ConfigurationDocument;
import me.jadehypixel.annihilation.config.ConfigurationSnapshot;

import java.util.Objects;

/** Resolves legacy class paths from independent per-class configuration documents. */
public final class SnapshotClassConfigurationSource implements ConfigurationSource {
    private static final String PREFIX = "classes.";
    private final ConfigurationSnapshot snapshot;

    public SnapshotClassConfigurationSource(ConfigurationSnapshot snapshot) {
        this.snapshot = Objects.requireNonNull(snapshot, "snapshot");
    }

    @Override
    public Object get(String path) {
        Objects.requireNonNull(path, "path");
        if (!path.startsWith(PREFIX)) {
            return null;
        }
        int classEnd = path.indexOf('.', PREFIX.length());
        if (classEnd < 0 || classEnd == path.length() - 1) {
            return null;
        }
        String classId = path.substring(PREFIX.length(), classEnd);
        String mechanicPath = path.substring(classEnd + 1);
        ConfigurationDocument classDocument = snapshot.documents().get("classes/" + classId + ".yml");
        if (classDocument == null) {
            return null;
        }
        Object configured = classDocument.value("mechanics." + mechanicPath).orElse(null);
        if (configured != null) {
            return configured;
        }
        // Version-four installations remain valid until the explicit split-file migration runs.
        ConfigurationDocument legacy = snapshot.documents().get("config.yml");
        return legacy == null ? null : legacy.value(path).orElse(null);
    }
}
