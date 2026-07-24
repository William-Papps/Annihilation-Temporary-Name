package me.jadehypixel.annihilation.classes.legacy;

import me.jadehypixel.annihilation.classes.AnnihilationClass;
import me.jadehypixel.annihilation.classes.ClassMetadata;

import java.util.Objects;

/**
 * Metadata bridge only. Legacy event handlers remain authoritative until their class migrates.
 */
public record LegacyClassAdapter(ClassMetadata metadata) implements AnnihilationClass {
    public LegacyClassAdapter {
        metadata = Objects.requireNonNull(metadata, "metadata");
    }

    @Override
    public boolean frameworkManaged() {
        return false;
    }
}
