package me.jadehypixel.annihilation.classes.impl.sniper;

final class SniperRules {
    private SniperRules() {
    }

    static boolean isFullyDrawn(float force, double requiredForce) {
        return Float.isFinite(force) && force >= requiredForce;
    }

    static int durabilityCost(
            boolean infinity,
            int unbreakingLevel,
            SniperSettings settings
    ) {
        int base = infinity
                ? settings.infinityDurabilityCost()
                : settings.standardDurabilityCost();
        int minimum = infinity
                ? settings.infinityMinimumDurabilityCost()
                : settings.standardMinimumDurabilityCost();
        return Math.max(minimum, base - Math.max(0, unbreakingLevel));
    }

    static double adjustedBaseDamage(double original, SniperSettings settings) {
        if (!settings.preserveVanillaDamage()) {
            return original;
        }
        return original / settings.velocityMultiplier();
    }

    static float recoilPitch(float currentPitch, double recoilDegrees) {
        return (float) Math.max(-90.0D, currentPitch - recoilDegrees);
    }
}
