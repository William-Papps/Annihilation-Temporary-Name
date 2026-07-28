package me.jadehypixel.annihilation.game.instance;

import me.jadehypixel.annihilation.team.TeamId;

import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/** Instance-owned participant team assignments. */
public final class GameTeamState {
    private final Set<TeamId> configuredTeams;
    private final Map<UUID, TeamId> assignments = new LinkedHashMap<>();

    public GameTeamState(Set<TeamId> configuredTeams) {
        Set<TeamId> checked = Set.copyOf(Objects.requireNonNull(
                configuredTeams, "configuredTeams"));
        if (checked.isEmpty()) {
            throw new IllegalArgumentException("A game needs at least one configured team");
        }
        this.configuredTeams = checked;
    }

    public synchronized void assign(UUID playerId, TeamId team) {
        UUID checkedPlayer = Objects.requireNonNull(playerId, "playerId");
        TeamId checkedTeam = Objects.requireNonNull(team, "team");
        if (!configuredTeams.contains(checkedTeam)) {
            throw new IllegalArgumentException(
                    checkedTeam + " is not configured for this game");
        }
        assignments.put(checkedPlayer, checkedTeam);
    }

    public synchronized Optional<TeamId> teamOf(UUID playerId) {
        return Optional.ofNullable(assignments.get(
                Objects.requireNonNull(playerId, "playerId")));
    }

    public synchronized void remove(UUID playerId) {
        assignments.remove(Objects.requireNonNull(playerId, "playerId"));
    }

    public Set<TeamId> configuredTeams() {
        return configuredTeams;
    }

    public synchronized Map<UUID, TeamId> assignments() {
        return Map.copyOf(assignments);
    }

    public synchronized Map<TeamId, Integer> teamSizes() {
        EnumMap<TeamId, Integer> sizes = new EnumMap<>(TeamId.class);
        configuredTeams.forEach(team -> sizes.put(team, 0));
        assignments.values().forEach(team -> sizes.merge(team, 1, Integer::sum));
        return Map.copyOf(sizes);
    }

    synchronized void clear() {
        assignments.clear();
    }
}
