package me.jadehypixel.annihilation.map;

import me.jadehypixel.annihilation.team.TeamId;

import java.util.List;
import java.util.Objects;

/** Verified per-team anchors and protected regions for one map. */
public record TeamMapDefinition(
        TeamId team,
        MapPoint spawn,
        MapPoint defenderSpawn,
        MapPoint riftEnemyLanding,
        MapBlockPosition nexus,
        List<MapRegion> protectedRegions
) {
    public TeamMapDefinition {
        Objects.requireNonNull(team, "team");
        Objects.requireNonNull(spawn, "spawn");
        Objects.requireNonNull(defenderSpawn, "defenderSpawn");
        Objects.requireNonNull(riftEnemyLanding, "riftEnemyLanding");
        Objects.requireNonNull(nexus, "nexus");
        protectedRegions = List.copyOf(Objects.requireNonNull(
                protectedRegions, "protectedRegions"));
        if (protectedRegions.isEmpty()) {
            throw new IllegalArgumentException("Every configured team needs a protected region");
        }
    }

    public TeamMapDefinition(
            TeamId team,
            MapPoint spawn,
            MapBlockPosition nexus,
            List<MapRegion> protectedRegions
    ) {
        this(team, spawn, spawn, spawn, nexus, protectedRegions);
    }

    public boolean isProtected(int x, int y, int z) {
        return protectedRegions.stream().anyMatch(region -> region.contains(x, y, z));
    }
}
