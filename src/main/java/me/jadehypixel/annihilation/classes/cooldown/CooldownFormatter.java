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
}
