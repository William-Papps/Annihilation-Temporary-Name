package me.jadehypixel.annihilation.lobby;

import java.util.Objects;

/** Immutable main-lobby status snapshot rendered only after state changes. */
public record LobbyScoreboardView(
        String publicGameStatus,
        int votingPlayers,
        int joinableHostedGames,
        int onlinePlayers
) {
    public LobbyScoreboardView {
        publicGameStatus = Objects.requireNonNull(
                publicGameStatus, "publicGameStatus");
        if (votingPlayers < 0 || joinableHostedGames < 0 || onlinePlayers < 0) {
            throw new IllegalArgumentException(
                    "Lobby scoreboard counts cannot be negative");
        }
    }
}
