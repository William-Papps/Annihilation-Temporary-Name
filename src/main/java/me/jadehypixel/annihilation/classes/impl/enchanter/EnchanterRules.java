package me.jadehypixel.annihilation.classes.impl.enchanter;

import org.bukkit.Location;

import java.util.Objects;

final class EnchanterRules {
    private static final double ROUNDING_EPSILON = 1.0E-9D;

    private EnchanterRules() {
    }

    static boolean isWithinAura(Location source, Location target, double radius) {
        Location checkedSource = Objects.requireNonNull(source, "source");
        Location checkedTarget = Objects.requireNonNull(target, "target");
        if (!Double.isFinite(radius) || radius < 0.0D) {
            throw new IllegalArgumentException("Radius must be finite and non-negative");
        }
        return checkedSource.getWorld() != null
                && checkedSource.getWorld().equals(checkedTarget.getWorld())
                && checkedSource.distanceSquared(checkedTarget) <= radius * radius;
    }

    static ShieldResult shield(
            double currentHealth,
            double finalDamage,
            int availableLevels,
            double healthThreshold,
            double healthPerLevel,
            int maximumLevels
    ) {
        requireFiniteNonNegative(currentHealth, "Current health");
        requireFiniteNonNegative(finalDamage, "Final damage");
        requireFiniteNonNegative(healthThreshold, "Health threshold");
        if (!Double.isFinite(healthPerLevel) || healthPerLevel <= 0.0D) {
            throw new IllegalArgumentException("Health per level must be positive and finite");
        }
        if (availableLevels < 0 || maximumLevels <= 0) {
            throw new IllegalArgumentException("Level counts are outside the supported range");
        }
        if (finalDamage == 0.0D || availableLevels == 0) {
            return ShieldResult.unchanged(finalDamage);
        }

        double damageBeforeThreshold = Math.max(0.0D, currentHealth - healthThreshold);
        double protectableDamage = Math.max(0.0D, finalDamage - damageBeforeThreshold);
        if (protectableDamage <= ROUNDING_EPSILON) {
            return ShieldResult.unchanged(finalDamage);
        }

        int usableLevels = Math.min(availableLevels, maximumLevels);
        double protectedDamage = Math.min(
                protectableDamage, usableLevels * healthPerLevel);
        int consumedLevels = Math.min(
                usableLevels,
                (int) Math.ceil(protectedDamage / healthPerLevel - ROUNDING_EPSILON));
        return new ShieldResult(
                Math.max(0.0D, finalDamage - protectedDamage),
                protectedDamage,
                consumedLevels);
    }

    private static void requireFiniteNonNegative(double value, String name) {
        if (!Double.isFinite(value) || value < 0.0D) {
            throw new IllegalArgumentException(name + " must be finite and non-negative");
        }
    }

    record ShieldResult(double finalDamage, double protectedDamage, int consumedLevels) {
        ShieldResult {
            requireFiniteNonNegative(finalDamage, "Final damage");
            requireFiniteNonNegative(protectedDamage, "Protected damage");
            if (consumedLevels < 0) {
                throw new IllegalArgumentException("Consumed levels cannot be negative");
            }
        }

        static ShieldResult unchanged(double finalDamage) {
            return new ShieldResult(finalDamage, 0.0D, 0);
        }
    }
}
