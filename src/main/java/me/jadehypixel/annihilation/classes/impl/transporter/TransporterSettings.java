package me.jadehypixel.annihilation.classes.impl.transporter;

import me.jadehypixel.annihilation.classes.config.ClassConfig;

import java.time.Duration;
import java.util.Objects;

public record TransporterSettings(
        Duration travelCooldown,
        int experiencePerUse,
        int particlePeriodTicks,
        int maximumPortalNameLength
) {
    public TransporterSettings {
        Objects.requireNonNull(travelCooldown, "travelCooldown");
        if (travelCooldown.isNegative() || travelCooldown.isZero()) {
            throw new IllegalArgumentException("Travel cooldown must be positive");
        }
        if (experiencePerUse < 0) {
            throw new IllegalArgumentException("Experience per use cannot be negative");
        }
        if (particlePeriodTicks <= 0) {
            throw new IllegalArgumentException("Particle period must be positive");
        }
        if (maximumPortalNameLength <= 0) {
            throw new IllegalArgumentException("Maximum portal name length must be positive");
        }
    }

    public static TransporterSettings from(ClassConfig config) {
        ClassConfig checked = Objects.requireNonNull(config, "config");
        return new TransporterSettings(
                checked.seconds(
                        "travel.cooldown-seconds",
                        Duration.ofMillis(400),
                        Duration.ofMillis(50),
                        Duration.ofMinutes(10)),
                checked.integer("experience-per-use", 1, 0, 100),
                checked.integer("particles.period-ticks", 10, 1, 200),
                checked.integer("naming.maximum-length", 32, 1, 128));
    }
}
