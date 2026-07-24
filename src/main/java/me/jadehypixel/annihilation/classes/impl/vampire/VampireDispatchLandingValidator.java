package me.jadehypixel.annihilation.classes.impl.vampire;

import org.bukkit.Location;
import org.bukkit.entity.Player;

import java.util.Optional;

@FunctionalInterface
interface VampireDispatchLandingValidator {
    Optional<Location> destination(Player vampire, Player target, double behindDistance);

    static VampireDispatchLandingValidator paper() {
        return VampireDispatchLandingValidator::findDestination;
    }

    private static Optional<Location> findDestination(
            Player vampire,
            Player target,
            double behindDistance
    ) {
        Location destination = target.getLocation().clone().subtract(
                VampireRules.horizontalDirection(target.getLocation()).multiply(behindDistance));
        Location vampireView = vampire.getLocation();
        destination.setYaw(vampireView.getYaw());
        destination.setPitch(vampireView.getPitch());
        boolean feetSolid = destination.getBlock().getType().isSolid();
        boolean headSolid = destination.clone().add(0.0D, 1.0D, 0.0D)
                .getBlock().getType().isSolid();
        return feetSolid || headSolid ? Optional.empty() : Optional.of(destination);
    }
}
