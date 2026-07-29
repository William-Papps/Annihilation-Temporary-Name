package me.jadehypixel.annihilation.game.stats;

import me.jadehypixel.annihilation.team.TeamId;

import java.util.Objects;
import java.util.UUID;

/** Immutable per-player row included in a completed game session. */
public record PlayerGameStatistics(
        UUID playerId,
        TeamId team,
        long kills,
        long deaths,
        long assists,
        long nexusDamage,
        boolean won
) {
    public PlayerGameStatistics {
        Objects.requireNonNull(playerId, "playerId");
        Objects.requireNonNull(team, "team");
        if (kills < 0L || deaths < 0L
                || assists < 0L || nexusDamage < 0L) {
            throw new IllegalArgumentException(
                    "Per-game statistics cannot be negative");
        }
    }
}
