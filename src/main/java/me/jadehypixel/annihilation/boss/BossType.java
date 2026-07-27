package me.jadehypixel.annihilation.boss;

import java.util.Locale;
import java.util.Optional;

/** Stable boss identifiers; display names may be presented independently. */
public enum BossType {
    THE_WITHER("The Wither"),
    CELARIEL("Celariel"),
    FIRWEN("Firwen");

    private final String displayName;

    BossType(String displayName) {
        this.displayName = displayName;
    }

    public String displayName() {
        return displayName;
    }

    public String id() {
        return name().toLowerCase(Locale.ROOT);
    }

    public static Optional<BossType> parse(String input) {
        if (input == null) {
            return Optional.empty();
        }
        try {
            return Optional.of(valueOf(input.trim().toUpperCase(Locale.ROOT)));
        } catch (IllegalArgumentException exception) {
            return Optional.empty();
        }
    }
}
