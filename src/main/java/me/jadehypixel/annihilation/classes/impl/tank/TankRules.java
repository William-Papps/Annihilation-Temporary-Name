package me.jadehypixel.annihilation.classes.impl.tank;

import org.bukkit.event.entity.EntityDamageEvent;

final class TankRules {
    private TankRules() {
    }

    static boolean bypassesDefensiveStance(EntityDamageEvent.DamageCause cause) {
        return cause == EntityDamageEvent.DamageCause.FALL
                || cause == EntityDamageEvent.DamageCause.VOID
                || cause == EntityDamageEvent.DamageCause.KILL
                || cause == EntityDamageEvent.DamageCause.WORLD_BORDER;
    }

    static double staminaDrain(double finalDamage, TankSettings settings) {
        if (!Double.isFinite(finalDamage) || finalDamage < 0.0D) {
            throw new IllegalArgumentException("Final damage must be finite and non-negative");
        }
        return Math.max(
                settings.minimumStaminaDrain(),
                finalDamage * settings.damageToStaminaScale());
    }

    static double recoverStamina(double current, TankSettings settings) {
        if (!Double.isFinite(current) || current < 0.0D) {
            throw new IllegalArgumentException("Current stamina must be finite and non-negative");
        }
        return Math.min(
                settings.maximumStamina(),
                current + settings.staminaRecoveryPerSecond() / 20.0D);
    }
}
