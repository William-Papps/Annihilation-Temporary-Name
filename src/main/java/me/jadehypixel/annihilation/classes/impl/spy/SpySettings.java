package me.jadehypixel.annihilation.classes.impl.spy;

import me.jadehypixel.annihilation.classes.config.ClassConfig;

import java.time.Duration;
import java.util.Objects;

public record SpySettings(
        Duration vanishCharge,
        double vanishMovementRadius,
        double backstabBonusDamage,
        double backstabMaximumRearAngleDegrees,
        Duration fleeDuration,
        Duration fleeCooldown,
        double fleeEnemyNexusRadius,
        double cloneTargetRange,
        double cloneMovementPerTick,
        double clonePunchRange,
        long clonePulseTicks
) {
    public SpySettings {
        requirePositive(vanishCharge, "Vanish charge");
        requireRange(vanishMovementRadius, 0.0D, 64.0D, "Vanish movement radius");
        requireRange(backstabBonusDamage, 0.0D, 100.0D, "Backstab bonus damage");
        requireRange(backstabMaximumRearAngleDegrees, 0.0D, 180.0D,
                "Backstab maximum rear angle");
        requirePositive(fleeDuration, "Flee duration");
        requireNonNegative(fleeCooldown, "Flee cooldown");
        requireRange(fleeEnemyNexusRadius, 0.0D, 256.0D, "Flee enemy Nexus radius");
        requireRange(cloneTargetRange, 0.1D, 256.0D, "Clone target range");
        requireRange(cloneMovementPerTick, 0.0D, 10.0D, "Clone movement per tick");
        requireRange(clonePunchRange, 0.0D, 16.0D, "Clone punch range");
        if (clonePulseTicks < 1L || clonePulseTicks > 1_200L) {
            throw new IllegalArgumentException("Clone pulse ticks must be between 1 and 1200");
        }
    }

    public static SpySettings from(ClassConfig config) {
        ClassConfig checked = Objects.requireNonNull(config, "config");
        return new SpySettings(
                seconds(checked, "vanish.charge-seconds", 2.0D, 0.05D, 60.0D),
                checked.decimal("vanish.movement-radius-blocks", 3.0D, 0.0D, 64.0D),
                checked.decimal("backstab.bonus-damage", 1.0D, 0.0D, 100.0D),
                checked.decimal("backstab.maximum-rear-angle-degrees", 60.0D, 0.0D, 180.0D),
                seconds(checked, "flee.duration-seconds", 6.0D, 0.05D, 300.0D),
                seconds(checked, "flee.cooldown-seconds", 40.0D, 0.0D, 3_600.0D),
                checked.decimal("flee.enemy-nexus-radius-blocks", 20.0D, 0.0D, 256.0D),
                checked.decimal("flee.clone-target-range-blocks", 16.0D, 0.1D, 256.0D),
                checked.decimal("flee.clone-movement-per-tick", 0.15D, 0.0D, 10.0D),
                checked.decimal("flee.clone-punch-range-blocks", 2.5D, 0.0D, 16.0D),
                checked.integer("flee.clone-pulse-ticks", 20, 1, 1_200));
    }

    int vanishChargeTicks() {
        return durationTicks(vanishCharge);
    }

    int fleeDurationTicks() {
        return durationTicks(fleeDuration);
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

    private static int durationTicks(Duration duration) {
        long nanos = duration.toNanos();
        return Math.toIntExact(Math.max(1L, Math.addExact(nanos, 49_999_999L) / 50_000_000L));
    }

    private static void requirePositive(Duration duration, String name) {
        Duration checked = Objects.requireNonNull(duration, name);
        if (checked.isZero() || checked.isNegative()) {
            throw new IllegalArgumentException(name + " must be positive");
        }
    }

    private static void requireNonNegative(Duration duration, String name) {
        if (Objects.requireNonNull(duration, name).isNegative()) {
            throw new IllegalArgumentException(name + " cannot be negative");
        }
    }

    private static void requireRange(double value, double minimum, double maximum, String name) {
        if (!Double.isFinite(value) || value < minimum || value > maximum) {
            throw new IllegalArgumentException(name + " must be between " + minimum + " and " + maximum);
        }
    }
}
