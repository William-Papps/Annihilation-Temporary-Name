package me.jadehypixel.annihilation.classes.impl.wizard;

import org.bukkit.Location;
import org.bukkit.util.Vector;

import java.util.Objects;

final class WizardRules {
    private static final double EPSILON = 1.0E-12D;

    private WizardRules() {
    }

    static boolean isInsideRadius(Location impact, Location target, double radius) {
        Location checkedImpact = Objects.requireNonNull(impact, "impact");
        Location checkedTarget = Objects.requireNonNull(target, "target");
        if (radius < 0.0D || !Double.isFinite(radius)
                || checkedImpact.getWorld() == null
                || !checkedImpact.getWorld().equals(checkedTarget.getWorld())) {
            return false;
        }
        return checkedImpact.distanceSquared(checkedTarget) <= radius * radius + EPSILON;
    }

    static boolean targetsEnemy(WizardSpell spell, boolean enemies, boolean movementImmune) {
        WizardSpell checked = Objects.requireNonNull(spell, "spell");
        if (!enemies) {
            return false;
        }
        return checked != WizardSpell.WHIRLWIND || !movementImmune;
    }

    static Vector whirlwindVelocity(
            Vector impact,
            Vector target,
            double horizontalVelocity,
            double verticalVelocity
    ) {
        Vector horizontal = Objects.requireNonNull(target, "target").clone()
                .subtract(Objects.requireNonNull(impact, "impact"))
                .setY(0.0D);
        if (horizontal.lengthSquared() > EPSILON) {
            horizontal.normalize().multiply(horizontalVelocity);
        } else {
            horizontal.zero();
        }
        return horizontal.setY(verticalVelocity);
    }
}
