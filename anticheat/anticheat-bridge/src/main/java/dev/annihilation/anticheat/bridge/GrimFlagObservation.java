package dev.annihilation.anticheat.bridge;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

record GrimFlagObservation(
        UUID playerId,
        String playerName,
        String checkName,
        DetectionFamily family,
        String verbose,
        double reportedViolations,
        int transactionPing,
        boolean experimental,
        boolean nativePreventionEnabled,
        String engineVersion,
        Instant observedAt) {

    GrimFlagObservation {
        Objects.requireNonNull(playerId, "playerId");
        playerName = bounded(playerName, "playerName", 64);
        checkName = bounded(checkName, "checkName", 96);
        Objects.requireNonNull(family, "family");
        verbose = bounded(verbose == null || verbose.isBlank() ? "no verbose evidence" : verbose,
                "verbose", 1_024);
        if (!Double.isFinite(reportedViolations) || reportedViolations < 0.0D
                || transactionPing < -1 || transactionPing > 300_000) {
            throw new IllegalArgumentException("invalid Grim flag metrics");
        }
        engineVersion = bounded(engineVersion, "engineVersion", 64);
        Objects.requireNonNull(observedAt, "observedAt");
    }

    private static String bounded(String value, String name, int maximum) {
        String checked = Objects.requireNonNull(value, name).trim();
        if (checked.isEmpty() || checked.length() > maximum) {
            throw new IllegalArgumentException(name + " must contain 1-" + maximum + " characters");
        }
        return checked;
    }
}
