package me.jadehypixel.annihilation.classes;

import java.util.Locale;
import java.util.Objects;
import java.util.regex.Pattern;

/**
 * Stable persistence and registry identifier for an Annihilation class.
 */
public record ClassId(String value) implements Comparable<ClassId> {
    private static final Pattern VALID_ID = Pattern.compile("[a-z][a-z0-9]*(?:_[a-z0-9]+)*");

    public ClassId {
        value = Objects.requireNonNull(value, "value").trim().toLowerCase(Locale.ROOT);
        if (!VALID_ID.matcher(value).matches()) {
            throw new IllegalArgumentException("Invalid class id: " + value);
        }
    }

    public static ClassId of(String value) {
        return new ClassId(value);
    }

    /**
     * Returns the enum-style name used by the legacy YAML schema.
     */
    public String legacyName() {
        return value.toUpperCase(Locale.ROOT);
    }

    @Override
    public int compareTo(ClassId other) {
        return value.compareTo(other.value);
    }

    @Override
    public String toString() {
        return value;
    }
}
