package dev.annihilation.anticheat.common.evidence;

import java.util.Objects;

public record PlayerContextSnapshot(String playerName, String annihilationClass, String team,
                                    String phase, String match, String map, long updatedNanos) {
    public static final String UNKNOWN = "unknown";

    public PlayerContextSnapshot(String playerName, String annihilationClass, String team,
                                 String phase, String match, long updatedNanos) {
        this(playerName, annihilationClass, team, phase, match, UNKNOWN, updatedNanos);
    }

    public PlayerContextSnapshot {
        playerName = text(playerName, "playerName");
        annihilationClass = text(annihilationClass, "annihilationClass");
        team = text(team, "team");
        phase = text(phase, "phase");
        match = text(match, "match");
        map = text(map, "map");
        if (updatedNanos < 0L) {
            throw new IllegalArgumentException("updatedNanos must be non-negative");
        }
    }

    public static PlayerContextSnapshot unknown(String playerName, long nowNanos) {
        return new PlayerContextSnapshot(
                playerName, UNKNOWN, UNKNOWN, UNKNOWN, UNKNOWN, UNKNOWN, nowNanos);
    }

    private static String text(String value, String name) {
        String checked = Objects.requireNonNull(value, name).trim();
        if (checked.isEmpty() || checked.length() > 96) {
            throw new IllegalArgumentException(name + " must contain 1-96 characters");
        }
        return checked;
    }
}
