package me.jadehypixel.annihilation.classes.impl.riftwalker;

import me.jadehypixel.annihilation.nexus.NexusSnapshot;
import org.bukkit.Location;

import java.time.Duration;
import java.util.Collection;
import java.util.Objects;

final class RiftWalkerRules {
    private RiftWalkerRules() {
    }

    static boolean isInsideRift(Location origin, Location current, double radius) {
        Location checkedOrigin = Objects.requireNonNull(origin, "origin");
        Location checkedCurrent = Objects.requireNonNull(current, "current");
        return checkedOrigin.getWorld() != null
                && checkedOrigin.getWorld().equals(checkedCurrent.getWorld())
                && checkedOrigin.distanceSquared(checkedCurrent) <= radius * radius;
    }

    static boolean isNearAnyNexus(
            Location location,
            Collection<NexusSnapshot> nexuses,
            double horizontalRadius
    ) {
        Location checked = Objects.requireNonNull(location, "location");
        double radiusSquared = horizontalRadius * horizontalRadius;
        return Objects.requireNonNull(nexuses, "nexuses").stream()
                .map(NexusSnapshot::nexusLocation)
                .filter(nexus -> Objects.equals(nexus.getWorld(), checked.getWorld()))
                .anyMatch(nexus -> horizontalDistanceSquared(nexus, checked) <= radiusSquared);
    }

    static Duration cooldown(Duration perTraveler, int transportedPlayers) {
        if (transportedPlayers <= 0) {
            throw new IllegalArgumentException("Transported player count must be positive");
        }
        return Objects.requireNonNull(perTraveler, "perTraveler")
                .multipliedBy(transportedPlayers);
    }

    private static double horizontalDistanceSquared(Location first, Location second) {
        double x = first.getX() - second.getX();
        double z = first.getZ() - second.getZ();
        return x * x + z * z;
    }
}
