package me.jadehypixel.annihilation.nexus;

import me.jadehypixel.annihilation.team.TeamId;
import org.bukkit.Location;

import java.util.Objects;
import java.util.Optional;

/** Immutable class-facing view of one team's current Nexus and safe Warp destination. */
public record NexusSnapshot(
        TeamId team,
        Location nexusLocation,
        Location warpDestination,
        Location riftEnemyLanding,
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
        if (riftEnemyLanding != null) {
            riftEnemyLanding = checkedLocation(riftEnemyLanding, "Rift enemy landing");
            if (!nexusLocation.getWorld().equals(riftEnemyLanding.getWorld())) {
                throw new IllegalArgumentException(
                        "Nexus location and Rift enemy landing must be in the same world");
            }
        }
        if (currentHealth < 0) {
            throw new IllegalArgumentException("Current Nexus health cannot be negative");
        }
        if (baselineHealth <= 0) {
            throw new IllegalArgumentException("Baseline Nexus health must be positive");
        }
    }

    public NexusSnapshot(
            TeamId team,
            Location nexusLocation,
            Location warpDestination,
            int currentHealth,
            int baselineHealth
    ) {
        this(team, nexusLocation, warpDestination, null, currentHealth, baselineHealth);
    }

    @Override
    public Location nexusLocation() {
        return nexusLocation.clone();
    }

    @Override
    public Location warpDestination() {
        return warpDestination.clone();
    }

    @Override
    public Location riftEnemyLanding() {
        return riftEnemyLanding == null ? null : riftEnemyLanding.clone();
    }

    public Optional<Location> configuredRiftEnemyLanding() {
        return Optional.ofNullable(riftEnemyLanding()).map(Location::clone);
    }

    private static Location checkedLocation(Location location, String name) {
        Location copy = Objects.requireNonNull(location, name).clone();
        if (copy.getWorld() == null) {
            throw new IllegalArgumentException(name + " has no world");
        }
        return copy;
    }
}
