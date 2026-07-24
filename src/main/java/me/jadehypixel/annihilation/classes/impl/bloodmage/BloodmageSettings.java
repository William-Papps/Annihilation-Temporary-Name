package me.jadehypixel.annihilation.classes.impl.bloodmage;

import me.jadehypixel.annihilation.classes.config.ClassConfig;

import java.time.Duration;
import java.util.Objects;

public record BloodmageSettings(
        double poisonChance,
        Duration poisonDuration,
        double corruptRadius,
        double corruptMaximumHealthReduction,
        Duration corruptWitherDuration,
        Duration corruptCooldown,
        int terraformHorizontalRadius,
        int terraformVerticalSearch,
        int terraformDepth,
        Duration terraformLifetime,
        Duration terraformCooldown,
        Duration terraformInitialImmunity,
        Duration terraformEffectDuration,
        long terraformPulsePeriodTicks
) {
    public BloodmageSettings {
        requireRange(poisonChance, 0.0D, 1.0D, "Poison chance");
        requirePositive(poisonDuration, "Poison duration");
        requirePositive(corruptRadius, "Corrupt radius");
        requireRange(corruptMaximumHealthReduction, 0.0D, 1_000.0D,
                "Corrupt maximum-health reduction");
        requirePositive(corruptWitherDuration, "Corrupt Wither duration");
        requireNonNegative(corruptCooldown, "Corrupt cooldown");
        requireRange(terraformHorizontalRadius, 1, 64, "Terraform horizontal radius");
        requireRange(terraformVerticalSearch, 0, 64, "Terraform vertical search");
        requireRange(terraformDepth, 1, 64, "Terraform depth");
        requirePositive(terraformLifetime, "Terraform lifetime");
        requireNonNegative(terraformCooldown, "Terraform cooldown");
        requirePositive(terraformInitialImmunity, "Terraform initial immunity");
        requirePositive(terraformEffectDuration, "Terraform effect duration");
        requireRange(terraformPulsePeriodTicks, 1L, 1_200L, "Terraform pulse period");
    }

    public static BloodmageSettings from(ClassConfig config) {
        ClassConfig checked = Objects.requireNonNull(config, "config");
        return new BloodmageSettings(
                checked.probability("poison.chance", 0.33D),
                seconds(checked, "poison.duration-seconds", 2.0D, 0.05D, 300.0D),
                checked.decimal("corrupt.radius-blocks", 5.0D, 0.1D, 128.0D),
                checked.decimal("corrupt.maximum-health-reduction", 4.0D, 0.0D, 1_000.0D),
                seconds(checked, "corrupt.wither-duration-seconds", 5.0D, 0.05D, 300.0D),
                seconds(checked, "corrupt.cooldown-seconds", 60.0D, 0.0D, 3_600.0D),
                checked.integer("terraform.horizontal-radius-blocks", 5, 1, 64),
                checked.integer("terraform.vertical-search-blocks", 3, 0, 64),
                checked.integer("terraform.depth-blocks", 2, 1, 64),
                seconds(checked, "terraform.lifetime-seconds", 20.0D, 0.05D, 3_600.0D),
                seconds(checked, "terraform.cooldown-seconds", 90.0D, 0.0D, 3_600.0D),
                seconds(checked, "terraform.initial-immunity-seconds", 10.0D, 0.05D, 300.0D),
                seconds(checked, "terraform.effect-duration-seconds", 10.0D, 0.05D, 300.0D),
                checked.integer("terraform.pulse-period-ticks", 5, 1, 1_200));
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

    private static void requirePositive(double value, String name) {
        requireRange(value, Double.MIN_VALUE, Double.MAX_VALUE, name);
    }

    private static void requireRange(double value, double minimum, double maximum, String name) {
        if (!Double.isFinite(value) || value < minimum || value > maximum) {
            throw new IllegalArgumentException(name + " must be between " + minimum + " and " + maximum);
        }
    }

    private static void requireRange(long value, long minimum, long maximum, String name) {
        if (value < minimum || value > maximum) {
            throw new IllegalArgumentException(name + " must be between " + minimum + " and " + maximum);
        }
    }
}
