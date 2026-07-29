package me.jadehypixel.annihilation.game.stats;

import me.jadehypixel.annihilation.classes.ClassId;
import me.jadehypixel.annihilation.game.instance.GameStatisticsCategory;
import me.jadehypixel.annihilation.game.instance.GameVisibility;
import me.jadehypixel.annihilation.team.TeamId;

import java.time.Instant;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/**
 * Persistable, Discord-safe completed-game envelope.
 *
 * <p>Instance whitelist contents are deliberately absent.</p>
 */
public record GameSessionRecord(
        int schemaVersion,
        UUID gameId,
        GameStatisticsCategory category,
        String mapId,
        Optional<UUID> hostId,
        GameVisibility visibility,
        Instant startedAt,
        Instant endedAt,
        EndReason endReason,
        Optional<TeamId> winningTeam,
        int startingNexusHealth,
        Set<String> modifiers,
        Set<ClassId> bannedKits,
        Map<TeamId, UUID> captains,
        Map<UUID, PlayerGameStatistics> players
) {
    public static final int CURRENT_SCHEMA_VERSION = 1;

    public GameSessionRecord {
        if (schemaVersion != CURRENT_SCHEMA_VERSION) {
            throw new IllegalArgumentException(
                    "Unsupported game-session schema: " + schemaVersion);
        }
        Objects.requireNonNull(gameId, "gameId");
        Objects.requireNonNull(category, "category");
        mapId = requireText(mapId, "mapId");
        hostId = Objects.requireNonNull(hostId, "hostId");
        Objects.requireNonNull(visibility, "visibility");
        Objects.requireNonNull(startedAt, "startedAt");
        Objects.requireNonNull(endedAt, "endedAt");
        if (endedAt.isBefore(startedAt)) {
            throw new IllegalArgumentException(
                    "Game cannot end before it starts");
        }
        Objects.requireNonNull(endReason, "endReason");
        winningTeam = Objects.requireNonNull(
                winningTeam, "winningTeam");
        if ((endReason == EndReason.WIN) != winningTeam.isPresent()) {
            throw new IllegalArgumentException(
                    "Only a win has a winning team");
        }
        if (startingNexusHealth < 1) {
            throw new IllegalArgumentException(
                    "Starting Nexus health must be positive");
        }
        modifiers = Set.copyOf(Objects.requireNonNull(
                modifiers, "modifiers"));
        bannedKits = Set.copyOf(Objects.requireNonNull(
                bannedKits, "bannedKits"));
        captains = Map.copyOf(Objects.requireNonNull(
                captains, "captains"));
        players = Map.copyOf(Objects.requireNonNull(players, "players"));
        players.forEach((playerId, row) -> {
            if (!playerId.equals(row.playerId())) {
                throw new IllegalArgumentException(
                        "Player row key does not match its UUID");
            }
        });
    }

    private static String requireText(String value, String name) {
        String checked = Objects.requireNonNull(value, name).trim();
        if (checked.isEmpty()) {
            throw new IllegalArgumentException(name + " cannot be blank");
        }
        return checked;
    }

    public enum EndReason {
        WIN,
        ABANDONED,
        FAILED,
        CANCELLED
    }
}
