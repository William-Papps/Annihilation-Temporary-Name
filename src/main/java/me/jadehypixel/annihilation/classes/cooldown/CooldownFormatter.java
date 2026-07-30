package me.jadehypixel.annihilation.classes.cooldown;

import java.time.Duration;
import java.util.Objects;

public final class CooldownFormatter {
    public String remainingText(Duration remaining) {
        Duration checked = Objects.requireNonNull(remaining, "remaining");
        if (checked.isNegative()) {
            throw new IllegalArgumentException("remaining cannot be negative");
        }
        long seconds = checked.getSeconds();
        if (checked.getNano() > 0) {
            seconds = Math.addExact(seconds, 1L);
        }
        return seconds + "s";
    }

    public String heldItemRemainingText(Duration remaining) {
        Duration checked = Objects.requireNonNull(remaining, "remaining");
        if (checked.isNegative()) {
            throw new IllegalArgumentException("remaining cannot be negative");
        }
        if (checked.compareTo(Duration.ofSeconds(1)) < 0) {
            if (checked.isZero()) {
                return "0s";
            }
            long tenths = Math.max(
                    1L,
                    (checked.toNanos() + 99_999_999L)
                            / 100_000_000L);
            return String.format(
                    java.util.Locale.ROOT,
                    "%.1fs",
                    tenths / 10.0D);
        }
        long seconds = checked.getSeconds();
        if (checked.getNano() > 0) {
            seconds = Math.addExact(seconds, 1L);
        }
        return seconds + "s";
    }
}
