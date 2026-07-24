package me.jadehypixel.annihilation.team;

import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

public interface TeamService {
    Optional<TeamId> teamOf(UUID playerId);

    static TeamService empty() {
        return playerId -> Optional.empty();
    }

    default boolean areAllies(UUID first, UUID second) {
        Optional<TeamId> firstTeam = teamOf(Objects.requireNonNull(first, "first"));
        Optional<TeamId> secondTeam = teamOf(Objects.requireNonNull(second, "second"));
        return firstTeam.isPresent() && firstTeam.equals(secondTeam);
    }

    default boolean areEnemies(UUID first, UUID second) {
        Optional<TeamId> firstTeam = teamOf(Objects.requireNonNull(first, "first"));
        Optional<TeamId> secondTeam = teamOf(Objects.requireNonNull(second, "second"));
        return firstTeam.isPresent() && secondTeam.isPresent() && !firstTeam.equals(secondTeam);
    }
}
