package me.jadehypixel.annihilation.map;

import me.jadehypixel.annihilation.team.TeamId;

import java.util.List;
import java.util.Objects;
import java.util.random.RandomGenerator;

/** Verified per-team anchors and protected regions for one map. */
public record TeamMapDefinition(
        TeamId team,
        List<MapPoint> spawns,
        MapPoint defenderSpawn,
        MapPoint riftEnemyLanding,
        MapBlockPosition nexus,
        List<MapRegion> protectedRegions
) {
    private static final int MAXIMUM_SPAWNS = 4;

    public TeamMapDefinition {
        Objects.requireNonNull(team, "team");
        spawns = List.copyOf(Objects.requireNonNull(spawns, "spawns"));
        if (spawns.isEmpty() || spawns.size() > MAXIMUM_SPAWNS) {
            throw new IllegalArgumentException(
                    "Every configured team needs between one and four spawns");
        }
        spawns.forEach(spawn -> Objects.requireNonNull(spawn, "spawn"));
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
            MapPoint defenderSpawn,
            MapPoint riftEnemyLanding,
            MapBlockPosition nexus,
            List<MapRegion> protectedRegions
    ) {
        this(
                team,
                List.of(spawn),
                defenderSpawn,
                riftEnemyLanding,
                nexus,
                protectedRegions);
    }

    public TeamMapDefinition(
            TeamId team,
            MapPoint spawn,
            MapBlockPosition nexus,
            List<MapRegion> protectedRegions
    ) {
        this(team, spawn, spawn, spawn, nexus, protectedRegions);
    }

    public MapPoint spawn() {
        return spawns.getFirst();
    }

    public MapPoint randomSpawn(RandomGenerator random) {
        Objects.requireNonNull(random, "random");
        return spawns.get(random.nextInt(spawns.size()));
    }

    public boolean isProtected(int x, int y, int z) {
        return protectedRegions.stream().anyMatch(region -> region.contains(x, y, z));
    }
}
