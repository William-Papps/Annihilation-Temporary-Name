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
        Instant disconnectedAt,
        RejoinOutcome outcome,
        UUID logoutSessionId,
        boolean enemyNexusRestricted
) {
    public GameRejoinSession {
        Objects.requireNonNull(playerId, "playerId");
        Objects.requireNonNull(gameId, "gameId");
        Objects.requireNonNull(team, "team");
        Objects.requireNonNull(classId, "classId");
        Objects.requireNonNull(playerState, "playerState");
        Objects.requireNonNull(disconnectedAt, "disconnectedAt");
        Objects.requireNonNull(outcome, "outcome");
        if (outcome == RejoinOutcome.LOGGER_ACTIVE
                && logoutSessionId == null) {
            throw new IllegalArgumentException(
                    "An active logger outcome requires a logout session id");
        }
    }

    public GameRejoinSession(
            UUID playerId,
            UUID gameId,
            TeamId team,
            ClassId classId,
            PlayerStateSnapshot playerState,
            Instant disconnectedAt
    ) {
        this(
                playerId,
                gameId,
                team,
                classId,
                playerState,
                disconnectedAt,
                RejoinOutcome.RESTORE_SNAPSHOT,
                null,
                false);
    }

    public GameRejoinSession withOutcome(
            RejoinOutcome next,
            PlayerStateSnapshot nextState
    ) {
        return new GameRejoinSession(
                playerId,
                gameId,
                team,
                classId,
                Objects.requireNonNull(nextState, "nextState"),
                disconnectedAt,
                Objects.requireNonNull(next, "next"),
                next == RejoinOutcome.LOGGER_ACTIVE
                        ? logoutSessionId : null,
                enemyNexusRestricted);
    }
}
