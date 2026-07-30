package me.jadehypixel.annihilation.classes.impl.scorpio;

import org.bukkit.Location;
import org.bukkit.util.Vector;

import java.util.List;
import java.util.Optional;

@FunctionalInterface
interface ScorpioLandingValidator {
    Optional<Location> destination(Location launchLocation, double distanceBlocks);

    static ScorpioLandingValidator paper() {
        return ScorpioLandingValidator::findDestination;
    }

    private static Optional<Location> findDestination(
            Location launchLocation,
            double distanceBlocks
    ) {
        Location origin = launchLocation.clone();
        double yawRadians = Math.toRadians(origin.getYaw());
        Vector forward = new Vector(
                -Math.sin(yawRadians),
                0.0D,
                Math.cos(yawRadians));
        Location destination = origin.clone().add(forward.multiply(distanceBlocks));
        destination.setYaw(origin.getYaw());
        destination.setPitch(0.0F);
        boolean first = destination.getBlock().getType().isSolid();
        boolean second = destination.clone().add(0.0D, 1.0D, 0.0D)
                .getBlock().getType().isSolid();
        boolean third = destination.clone().add(0.0D, 2.0D, 0.0D)
                .getBlock().getType().isSolid();
        return ScorpioLandingRules.hasThreeNonSolidBlocks(
                List.of(first, second, third))
                ? Optional.of(destination)
                : Optional.empty();
    }
}
