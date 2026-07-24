package me.jadehypixel.annihilation.classes.impl.berserker;

import me.jadehypixel.annihilation.classes.config.ClassConfig;

import java.time.Duration;
import java.util.Objects;

public record BerserkerSettings(
        int baselineHealth,
        int fullHeartThresholdHealth,
        int maximumHealth,
        int fullHeartKillGain,
        int halfHeartKillGain,
        int deathLoss,
        double maximumArmorPoints,
        double armorDifferenceDivisor,
        Duration willDuration,
        Duration willCooldown,
        Duration freshSpawnProtection,
        Duration victimHeartCooldown
) {
    public static BerserkerSettings from(ClassConfig config) {
        ClassConfig checked = Objects.requireNonNull(config, "config");
        int baseline = checked.integer("health.baseline", 20, 1, 1_000);
        int threshold = checked.integer("health.full-heart-threshold", 30, 1, 1_000);
        int maximum = checked.integer("health.maximum", 40, 1, 1_000);
        if (baseline > threshold || threshold > maximum) {
            throw new IllegalArgumentException(
                    "classes.berserker health must satisfy baseline <= full-heart-threshold <= maximum");
        }
        Duration willDuration = checked.seconds(
                "unbreakable-will.duration-seconds",
                Duration.ofSeconds(20),
                Duration.ZERO,
                Duration.ofMinutes(10));
        Duration willCooldown = checked.seconds(
                "unbreakable-will.cooldown-seconds",
                Duration.ofSeconds(65),
                Duration.ZERO,
                Duration.ofMinutes(30));
        if (willCooldown.compareTo(willDuration) < 0) {
            throw new IllegalArgumentException(
                    "classes.berserker.unbreakable-will.cooldown-seconds cannot be shorter than its duration");
        }
        return new BerserkerSettings(
                baseline,
                threshold,
                maximum,
                checked.integer("health.full-heart-kill-gain", 2, 1, 100),
                checked.integer("health.half-heart-kill-gain", 1, 1, 100),
                checked.integer("health.death-loss", 10, 1, 1_000),
                checked.decimal("damage.maximum-armor-points", 20.0D, 0.0D, 1_000.0D),
                checked.decimal("damage.armor-difference-divisor", 200.0D, 0.000_001D, 1_000_000.0D),
                willDuration,
                willCooldown,
                checked.seconds(
                        "fresh-spawn-protection-seconds",
                        Duration.ofSeconds(30),
                        Duration.ZERO,
                        Duration.ofMinutes(10)),
                checked.seconds(
                        "heart-gain.victim-cooldown-seconds",
                        Duration.ofSeconds(30),
                        Duration.ZERO,
                        Duration.ofMinutes(10)));
    }
}
