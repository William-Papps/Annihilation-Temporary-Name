package me.jadehypixel.annihilation.classes.impl.sniper;

import me.jadehypixel.annihilation.classes.config.ClassConfig;

import java.util.Objects;

public record SniperSettings(
        double fullDrawForce,
        double velocityMultiplier,
        double maximumRangeBlocks,
        double recoilPitchDegrees,
        int standardDurabilityCost,
        int standardMinimumDurabilityCost,
        int infinityDurabilityCost,
        int infinityMinimumDurabilityCost,
        boolean preserveVanillaDamage
) {
    public SniperSettings {
        if (!Double.isFinite(fullDrawForce) || fullDrawForce <= 0.0D || fullDrawForce > 1.0D) {
            throw new IllegalArgumentException("Full-draw force must be between zero and one");
        }
        requirePositive(velocityMultiplier, "Velocity multiplier");
        requirePositive(maximumRangeBlocks, "Maximum range");
        if (!Double.isFinite(recoilPitchDegrees)
                || recoilPitchDegrees < 0.0D
                || recoilPitchDegrees > 90.0D) {
            throw new IllegalArgumentException("Recoil pitch must be between zero and 90 degrees");
        }
        requirePositive(standardDurabilityCost, "Standard durability cost");
        requirePositive(standardMinimumDurabilityCost, "Standard minimum durability cost");
        requirePositive(infinityDurabilityCost, "Infinity durability cost");
        requirePositive(infinityMinimumDurabilityCost, "Infinity minimum durability cost");
        if (standardMinimumDurabilityCost > standardDurabilityCost) {
            throw new IllegalArgumentException("Standard minimum durability cost cannot exceed its base cost");
        }
        if (infinityMinimumDurabilityCost > infinityDurabilityCost) {
            throw new IllegalArgumentException("Infinity minimum durability cost cannot exceed its base cost");
        }
    }

    public static SniperSettings from(ClassConfig config) {
        ClassConfig checked = Objects.requireNonNull(config, "config");
        return new SniperSettings(
                checked.decimal("shot.full-draw-force", 1.0D, 0.01D, 1.0D),
                checked.decimal("shot.velocity-multiplier", 2.5D, 0.01D, 100.0D),
                checked.decimal("shot.maximum-range-blocks", 113.0D, 1.0D, 10_000.0D),
                checked.decimal("shot.recoil-pitch-degrees", 2.0D, 0.0D, 90.0D),
                checked.integer("durability.standard-cost", 5, 1, 10_000),
                checked.integer("durability.standard-minimum", 2, 1, 10_000),
                checked.integer("durability.infinity-cost", 10, 1, 10_000),
                checked.integer("durability.infinity-minimum", 7, 1, 10_000),
                checked.bool("shot.preserve-vanilla-damage", true));
    }

    private static void requirePositive(double value, String name) {
        if (!Double.isFinite(value) || value <= 0.0D) {
            throw new IllegalArgumentException(name + " must be finite and positive");
        }
    }

    private static void requirePositive(int value, String name) {
        if (value <= 0) {
            throw new IllegalArgumentException(name + " must be positive");
        }
    }
}
