package me.jadehypixel.annihilation.team;

import me.jadehypixel.annihilation.game.instance.GameInstance;
import me.jadehypixel.annihilation.game.instance.GameInstanceManager;
import me.jadehypixel.annihilation.game.instance.GameLifecycleState;

import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.function.BiPredicate;
import java.util.function.Function;

/**
 * Team relations constrained to one running GameInstance.
 *
 * <p>The fallback keeps pre-instance/lobby compatibility for simple team
 * lookups, but ally and enemy relations are never inferred across games.</p>
 */
public final class InstanceTeamService implements TeamService {
    private final GameInstanceManager games;
    private final Function<UUID, Optional<TeamId>> fallback;
    private final BiPredicate<GameInstance, UUID> activeParticipant;

    public InstanceTeamService(
            GameInstanceManager games,
            Function<UUID, Optional<TeamId>> fallback,
            BiPredicate<GameInstance, UUID> activeParticipant
    ) {
        this.games = Objects.requireNonNull(games, "games");
        this.fallback = Objects.requireNonNull(fallback, "fallback");
        this.activeParticipant = Objects.requireNonNull(
                activeParticipant, "activeParticipant");
    }

    @Override
    public Optional<TeamId> teamOf(UUID playerId) {
        UUID checked = Objects.requireNonNull(
                playerId, "playerId");
        Optional<GameInstance> game = games.findByPlayer(checked);
        if (game.isPresent()) {
            return game.orElseThrow().teams().teamOf(checked);
        }
        return fallback.apply(checked);
    }

    @Override
    public boolean areAllies(UUID first, UUID second) {
        return relation(first, second, true);
    }

    @Override
    public boolean areEnemies(UUID first, UUID second) {
        return relation(first, second, false);
    }

    private boolean relation(
            UUID first,
            UUID second,
            boolean sameTeam
    ) {
        GameInstance firstGame = games.findByPlayer(
                Objects.requireNonNull(first, "first")).orElse(null);
        GameInstance secondGame = games.findByPlayer(
                Objects.requireNonNull(second, "second")).orElse(null);
        if (firstGame == null || secondGame == null
                || !firstGame.id().equals(secondGame.id())
                || firstGame.lifecycle()
                != GameLifecycleState.RUNNING
                || !activeParticipant.test(firstGame, first)
                || !activeParticipant.test(firstGame, second)) {
            return false;
        }
        Optional<TeamId> firstTeam =
                firstGame.teams().teamOf(first);
        Optional<TeamId> secondTeam =
                firstGame.teams().teamOf(second);
        return firstTeam.isPresent()
                && secondTeam.isPresent()
                && (sameTeam
                ? firstTeam.equals(secondTeam)
                : !firstTeam.equals(secondTeam));
    }
}
