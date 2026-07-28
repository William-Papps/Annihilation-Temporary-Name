package me.jadehypixel.annihilation.game.modifier;

import java.util.Locale;
import java.util.Objects;
import java.util.regex.Pattern;

/** Validated stable identifier used in config, persistence, and APIs. */
public record GameModifierId(String value) {
    private static final Pattern VALID =
            Pattern.compile("[a-z][a-z0-9]*(?:_[a-z0-9]+)*");

    public GameModifierId {
        value = Objects.requireNonNull(value, "value")
                .trim()
                .toLowerCase(Locale.ROOT)
                .replace('-', '_');
        if (!VALID.matcher(value).matches()) {
            throw new IllegalArgumentException(
                    "Invalid modifier ID: " + value);
        }
    }

    @Override
    public String toString() {
        return value;
    }
}
