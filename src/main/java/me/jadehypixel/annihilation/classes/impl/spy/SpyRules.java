package me.jadehypixel.annihilation.classes.impl.spy;

import me.jadehypixel.annihilation.nexus.NexusSnapshot;
import me.jadehypixel.annihilation.team.TeamId;
import org.bukkit.Location;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.util.Vector;

import java.util.Collection;
import java.util.Objects;

final class SpyRules {
    private SpyRules() {
    }

    static boolean isDirectMelee(EntityDamageEvent.DamageCause cause) {
        return cause == EntityDamageEvent.DamageCause.ENTITY_ATTACK
                || cause == EntityDamageEvent.DamageCause.ENTITY_SWEEP_ATTACK;
    }

    static boolean isBehind(
            Location attacker,
            Location target,
            double maximumRearAngleDegrees
    ) {
        if (!Double.isFinite(maximumRearAngleDegrees)
                || maximumRearAngleDegrees < 0.0D
                || maximumRearAngleDegrees > 180.0D) {
            throw new IllegalArgumentException("maximumRearAngleDegrees must be between 0 and 180");
        }
        Vector targetForward = horizontalDirection(target);
        Vector targetToAttacker = attacker.toVector().subtract(target.toVector()).setY(0.0D);
        if (targetToAttacker.lengthSquared() == 0.0D) {
            return false;
        }
        double maximumDot = -Math.cos(Math.toRadians(maximumRearAngleDegrees));
        return targetForward.dot(targetToAttacker.normalize()) <= maximumDot;
    }

    static boolean withinRadius(Location origin, Location target, double radius) {
        if (origin.getWorld() == null || !origin.getWorld().equals(target.getWorld())) {
            return false;
        }
        return origin.distanceSquared(target) <= radius * radius;
    }

    static boolean isNearEnemyNexus(
            Location location,
            TeamId team,
            Collection<NexusSnapshot> nexuses,
            double radius
    ) {
        Objects.requireNonNull(team, "team");
        return Objects.requireNonNull(nexuses, "nexuses").stream()
                .filter(snapshot -> snapshot.team() != team)
                .anyMatch(snapshot -> withinRadius(location, snapshot.nexusLocation(), radius));
    }

    private static Vector horizontalDirection(Location location) {
        double yawRadians = Math.toRadians(location.getYaw());
        return new Vector(-Math.sin(yawRadians), 0.0D, Math.cos(yawRadians));
    }
}
