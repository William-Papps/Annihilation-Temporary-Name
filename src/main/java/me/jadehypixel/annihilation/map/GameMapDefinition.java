package me.jadehypixel.annihilation.map;

import me.jadehypixel.annihilation.team.TeamId;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

/**
 * Immutable game-facing map contract. A definition may be intentionally partial
 * while coordinates are being verified, but cannot report four-team readiness.
 */
public final class GameMapDefinition {
    private final String id;
    private final String displayName;
    private final String worldName;
    private final MapPoint center;
    private final List<MapRegion> playableRegions;
    private final List<MapRegion> protectedRegions;
    private final int maximumBuildY;
    private final Map<TeamId, TeamMapDefinition> teams;
    private final List<MapPointOfInterest> pointsOfInterest;

    public GameMapDefinition(
            String id,
            String displayName,
            String worldName,
            MapPoint center,
            List<MapRegion> playableRegions,
            List<MapRegion> protectedRegions,
            int maximumBuildY,
            List<TeamMapDefinition> teams,
            List<MapPointOfInterest> pointsOfInterest
    ) {
        this.id = normalizeId(id);
        this.displayName = requireText(displayName, "displayName");
        this.worldName = WorldTemplateInstaller.validateWorldName(worldName);
        this.center = Objects.requireNonNull(center, "center");
        this.playableRegions = List.copyOf(Objects.requireNonNull(
                playableRegions, "playableRegions"));
        if (this.playableRegions.isEmpty()) {
            throw new IllegalArgumentException("A game map needs at least one playable region");
        }
        this.protectedRegions = List.copyOf(Objects.requireNonNull(
                protectedRegions, "protectedRegions"));
        this.maximumBuildY = maximumBuildY;

        EnumMap<TeamId, TeamMapDefinition> indexedTeams = new EnumMap<>(TeamId.class);
        for (TeamMapDefinition team : Objects.requireNonNull(teams, "teams")) {
            TeamMapDefinition previous = indexedTeams.put(
                    Objects.requireNonNull(team, "team").team(), team);
            if (previous != null) {
                throw new IllegalArgumentException("Duplicate map team " + team.team());
            }
        }
        if (indexedTeams.isEmpty()) {
            throw new IllegalArgumentException("A game map needs at least one configured team");
        }
        this.teams = Map.copyOf(indexedTeams);

        List<MapPointOfInterest> checkedPoints = List.copyOf(Objects.requireNonNull(
                pointsOfInterest, "pointsOfInterest"));
        Set<String> pointIds = new HashSet<>();
        for (MapPointOfInterest point : checkedPoints) {
            if (!pointIds.add(point.id())) {
                throw new IllegalArgumentException("Duplicate map point-of-interest ID " + point.id());
            }
            point.owner().ifPresent(owner -> {
                if (!indexedTeams.containsKey(owner)) {
                    throw new IllegalArgumentException(
                            "Point-of-interest " + point.id() + " belongs to an unconfigured team " + owner);
                }
            });
        }
        this.pointsOfInterest = checkedPoints;
    }

    public GameMapDefinition(
            String id,
            String displayName,
            String worldName,
            MapPoint center,
            List<MapRegion> playableRegions,
            int maximumBuildY,
            List<TeamMapDefinition> teams,
            List<MapPointOfInterest> pointsOfInterest
    ) {
        this(
                id,
                displayName,
                worldName,
                center,
                playableRegions,
                List.of(),
                maximumBuildY,
                teams,
                pointsOfInterest);
    }

    public String id() {
        return id;
    }

    public String displayName() {
        return displayName;
    }

    public String worldName() {
        return worldName;
    }

    public MapPoint center() {
        return center;
    }

    public int maximumBuildY() {
        return maximumBuildY;
    }

    public Map<TeamId, TeamMapDefinition> teams() {
        return teams;
    }

    public Optional<TeamMapDefinition> team(TeamId team) {
        return Optional.ofNullable(teams.get(Objects.requireNonNull(team, "team")));
    }

    public TeamMapDefinition requireTeam(TeamId team) {
        return team(team).orElseThrow(() -> new IllegalStateException(
                displayName + " has no verified " + team + " team definition"));
    }

    public boolean containsPlayable(int x, int y, int z) {
        return playableRegions.stream().anyMatch(region -> region.contains(x, y, z));
    }

    public boolean isProtected(int x, int y, int z) {
        return isGloballyProtected(x, y, z)
                || protectedTeamAt(x, y, z).isPresent();
    }

    public boolean isGloballyProtected(int x, int y, int z) {
        return protectedRegions.stream().anyMatch(region -> region.contains(x, y, z));
    }

    public Optional<TeamId> protectedTeamAt(int x, int y, int z) {
        for (TeamId teamId : TeamId.values()) {
            TeamMapDefinition team = teams.get(teamId);
            if (team != null && team.isProtected(x, y, z)) {
                return Optional.of(teamId);
            }
        }
        return Optional.empty();
    }

    public Optional<TeamId> nexusAt(int x, int y, int z) {
        for (TeamId teamId : TeamId.values()) {
            TeamMapDefinition team = teams.get(teamId);
            if (team != null
                    && team.nexus().equals(new MapBlockPosition(x, y, z))) {
                return Optional.of(teamId);
            }
        }
        return Optional.empty();
    }

    public List<MapRegion> protectedRegions() {
        return protectedRegions;
    }

    public List<MapPointOfInterest> pointsOfInterest() {
        List<MapPointOfInterest> combined = new ArrayList<>(pointsOfInterest);
        for (TeamMapDefinition team : teams.values()) {
            MapBlockPosition nexus = team.nexus();
            combined.add(MapPointOfInterest.owned(
                    team.team().name().toLowerCase(Locale.ROOT) + "_nexus",
                    MapPointOfInterestType.NEXUS,
                    new MapPoint(nexus.x() + 0.5D, nexus.y() + 0.5D, nexus.z() + 0.5D),
                    team.team()));
        }
        return List.copyOf(combined);
    }

    public List<MapPointOfInterest> pointsOfInterest(MapPointOfInterestType type) {
        Objects.requireNonNull(type, "type");
        return pointsOfInterest().stream().filter(point -> point.type() == type).toList();
    }

    public Set<TeamId> missingRequiredTeams() {
        EnumSet<TeamId> missing = EnumSet.allOf(TeamId.class);
        missing.removeAll(teams.keySet());
        return Set.copyOf(missing);
    }

    public boolean supportsFourTeamMatch() {
        return missingRequiredTeams().isEmpty();
    }

    /**
     * Returns the same immutable map coordinates addressed to a disposable
     * runtime world. The template definition itself remains unchanged.
     */
    public GameMapDefinition inWorld(String runtimeWorldName) {
        return new GameMapDefinition(
                id,
                displayName,
                runtimeWorldName,
                center,
                playableRegions,
                protectedRegions,
                maximumBuildY,
                List.copyOf(teams.values()),
                pointsOfInterest);
    }

    private static String normalizeId(String value) {
        String normalized = requireText(value, "id").toLowerCase(Locale.ROOT);
        if (!normalized.matches("[a-z0-9_-]+")) {
            throw new IllegalArgumentException(
                    "Map ID must use lower-case letters, digits, '_' or '-'");
        }
        return normalized;
    }

    private static String requireText(String value, String name) {
        String checked = Objects.requireNonNull(value, name).trim();
        if (checked.isEmpty()) {
            throw new IllegalArgumentException(name + " cannot be blank");
        }
        return checked;
    }
}
