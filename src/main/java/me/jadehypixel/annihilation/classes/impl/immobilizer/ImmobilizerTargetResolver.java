package me.jadehypixel.annihilation.classes.impl.immobilizer;

import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.util.Vector;

import java.util.Comparator;
import java.util.Optional;
import java.util.function.Predicate;

@FunctionalInterface
interface ImmobilizerTargetResolver {
    Optional<Player> findTarget(
            Player caster,
            double range,
            double coneDegrees,
            Predicate<Player> eligible);

    static ImmobilizerTargetResolver forwardCone() {
        return (caster, range, coneDegrees, eligible) -> {
            Vector origin = caster.getEyeLocation().toVector();
            Vector look = caster.getEyeLocation().getDirection().normalize();
            double rangeSquared = range * range;
            double minimumDot = Math.cos(Math.toRadians(coneDegrees / 2.0D));
            return caster.getNearbyEntities(range, range, range).stream()
                    .filter(Player.class::isInstance)
                    .map(Player.class::cast)
                    .filter(eligible)
                    .map(candidate -> candidate(candidate, origin, look))
                    .filter(candidate -> candidate.distanceSquared() <= rangeSquared)
                    .filter(candidate -> candidate.aimDot() >= minimumDot)
                    .max(Comparator.comparingDouble(TargetCandidate::aimDot)
                            .thenComparing(Comparator.comparingDouble(
                                    TargetCandidate::distanceSquared).reversed()))
                    .map(TargetCandidate::player);
        };
    }

    private static TargetCandidate candidate(Player player, Vector origin, Vector look) {
        Vector offset = player.getEyeLocation().toVector().subtract(origin);
        double distanceSquared = offset.lengthSquared();
        double dot = distanceSquared == 0.0D
                ? 1.0D
                : look.dot(offset.clone().normalize());
        return new TargetCandidate(player, distanceSquared, dot);
    }

    record TargetCandidate(Player player, double distanceSquared, double aimDot) {
    }
}
