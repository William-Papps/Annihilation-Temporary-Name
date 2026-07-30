package me.jadehypixel.annihilation.classes.impl.defender;

import me.jadehypixel.annihilation.classes.config.ClassConfig;

import java.time.Duration;
import java.util.Objects;

public record DefenderSettings(
        double nexusRadius,
        double missingHealthRatio,
        Duration warpCooldown,
        int passivePeriodTicks,
        int regenerationDurationTicks,
        double alertSoundRadius,
        int alertParticleCount,
        Duration alertPlacementCooldown
) {
    public DefenderSettings {
        if (!Double.isFinite(nexusRadius) || nexusRadius <= 0.0D) {
            throw new IllegalArgumentException("Nexus radius must be positive and finite");
        }
        if (!Double.isFinite(missingHealthRatio) || missingHealthRatio < 0.0D) {
            throw new IllegalArgumentException(
                    "Missing-health ratio must be finite and non-negative");
        }
        Objects.requireNonNull(warpCooldown, "warpCooldown");
        if (warpCooldown.isZero() || warpCooldown.isNegative()) {
            throw new IllegalArgumentException("Warp cooldown must be positive");
        }
        if (passivePeriodTicks <= 0) {
            throw new IllegalArgumentException("Passive period must be positive");
        }
        if (regenerationDurationTicks <= passivePeriodTicks) {
            throw new IllegalArgumentException(
                    "Regeneration duration must exceed the passive period");
        }
        if (!Double.isFinite(alertSoundRadius) || alertSoundRadius <= 0.0D) {
            throw new IllegalArgumentException("Alert sound radius must be positive and finite");
        }
        if (alertParticleCount <= 0) {
            throw new IllegalArgumentException("Alert particle count must be positive");
        }
        if (alertPlacementCooldown.isNegative()
                || alertPlacementCooldown.isZero()) {
            throw new IllegalArgumentException(
                    "Alert placement cooldown must be positive");
        }
    }

    public static DefenderSettings from(ClassConfig config) {
        ClassConfig checked = Objects.requireNonNull(config, "config");
        return new DefenderSettings(
                checked.decimal("passive.nexus-radius", 50.0D, 1.0D, 512.0D),
                checked.decimal("passive.missing-health-ratio", 0.10D, 0.0D, 10.0D),
                checked.seconds(
                        "warp.cooldown-seconds",
                        Duration.ofSeconds(20),
                        Duration.ofMillis(50),
                        Duration.ofMinutes(10)),
                checked.integer("passive.period-ticks", 10, 1, 200),
                checked.integer("passive.regeneration-duration-ticks", 30, 2, 400),
                checked.decimal("alert.sound-radius", 16.0D, 1.0D, 128.0D),
                checked.integer("alert.particle-count", 16, 1, 256),
                checked.seconds(
                        "alert.placement-cooldown-seconds",
                        Duration.ofSeconds(3),
                        Duration.ofMillis(50),
                        Duration.ofMinutes(1)));
    }
}
