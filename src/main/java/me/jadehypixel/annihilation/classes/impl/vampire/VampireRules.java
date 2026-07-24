package me.jadehypixel.annihilation.classes.impl.vampire;

import org.bukkit.Location;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.util.Vector;

final class VampireRules {
    private VampireRules() {
    }

    static boolean isDirectMelee(EntityDamageEvent.DamageCause cause) {
        return cause == EntityDamageEvent.DamageCause.ENTITY_ATTACK
                || cause == EntityDamageEvent.DamageCause.ENTITY_SWEEP_ATTACK;
    }

    static double drainChance(boolean daytime, VampireSettings settings) {
        return daytime ? settings.daytimeDrainChance() : settings.nighttimeDrainChance();
    }

    static boolean withinBloodSense(
            Location origin,
            Location target,
            double horizontalRange,
            double verticalRange
    ) {
        if (origin.getWorld() == null || !origin.getWorld().equals(target.getWorld())) {
            return false;
        }
        double x = target.getX() - origin.getX();
        double z = target.getZ() - origin.getZ();
        return Math.abs(target.getY() - origin.getY()) <= verticalRange
                && x * x + z * z <= horizontalRange * horizontalRange;
    }

    static boolean isBehindTarget(
            Location caster,
            Location target,
            double maximumRearAngleDegrees
    ) {
        if (!Double.isFinite(maximumRearAngleDegrees)
                || maximumRearAngleDegrees < 0.0D
                || maximumRearAngleDegrees > 180.0D) {
            throw new IllegalArgumentException(
                    "maximumRearAngleDegrees must be between 0 and 180");
        }
        Vector targetForward = horizontalDirection(target);
        Vector targetToCaster = caster.toVector().subtract(target.toVector()).setY(0.0D);
        if (targetToCaster.lengthSquared() == 0.0D) {
            return false;
        }
        double dot = targetForward.dot(targetToCaster.normalize());
        double maximumDot = -Math.cos(Math.toRadians(maximumRearAngleDegrees));
        return dot <= maximumDot;
    }

    static Vector horizontalDirection(Location location) {
        double yawRadians = Math.toRadians(location.getYaw());
        return new Vector(-Math.sin(yawRadians), 0.0D, Math.cos(yawRadians));
    }
}
