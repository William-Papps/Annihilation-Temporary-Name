package me.jadehypixel.annihilation.game;

import me.jadehypixel.annihilation.game.instance.GameInstance;
import me.jadehypixel.annihilation.team.TeamId;

import java.util.EnumMap;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.function.Predicate;

/** Authoritative online-team readiness calculation for the Public match. */
public final class PublicGameReadiness {
    private PublicGameReadiness() {
    }

    public static boolean teamsReady(
            GameInstance game,
            int minimumPerTeam,
            Predicate<UUID> online
    ) {
        GameInstance checkedGame = Objects.requireNonNull(game, "game");
        Predicate<UUID> checkedOnline = Objects.requireNonNull(
                online, "online");
        if (minimumPerTeam < 1) {
            throw new IllegalArgumentException(
                    "minimumPerTeam must be positive");
        }
        Map<TeamId, Integer> counts = new EnumMap<>(TeamId.class);
        checkedGame.teams().configuredTeams().forEach(
                team -> counts.put(team, 0));
        checkedGame.teams().assignments().forEach((playerId, team) -> {
            if (checkedOnline.test(playerId)) {
                counts.merge(team, 1, Integer::sum);
            }
        });
        return checkedGame.teams().configuredTeams().stream()
                .allMatch(team -> counts.getOrDefault(team, 0)
                        >= minimumPerTeam);
    }
}
