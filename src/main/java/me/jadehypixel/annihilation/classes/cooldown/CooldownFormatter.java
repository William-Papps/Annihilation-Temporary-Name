package me.jadehypixel.annihilation.classes.cooldown;

import java.time.Duration;
import java.util.Locale;
import java.util.Objects;

public final class CooldownFormatter {
    public String remainingText(Duration remaining) {
        Duration checked = Objects.requireNonNull(remaining, "remaining");
        if (checked.isNegative()) {
            throw new IllegalArgumentException("remaining cannot be negative");
        }
        long tenths = Math.max(0L, (checked.toNanos() + 99_999_999L) / 100_000_000L);
        return String.format(Locale.ROOT, "%.1fs", tenths / 10.0D);
    }
}
