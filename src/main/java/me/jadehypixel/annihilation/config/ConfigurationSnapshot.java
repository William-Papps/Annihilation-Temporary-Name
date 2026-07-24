package me.jadehypixel.annihilation.config;

import java.time.Instant;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;

/** One completely validated configuration bundle. */
public record ConfigurationSnapshot(
        long revision,
        Instant loadedAt,
        Map<String, ConfigurationDocument> documents) {

    public ConfigurationSnapshot {
        if (revision < 1) {
            throw new IllegalArgumentException("revision must be positive");
        }
        Objects.requireNonNull(loadedAt, "loadedAt");
        documents = Collections.unmodifiableMap(new LinkedHashMap<>(
                Objects.requireNonNull(documents, "documents")));
    }

    public ConfigurationDocument require(String path) {
        ConfigurationDocument document = documents.get(path);
        if (document == null) {
            throw new IllegalArgumentException("Unknown configuration document: " + path);
        }
        return document;
    }
}
