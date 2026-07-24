package dev.annihilation.anticheat.api;

import java.util.Objects;

public record PlayerContextRequest(PlayerKey player, String playerName, String annihilationClass,
                                   String team, String matchPhase, String matchId,
                                   String mapName) {
    public PlayerContextRequest(PlayerKey player, String playerName, String annihilationClass,
                                String team, String matchPhase, String matchId) {
        this(player, playerName, annihilationClass, team, matchPhase, matchId, "unknown");
    }

    public PlayerContextRequest {
        Objects.requireNonNull(player, "player");
        playerName = text(playerName, "playerName");
        annihilationClass = text(annihilationClass, "annihilationClass");
        team = text(team, "team");
        matchPhase = text(matchPhase, "matchPhase");
        matchId = text(matchId, "matchId");
        mapName = text(mapName, "mapName");
    }

    private static String text(String value, String name) {
        String checked = Objects.requireNonNull(value, name).trim();
        if (checked.isEmpty() || checked.length() > 96) {
            throw new IllegalArgumentException(name + " must contain 1-96 characters");
        }
        return checked;
    }
}
