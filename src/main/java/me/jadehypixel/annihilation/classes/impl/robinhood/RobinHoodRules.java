package me.jadehypixel.annihilation.classes.impl.robinhood;

import org.bukkit.potion.PotionEffectTypeCategory;

final class RobinHoodRules {
    private RobinHoodRules() {
    }

    static double retainedHealth(double currentHealth, double maximumHealth) {
        if (!Double.isFinite(currentHealth) || !Double.isFinite(maximumHealth)
                || currentHealth <= 0.0D || maximumHealth <= 0.0D) {
            throw new IllegalArgumentException("Steed health must be finite and positive");
        }
        return Math.min(currentHealth, maximumHealth);
    }

    static boolean isNegativeEffect(PotionEffectTypeCategory category) {
        return category == PotionEffectTypeCategory.HARMFUL;
    }
}
