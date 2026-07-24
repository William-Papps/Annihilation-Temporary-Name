package dev.annihilation.anticheat.api;

import java.util.Objects;

public record ActionSource(String plugin, String mechanic, String matchId) {
    public ActionSource {
        plugin = text(plugin, "plugin", 64);
        mechanic = text(mechanic, "mechanic", 96);
        matchId = text(matchId, "matchId", 96);
    }

    private static String text(String value, String name, int maxLength) {
        Objects.requireNonNull(value, name);
        if (value.isBlank() || value.length() > maxLength) {
            throw new IllegalArgumentException(name + " must contain 1-" + maxLength + " characters");
        }
        return value;
    }
}
