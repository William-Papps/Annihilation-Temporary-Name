package me.jadehypixel.annihilation.classes.impl.warrior;

import me.jadehypixel.annihilation.classes.config.ClassConfig;

import java.time.Duration;

public record WarriorSettings(
        Duration frenzyDuration,
        Duration frenzyCooldown,
        Duration healInterval,
        double healAmount
) {
    public WarriorSettings {
        if (frenzyDuration.isZero() || frenzyDuration.isNegative()) {
            throw new IllegalArgumentException("frenzyDuration must be positive");
        }
        if (frenzyCooldown.isNegative()) {
            throw new IllegalArgumentException("frenzyCooldown cannot be negative");
        }
        if (healInterval.isZero() || healInterval.isNegative()
                || healInterval.compareTo(frenzyDuration) > 0
                || frenzyDuration.toNanos() % healInterval.toNanos() != 0) {
            throw new IllegalArgumentException(
                    "healInterval must divide frenzyDuration into whole intervals");
        }
        if (!Double.isFinite(healAmount) || healAmount <= 0.0D) {
            throw new IllegalArgumentException("healAmount must be finite and positive");
        }
    }

    public static WarriorSettings from(ClassConfig config) {
        return new WarriorSettings(
                config.seconds(
                        "frenzy.duration-seconds",
                        Duration.ofSeconds(12),
                        Duration.ofMillis(50),
                        Duration.ofMinutes(2)),
                config.seconds(
                        "frenzy.cooldown-seconds",
                        Duration.ofSeconds(60),
                        Duration.ZERO,
                        Duration.ofMinutes(10)),
                config.seconds(
                        "frenzy.heal-interval-seconds",
                        Duration.ofSeconds(4),
                        Duration.ofMillis(50),
                        Duration.ofMinutes(2)),
                config.decimal("frenzy.heal-amount", 2.0D, 0.1D, 20.0D));
    }

    int healCount() {
        return Math.toIntExact(frenzyDuration.toNanos() / healInterval.toNanos());
    }
}
