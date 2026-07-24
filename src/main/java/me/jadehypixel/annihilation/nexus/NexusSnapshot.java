package me.jadehypixel.annihilation.nexus;

import me.jadehypixel.annihilation.team.TeamId;
import org.bukkit.Location;

import java.util.Objects;

/** Immutable class-facing view of one team's current Nexus and safe Warp destination. */
public record NexusSnapshot(
        TeamId team,
        Location nexusLocation,
        Location warpDestination,
        int currentHealth,
        int baselineHealth
) {
    public NexusSnapshot {
        team = Objects.requireNonNull(team, "team");
        nexusLocation = checkedLocation(nexusLocation, "Nexus location");
        warpDestination = checkedLocation(warpDestination, "Warp destination");
        if (!nexusLocation.getWorld().equals(warpDestination.getWorld())) {
            throw new IllegalArgumentException(
                    "Nexus location and Warp destination must be in the same world");
        }
        if (currentHealth < 0) {
            throw new IllegalArgumentException("Current Nexus health cannot be negative");
        }
        if (baselineHealth <= 0) {
            throw new IllegalArgumentException("Baseline Nexus health must be positive");
        }
    }

    @Override
    public Location nexusLocation() {
        return nexusLocation.clone();
    }

    @Override
    public Location warpDestination() {
        return warpDestination.clone();
    }

    private static Location checkedLocation(Location location, String name) {
        Location copy = Objects.requireNonNull(location, name).clone();
        if (copy.getWorld() == null) {
            throw new IllegalArgumentException(name + " has no world");
        }
        return copy;
    }
}
