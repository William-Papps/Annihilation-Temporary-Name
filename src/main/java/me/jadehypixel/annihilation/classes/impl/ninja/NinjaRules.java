package me.jadehypixel.annihilation.classes.impl.ninja;

import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.util.Vector;

import java.util.Objects;

final class NinjaRules {
    private NinjaRules() {
    }

    static boolean canThrow(int carriedShurikenItems) {
        return carriedShurikenItems > 1;
    }

    static double spreadAngleDegrees(int projectileIndex, int projectileCount, double spreadDegrees) {
        if (projectileCount <= 0) {
            throw new IllegalArgumentException("Projectile count must be positive");
        }
        if (projectileIndex < 0 || projectileIndex >= projectileCount) {
            throw new IllegalArgumentException("Projectile index is outside the volley");
        }
        if (projectileCount == 1) {
            return 0.0D;
        }
        return -spreadDegrees + 2.0D * spreadDegrees * projectileIndex / (projectileCount - 1);
    }

    static Vector knockback(
            Vector projectileVelocity,
            NinjaShurikenMode mode,
            NinjaSettings settings
    ) {
        Vector horizontal = Objects.requireNonNull(projectileVelocity, "projectileVelocity")
                .clone().setY(0.0D);
        if (horizontal.lengthSquared() > 0.0D) {
            horizontal.normalize();
        }
        double strength = Objects.requireNonNull(mode, "mode") == NinjaShurikenMode.PHYSICAL
                ? settings.physicalKnockback()
                : settings.magicKnockback();
        return horizontal.multiply(strength).setY(settings.shurikenVerticalKnockback());
    }

    static PotionEffect stackedEffect(
            PotionEffect current,
            PotionEffectType type,
            int amplifier,
            int addedTicks
    ) {
        Objects.requireNonNull(type, "type");
        if (amplifier < 0) {
            throw new IllegalArgumentException("Amplifier cannot be negative");
        }
        if (addedTicks <= 0) {
            throw new IllegalArgumentException("Added ticks must be positive");
        }
        if (current != null && current.getType().equals(type)) {
            if (current.getAmplifier() > amplifier || current.isInfinite()) {
                return current;
            }
            if (current.getAmplifier() == amplifier) {
                return new PotionEffect(
                        type,
                        Math.addExact(current.getDuration(), addedTicks),
                        amplifier,
                        current.isAmbient(),
                        current.hasParticles(),
                        current.hasIcon(),
                        current.getHiddenPotionEffect());
            }
        }
        return new PotionEffect(type, addedTicks, amplifier, false, true, true);
    }
}
