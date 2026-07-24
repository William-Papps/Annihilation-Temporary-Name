package me.jadehypixel.annihilation.classes.impl.succubus;

final class SuccubusRules {
    private SuccubusRules() {
    }

    static boolean canExecute(
            double currentHealth,
            double maximumHealth,
            double executeFraction
    ) {
        validateHealth(currentHealth, maximumHealth);
        if (!Double.isFinite(executeFraction)
                || executeFraction < 0.0D
                || executeFraction > 1.0D) {
            throw new IllegalArgumentException("executeFraction must be between zero and one");
        }
        return currentHealth <= maximumHealth * executeFraction;
    }

    static double transferredHealth(
            double currentHealth,
            double maximumHealth,
            double transferAmount
    ) {
        validateHealth(currentHealth, maximumHealth);
        if (!Double.isFinite(transferAmount) || transferAmount < 0.0D) {
            throw new IllegalArgumentException("transferAmount must be finite and non-negative");
        }
        return Math.min(maximumHealth, currentHealth + transferAmount);
    }

    private static void validateHealth(double currentHealth, double maximumHealth) {
        if (!Double.isFinite(maximumHealth) || maximumHealth <= 0.0D) {
            throw new IllegalArgumentException("maximumHealth must be finite and positive");
        }
        if (!Double.isFinite(currentHealth)
                || currentHealth < 0.0D
                || currentHealth > maximumHealth) {
            throw new IllegalArgumentException(
                    "currentHealth must be finite and within maximumHealth");
        }
    }
}
