package me.jadehypixel.annihilation.game.routing;

import me.jadehypixel.annihilation.config.ConfigurationDocument;
import me.jadehypixel.annihilation.config.ConfigurationSnapshot;

import java.time.Duration;
import java.util.Objects;

/** Typed Public-game admission and staging settings. */
public record PublicGameRoutingSettings(
        boolean lateJoiningEnabled,
        int ordinaryLatestJoinPhase,
        int privilegedLatestJoinPhase,
        int maximumParticipants,
        Duration spawnProtection,
        Duration abandonmentGrace,
        boolean teamQueueEnabled,
        boolean teamBalanceEnabled,
        int maximumTeamSizeDifference
) {
    public PublicGameRoutingSettings {
        if (ordinaryLatestJoinPhase < 1 || ordinaryLatestJoinPhase > 5) {
            throw new IllegalArgumentException(
                    "ordinaryLatestJoinPhase must be from 1 to 5");
        }
        if (privilegedLatestJoinPhase < ordinaryLatestJoinPhase
                || privilegedLatestJoinPhase > 5) {
            throw new IllegalArgumentException(
                    "privilegedLatestJoinPhase must be from "
                            + ordinaryLatestJoinPhase + " to 5");
        }
        if (maximumParticipants < 1) {
            throw new IllegalArgumentException(
                    "maximumParticipants must be positive");
        }
        spawnProtection = Objects.requireNonNull(
                spawnProtection, "spawnProtection");
        if (spawnProtection.isNegative() || spawnProtection.isZero()) {
            throw new IllegalArgumentException(
                    "spawnProtection must be positive");
        }
        abandonmentGrace = Objects.requireNonNull(
                abandonmentGrace, "abandonmentGrace");
        if (abandonmentGrace.isNegative() || abandonmentGrace.isZero()) {
            throw new IllegalArgumentException(
                    "abandonmentGrace must be positive");
        }
        if (maximumTeamSizeDifference < 0) {
            throw new IllegalArgumentException(
                    "maximumTeamSizeDifference cannot be negative");
        }
    }

    public static PublicGameRoutingSettings from(
            ConfigurationSnapshot snapshot
    ) {
        ConfigurationSnapshot checked = Objects.requireNonNull(
                snapshot, "snapshot");
        ConfigurationDocument config = checked.require("config.yml");
        ConfigurationDocument lobby = checked.require("lobby.yml");
        ConfigurationDocument teams = checked.require("teams.yml");
        return new PublicGameRoutingSettings(
                config.bool("public-games.allow-late-joining"),
                config.integer("public-games.ordinary-latest-join-phase"),
                config.integer("public-games.privileged-latest-join-phase"),
                lobby.integer("capacity"),
                duration(
                        config,
                        "public-games.spawn-protection-seconds"),
                duration(
                        config,
                        "public-games.abandonment-grace-seconds"),
                lobby.bool("queue.enabled"),
                teams.bool("balance.enabled"),
                teams.integer("balance.maximum-size-difference"));
    }

    private static Duration duration(
            ConfigurationDocument document,
            String path
    ) {
        double seconds = document.decimal(path);
        if (!Double.isFinite(seconds) || seconds <= 0.0D) {
            throw new IllegalArgumentException(path + " must be positive");
        }
        return Duration.ofNanos(Math.round(seconds * 1_000_000_000.0D));
    }
}
