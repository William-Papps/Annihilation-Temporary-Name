package me.jadehypixel.annihilation.region;

import me.jadehypixel.annihilation.team.TeamId;
import org.bukkit.Location;

import java.util.UUID;

/**
 * Map-backed predicates required by class restrictions.
 */
public interface RegionService {
    boolean isInsidePlayableMap(Location location);

    default boolean isProtectedFor(UUID playerId, Location location) {
        return false;
    }

    default boolean isNearNexus(Location location, TeamId teamId, double radius) {
        return false;
    }

    default boolean isInsideBossArena(Location location) {
        return false;
    }

    static RegionService unrestricted() {
        return location -> true;
    }
}
