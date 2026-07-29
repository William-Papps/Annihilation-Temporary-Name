package me.jadehypixel.annihilation.game.hosted;

import me.jadehypixel.annihilation.config.ConfigurationDocument;
import me.jadehypixel.annihilation.config.ConfigurationSnapshot;

import java.time.Duration;
import java.util.Objects;

/** Validated Hosted modifier tuning loaded from operator configuration. */
public record HostedModifierSettings(
        boolean doubleDamageEnabled,
        double phaseFiveDamageMultiplier,
        boolean bleedEnabled,
        Duration bleedInterval,
        int bleedDamage
) {
    public HostedModifierSettings {
        if (!Double.isFinite(phaseFiveDamageMultiplier)
                || phaseFiveDamageMultiplier < 1.0D
                || phaseFiveDamageMultiplier > 100.0D) {
            throw new IllegalArgumentException(
                    "phaseFiveDamageMultiplier must be between 1 and 100");
        }
        bleedInterval = Objects.requireNonNull(
                bleedInterval, "bleedInterval");
        if (bleedInterval.isZero() || bleedInterval.isNegative()) {
            throw new IllegalArgumentException(
                    "bleedInterval must be positive");
        }
        if (bleedDamage < 1) {
            throw new IllegalArgumentException(
                    "bleedDamage must be positive");
        }
    }

    public static HostedModifierSettings from(
            ConfigurationSnapshot snapshot
    ) {
        ConfigurationDocument config = Objects.requireNonNull(
                snapshot, "snapshot").require("config.yml");
        String root = "hosted-games.modifiers.";
        double intervalSeconds = config.decimal(
                root + "phase-5-nexus-bleed.interval-seconds");
        if (!Double.isFinite(intervalSeconds)
                || intervalSeconds <= 0.0D) {
            throw new IllegalArgumentException(
                    root + "phase-5-nexus-bleed.interval-seconds "
                            + "must be finite and positive");
        }
        return new HostedModifierSettings(
                config.bool(root
                        + "double-nexus-damage-phase-5.enabled-in-creator"),
                config.decimal(root
                        + "double-nexus-damage-phase-5.multiplier"),
                config.bool(root
                        + "phase-5-nexus-bleed.enabled-in-creator"),
                Duration.ofNanos(Math.round(
                        intervalSeconds * 1_000_000_000.0D)),
                config.integer(root
                        + "phase-5-nexus-bleed.damage"));
    }
}
