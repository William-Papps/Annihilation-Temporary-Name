package me.jadehypixel.annihilation.config;

import java.util.Objects;

/** Declares one packaged configuration resource and its activation boundary. */
public record ConfigurationFileSpec(
        String path,
        int currentVersion,
        ReloadCategory reloadCategory) {

    public ConfigurationFileSpec {
        Objects.requireNonNull(path, "path");
        Objects.requireNonNull(reloadCategory, "reloadCategory");
        if (path.isBlank() || path.startsWith("/") || path.contains("..") || path.contains("\\")) {
            throw new IllegalArgumentException("Configuration path must be a safe relative resource path: " + path);
        }
        if (!path.endsWith(".yml")) {
            throw new IllegalArgumentException("Configuration path must end in .yml: " + path);
        }
        if (currentVersion < 1) {
            throw new IllegalArgumentException("currentVersion must be positive");
        }
    }
}
