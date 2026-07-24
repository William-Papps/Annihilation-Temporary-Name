package me.jadehypixel.annihilation.classes.impl.berserker;

final class BerserkerRules {
    private BerserkerRules() {
    }

    static int afterKill(int currentHealth, boolean meleeKill, BerserkerSettings settings) {
        int current = Math.max(settings.baselineHealth(), currentHealth);
        if (current >= settings.maximumHealth()) {
            return settings.maximumHealth();
        }
        if (current < settings.fullHeartThresholdHealth()) {
            return Math.min(
                    settings.fullHeartThresholdHealth(),
                    current + settings.fullHeartKillGain());
        }
        if (!meleeKill) {
            return current;
        }
        return Math.min(settings.maximumHealth(), current + settings.halfHeartKillGain());
    }

    static int afterDeath(int currentHealth, BerserkerSettings settings) {
        return Math.max(settings.baselineHealth(), currentHealth - settings.deathLoss());
    }

    static double armorDamageMultiplier(
            double attackerArmor,
            double victimArmor,
            BerserkerSettings settings
    ) {
        double maximum = settings.maximumArmorPoints();
        double attacker = Math.clamp(attackerArmor, 0.0D, maximum);
        double victim = Math.clamp(victimArmor, 0.0D, maximum);
        double difference = victim - attacker;
        if (difference <= 0.0D) {
            return 1.0D;
        }
        return 1.0D + difference / settings.armorDifferenceDivisor();
    }
}
