package me.jadehypixel.annihilation.game.rejoin;

import me.jadehypixel.annihilation.classes.ClassId;
import me.jadehypixel.annihilation.team.TeamId;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/** One immutable active-match reconnect reservation. */
public record GameRejoinSession(
        UUID playerId,
        UUID gameId,
        TeamId team,
        ClassId classId,
        PlayerStateSnapshot playerState,
        Instant disconnectedAt
) {
    public GameRejoinSession {
        Objects.requireNonNull(playerId, "playerId");
        Objects.requireNonNull(gameId, "gameId");
        Objects.requireNonNull(team, "team");
        Objects.requireNonNull(classId, "classId");
        Objects.requireNonNull(playerState, "playerState");
        Objects.requireNonNull(disconnectedAt, "disconnectedAt");
    }
}
