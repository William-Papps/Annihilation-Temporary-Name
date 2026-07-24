package me.jadehypixel.annihilation.classes.impl.spider;

final class SpiderLandingGraceRules {
    private SpiderLandingGraceRules() {
    }

    static boolean isFatal(double health, double absorption, double finalDamage) {
        requireFiniteNonNegative(health, "health");
        requireFiniteNonNegative(absorption, "absorption");
        requireFiniteNonNegative(finalDamage, "finalDamage");
        return finalDamage >= health + absorption && finalDamage > 0.0D;
    }

    static double survivingHealth(double configuredHealth, double maximumHealth) {
        if (!Double.isFinite(configuredHealth) || configuredHealth <= 0.0D) {
            throw new IllegalArgumentException("configuredHealth must be finite and positive");
        }
        if (!Double.isFinite(maximumHealth) || maximumHealth <= 0.0D) {
            throw new IllegalArgumentException("maximumHealth must be finite and positive");
        }
        return Math.min(configuredHealth, maximumHealth);
    }

    private static void requireFiniteNonNegative(double value, String name) {
        if (!Double.isFinite(value) || value < 0.0D) {
            throw new IllegalArgumentException(name + " must be finite and non-negative");
        }
    }
}
