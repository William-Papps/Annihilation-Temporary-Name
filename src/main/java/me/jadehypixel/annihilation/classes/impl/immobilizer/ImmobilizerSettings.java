package me.jadehypixel.annihilation.classes.impl.immobilizer;

import me.jadehypixel.annihilation.classes.config.ClassConfig;

import java.time.Duration;
import java.util.Objects;

public record ImmobilizerSettings(
        double targetRange,
        double targetConeDegrees,
        double maximumArmorPoints,
        Duration minimumHoldDuration,
        Duration maximumHoldDuration,
        Duration victimImmunity,
        double areaRadius,
        Duration areaSlownessDuration,
        Duration abilityCooldown,
        long immunityParticlePeriodTicks
) {
    public static ImmobilizerSettings from(ClassConfig config) {
        ClassConfig checked = Objects.requireNonNull(config, "config");
        ImmobilizerSettings settings = new ImmobilizerSettings(
                checked.decimal("target.range", 5.0D, 0.1D, 100.0D),
                checked.decimal("target.cone-degrees", 120.0D, 1.0D, 360.0D),
                checked.decimal("hold.maximum-armor-points", 20.0D, 0.1D, 100.0D),
                checked.seconds(
                        "hold.minimum-seconds",
                        Duration.ofSeconds(3),
                        Duration.ofMillis(50),
                        Duration.ofMinutes(1)),
                checked.seconds(
                        "hold.maximum-seconds",
                        Duration.ofSeconds(6),
                        Duration.ofMillis(50),
                        Duration.ofMinutes(1)),
                checked.seconds(
                        "hold.victim-immunity-seconds",
                        Duration.ofSeconds(15),
                        Duration.ZERO,
                        Duration.ofMinutes(5)),
                checked.decimal("area.radius", 5.0D, 0.1D, 100.0D),
                checked.seconds(
                        "area.slowness-seconds",
                        Duration.ofSeconds(6),
                        Duration.ofMillis(50),
                        Duration.ofMinutes(1)),
                checked.seconds(
                        "cooldown-seconds",
                        Duration.ofSeconds(30),
                        Duration.ZERO,
                        Duration.ofMinutes(5)),
                checked.integer("hold.immunity-particle-period-ticks", 10, 1, 200));
        if (settings.maximumHoldDuration.compareTo(settings.minimumHoldDuration) < 0) {
            throw new IllegalArgumentException(
                    "Immobilizer maximum hold duration cannot be shorter than its minimum");
        }
        return settings;
    }
}
