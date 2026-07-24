package me.jadehypixel.annihilation.classes.impl.robinhood;

import me.jadehypixel.annihilation.classes.config.ClassConfig;

import java.time.Duration;
import java.util.Objects;

public record RobinHoodSettings(
        double steedMaximumHealth,
        double steedMovementSpeed,
        double steedJumpStrength,
        Duration minimumSteedLifetime,
        Duration remountDelay,
        Duration steedDeathCooldown,
        Duration aerialAgilityDuration,
        Duration aerialAgilityCooldown
) {
    public RobinHoodSettings {
        if (!Double.isFinite(steedMaximumHealth) || steedMaximumHealth <= 0.0D
                || !Double.isFinite(steedMovementSpeed) || steedMovementSpeed <= 0.0D
                || !Double.isFinite(steedJumpStrength) || steedJumpStrength <= 0.0D) {
            throw new IllegalArgumentException("Steed attributes must be finite and positive");
        }
        requireNonNegative(minimumSteedLifetime, "Minimum steed lifetime");
        requireNonNegative(remountDelay, "Remount delay");
        requireNonNegative(steedDeathCooldown, "Steed death cooldown");
        requirePositive(aerialAgilityDuration, "Aerial Agility duration");
        requireNonNegative(aerialAgilityCooldown, "Aerial Agility cooldown");
    }

    public static RobinHoodSettings from(ClassConfig config) {
        ClassConfig checked = Objects.requireNonNull(config, "config");
        return new RobinHoodSettings(
                checked.decimal("steed.maximum-health", 20.0D, 1.0D, 2_048.0D),
                checked.decimal("steed.movement-speed", 0.20D, 0.01D, 2.0D),
                checked.decimal("steed.jump-strength", 0.8D, 0.01D, 2.0D),
                checked.seconds(
                        "steed.minimum-active-seconds",
                        Duration.ZERO,
                        Duration.ZERO,
                        Duration.ofMinutes(10)),
                checked.seconds(
                        "steed.remount-delay-seconds",
                        Duration.ofSeconds(2),
                        Duration.ZERO,
                        Duration.ofMinutes(10)),
                checked.seconds(
                        "steed.death-cooldown-seconds",
                        Duration.ofSeconds(80),
                        Duration.ZERO,
                        Duration.ofHours(1)),
                checked.seconds(
                        "aerial-agility.duration-seconds",
                        Duration.ofSeconds(10),
                        Duration.ofMillis(50),
                        Duration.ofMinutes(10)),
                checked.seconds(
                        "aerial-agility.cooldown-seconds",
                        Duration.ofSeconds(30),
                        Duration.ZERO,
                        Duration.ofHours(1)));
    }

    int minimumSteedTicks() {
        return durationTicksAllowingZero(minimumSteedLifetime);
    }

    int aerialAgilityTicks() {
        return Math.max(1, durationTicksAllowingZero(aerialAgilityDuration));
    }

    private static int durationTicksAllowingZero(Duration duration) {
        return Math.toIntExact((duration.toMillis() + 49L) / 50L);
    }

    private static void requirePositive(Duration duration, String name) {
        Duration checked = Objects.requireNonNull(duration, "duration");
        if (checked.isZero() || checked.isNegative()) {
            throw new IllegalArgumentException(name + " must be positive");
        }
    }

    private static void requireNonNegative(Duration duration, String name) {
        if (Objects.requireNonNull(duration, "duration").isNegative()) {
            throw new IllegalArgumentException(name + " cannot be negative");
        }
    }
}
