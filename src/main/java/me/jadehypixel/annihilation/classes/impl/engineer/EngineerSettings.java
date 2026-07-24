package me.jadehypixel.annihilation.classes.impl.engineer;

import me.jadehypixel.annihilation.classes.config.ClassConfig;

import java.time.Duration;
import java.util.Objects;

public record EngineerSettings(
        Duration chargeCooldown,
        double throwVelocity,
        long fuseParticlePeriodTicks,
        double playerExplosionDamage,
        double dynamiteRadius,
        Duration dynamiteFuse,
        double c4Radius,
        Duration c4Fuse,
        double nukeRadius,
        Duration nukeFuse,
        double martyrdomRadius,
        double martyrdomDamage
) {
    public EngineerSettings {
        requireNonNegative(chargeCooldown, "Charge cooldown");
        requireRange(throwVelocity, 0.0D, 10.0D, "Throw velocity");
        if (fuseParticlePeriodTicks <= 0L || fuseParticlePeriodTicks > 1_200L) {
            throw new IllegalArgumentException("Fuse particle period must be between 1 and 1200");
        }
        requireRange(playerExplosionDamage, 0.0D, 1_000.0D, "Player explosion damage");
        requirePositive(dynamiteRadius, "Dynamite radius");
        requirePositive(dynamiteFuse, "Dynamite fuse");
        requirePositive(c4Radius, "C4 radius");
        requirePositive(c4Fuse, "C4 fuse");
        requirePositive(nukeRadius, "Nuke radius");
        requirePositive(nukeFuse, "Nuke fuse");
        requirePositive(martyrdomRadius, "Martyrdom radius");
        requireRange(martyrdomDamage, 0.0D, 1_000.0D, "Martyrdom damage");
    }

    public static EngineerSettings from(ClassConfig config) {
        ClassConfig checked = Objects.requireNonNull(config, "config");
        return new EngineerSettings(
                seconds(checked, "bunker-buster.cooldown-seconds", 30.0D, 0.0D, 3_600.0D),
                checked.decimal("bunker-buster.throw-velocity", 0.75D, 0.0D, 10.0D),
                checked.integer("bunker-buster.fuse-particle-period-ticks", 2, 1, 1_200),
                checked.decimal("bunker-buster.player-damage", 6.0D, 0.0D, 1_000.0D),
                checked.decimal("bunker-buster.dynamite.radius-blocks", 2.2D, 0.1D, 128.0D),
                seconds(checked, "bunker-buster.dynamite.fuse-seconds", 0.95D, 0.05D, 300.0D),
                checked.decimal("bunker-buster.c4.radius-blocks", 3.5D, 0.1D, 128.0D),
                seconds(checked, "bunker-buster.c4.fuse-seconds", 6.0D, 0.05D, 300.0D),
                checked.decimal("bunker-buster.nuke.radius-blocks", 10.0D, 0.1D, 128.0D),
                seconds(checked, "bunker-buster.nuke.fuse-seconds", 10.0D, 0.05D, 300.0D),
                checked.decimal("martyrdom.radius-blocks", 5.0D, 0.1D, 128.0D),
                checked.decimal("martyrdom.damage", 2.0D, 0.0D, 1_000.0D));
    }

    double radius(EngineerChargeType type) {
        return switch (Objects.requireNonNull(type, "type")) {
            case DYNAMITE -> dynamiteRadius;
            case C4 -> c4Radius;
            case NUKE -> nukeRadius;
        };
    }

    Duration fuse(EngineerChargeType type) {
        return switch (Objects.requireNonNull(type, "type")) {
            case DYNAMITE -> dynamiteFuse;
            case C4 -> c4Fuse;
            case NUKE -> nukeFuse;
        };
    }

    private static Duration seconds(
            ClassConfig config,
            String key,
            double defaultSeconds,
            double minimumSeconds,
            double maximumSeconds
    ) {
        return config.seconds(
                key,
                Duration.ofNanos(Math.round(defaultSeconds * 1_000_000_000.0D)),
                Duration.ofNanos(Math.round(minimumSeconds * 1_000_000_000.0D)),
                Duration.ofNanos(Math.round(maximumSeconds * 1_000_000_000.0D)));
    }

    private static void requirePositive(double value, String name) {
        if (!Double.isFinite(value) || value <= 0.0D) {
            throw new IllegalArgumentException(name + " must be finite and positive");
        }
    }

    private static void requireRange(double value, double minimum, double maximum, String name) {
        if (!Double.isFinite(value) || value < minimum || value > maximum) {
            throw new IllegalArgumentException(name + " must be between " + minimum + " and " + maximum);
        }
    }

    private static void requirePositive(Duration value, String name) {
        Duration checked = Objects.requireNonNull(value, name);
        if (checked.isZero() || checked.isNegative()) {
            throw new IllegalArgumentException(name + " must be positive");
        }
    }

    private static void requireNonNegative(Duration value, String name) {
        if (Objects.requireNonNull(value, name).isNegative()) {
            throw new IllegalArgumentException(name + " cannot be negative");
        }
    }
}
