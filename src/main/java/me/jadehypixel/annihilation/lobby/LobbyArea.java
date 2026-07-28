package me.jadehypixel.annihilation.lobby;

import java.util.Locale;
import java.util.Optional;

/** Lobby configuration targets that can be authored in game. */
public enum LobbyArea {
    LOBBY("lobby"),
    VOTING("voting");

    private final String yamlKey;

    LobbyArea(String yamlKey) {
        this.yamlKey = yamlKey;
    }

    public String yamlKey() {
        return yamlKey;
    }

    public String displayName() {
        return switch (this) {
            case LOBBY -> "Main lobby";
            case VOTING -> "Voting lobby";
        };
    }

    public static Optional<LobbyArea> parse(String input) {
        String normalized = input.toLowerCase(Locale.ROOT);
        return switch (normalized) {
            case "lobby", "main", "mainlobby" -> Optional.of(LOBBY);
            case "voting", "vote", "votelobby", "votinglobby" -> Optional.of(VOTING);
            default -> Optional.empty();
        };
    }
}
