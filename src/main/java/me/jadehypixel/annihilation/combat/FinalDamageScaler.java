package me.jadehypixel.annihilation.combat;

import org.bukkit.event.entity.EntityDamageEvent;

import java.util.Objects;

/**
 * Scales post-mitigation damage while still letting Bukkit deliver it through absorption first.
 */
public final class FinalDamageScaler {
    private static final int SEARCH_STEPS = 40;

    private FinalDamageScaler() {
    }

    public static void add(EntityDamageEvent event, double finalDamage) {
        EntityDamageEvent checked = Objects.requireNonNull(event, "event");
        if (!Double.isFinite(finalDamage) || finalDamage < 0.0D) {
            throw new IllegalArgumentException("finalDamage must be finite and non-negative");
        }
        if (finalDamage == 0.0D) {
            return;
        }
        double originalFinal = checked.getFinalDamage();
        if (originalFinal <= 0.0D) {
            return;
        }
        multiply(checked, (originalFinal + finalDamage) / originalFinal);
    }

    public static void multiply(EntityDamageEvent event, double multiplier) {
        EntityDamageEvent checked = Objects.requireNonNull(event, "event");
        if (!Double.isFinite(multiplier) || multiplier < 0.0D) {
            throw new IllegalArgumentException("multiplier must be finite and non-negative");
        }
        double originalFinal = checked.getFinalDamage();
        if (originalFinal <= 0.0D || multiplier == 1.0D) {
            return;
        }
        if (multiplier == 0.0D) {
            checked.setDamage(0.0D);
            return;
        }

        double targetFinal = originalFinal * multiplier;
        double lower = 0.0D;
        double upper = Math.max(checked.getDamage() * multiplier, targetFinal);
        checked.setDamage(upper);
        while (checked.getFinalDamage() < targetFinal && Double.isFinite(upper * 2.0D)) {
            upper *= 2.0D;
            checked.setDamage(upper);
        }

        for (int step = 0; step < SEARCH_STEPS; step++) {
            double middle = (lower + upper) * 0.5D;
            checked.setDamage(middle);
            if (checked.getFinalDamage() < targetFinal) {
                lower = middle;
            } else {
                upper = middle;
            }
        }

        checked.setDamage(lower);
        double lowerDifference = Math.abs(checked.getFinalDamage() - targetFinal);
        checked.setDamage(upper);
        double upperDifference = Math.abs(checked.getFinalDamage() - targetFinal);
        checked.setDamage(lowerDifference < upperDifference ? lower : upper);
    }
}
