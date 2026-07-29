package me.jadehypixel.annihilation.game.stats;

import me.jadehypixel.annihilation.classes.ClassId;
import me.jadehypixel.annihilation.game.instance.GameStatisticsCategory;
import me.jadehypixel.annihilation.game.instance.GameVisibility;
import me.jadehypixel.annihilation.team.TeamId;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;

import java.time.Instant;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/** Schema-4 YAML codec with a one-way legacy-flat-to-Public migration. */
public final class GameStatisticsYaml {
    public static final int PLAYER_DATA_SCHEMA_VERSION = 4;
    private static final String STATISTICS_ROOT = "statistics";
    private static final String COMPLETED_ROOT =
            STATISTICS_ROOT + ".completed-games";

    private GameStatisticsYaml() {
    }

    public static LoadResult load(YamlConfiguration data) {
        YamlConfiguration checked = Objects.requireNonNull(data, "data");
        GameStatisticsLedger ledger = new GameStatisticsLedger();
        List<String> problems = new ArrayList<>();
        ConfigurationSection players =
                checked.getConfigurationSection("players");
        if (players != null) {
            for (String key : players.getKeys(false)) {
                UUID playerId = parseUuid(key);
                if (playerId == null) {
                    continue;
                }
                String playerRoot = "players." + key;
                String publicRoot = playerRoot + ".statistics."
                        + GameStatisticsCategory.PUBLIC_GAME_STATS.name();
                if (checked.isConfigurationSection(publicRoot)) {
                    ledger.restore(
                            playerId,
                            GameStatisticsCategory.PUBLIC_GAME_STATS,
                            readPlayer(checked, publicRoot));
                } else if (checked.isConfigurationSection(
                        playerRoot + ".stats")) {
                    ledger.restore(
                            playerId,
                            GameStatisticsCategory.PUBLIC_GAME_STATS,
                            readLegacy(checked, playerRoot + ".stats"));
                }
                String hostedRoot = playerRoot + ".statistics."
                        + GameStatisticsCategory.HOSTED_GAME_STATS.name();
                if (checked.isConfigurationSection(hostedRoot)) {
                    ledger.restore(
                            playerId,
                            GameStatisticsCategory.HOSTED_GAME_STATS,
                            readPlayer(checked, hostedRoot));
                }
            }
        }

        ConfigurationSection completed =
                checked.getConfigurationSection(COMPLETED_ROOT);
        if (completed != null) {
            for (String key : completed.getKeys(false)) {
                try {
                    ledger.restoreCompleted(readSession(
                            checked, COMPLETED_ROOT + "." + key));
                } catch (IllegalArgumentException exception) {
                    problems.add("Skipped completed game " + key
                            + ": " + exception.getMessage());
                }
            }
        }
        return new LoadResult(ledger, problems);
    }

    public static void write(
            YamlConfiguration data,
            GameStatisticsLedger ledger
    ) {
        YamlConfiguration checked = Objects.requireNonNull(data, "data");
        GameStatisticsLedger source = Objects.requireNonNull(
                ledger, "ledger");
        for (UUID playerId : source.knownPlayerIds()) {
            for (GameStatisticsCategory category :
                    GameStatisticsCategory.values()) {
                writePlayer(
                        checked,
                        "players." + playerId + ".statistics."
                                + category.name(),
                        source.snapshot(playerId, category));
            }
        }
        ConfigurationSection existingPlayers =
                checked.getConfigurationSection("players");
        if (existingPlayers != null) {
            existingPlayers.getKeys(false).forEach(playerId ->
                    checked.set("players." + playerId + ".stats", null));
        }
        checked.set(STATISTICS_ROOT + ".schema-version", 1);
        checked.set(COMPLETED_ROOT, null);
        for (GameSessionRecord session : source.completedGames()) {
            writeSession(
                    checked,
                    COMPLETED_ROOT + "." + session.gameId(),
                    session);
        }
    }

    private static PlayerStatistics readLegacy(
            YamlConfiguration data,
            String root
    ) {
        long kills = value(data, root + ".kills");
        long bowKills = value(data, root + ".bowKills");
        long wins = value(data, root + ".wins");
        long losses = value(data, root + ".losses");
        return new PlayerStatistics(
                sum(wins, losses),
                wins,
                losses,
                kills,
                bowKills,
                Math.max(
                        sum(kills, bowKills),
                        value(data, root + ".totalKills")),
                value(data, root + ".deaths"),
                0L,
                0L,
                value(data, root + ".nexusHits"),
                value(data, root + ".nexusHeals"),
                value(data, root + ".nexusFinalBlows"),
                0L,
                0L,
                0L,
                0L,
                0L,
                0L);
    }

    private static PlayerStatistics readPlayer(
            YamlConfiguration data,
            String root
    ) {
        long kills = value(data, root + ".kills");
        long bowKills = value(data, root + ".bow-kills");
        return new PlayerStatistics(
                value(data, root + ".games-played"),
                value(data, root + ".wins"),
                value(data, root + ".losses"),
                kills,
                bowKills,
                Math.max(sum(kills, bowKills),
                        value(data, root + ".total-kills")),
                value(data, root + ".deaths"),
                value(data, root + ".assists"),
                value(data, root + ".nexus-damage"),
                value(data, root + ".nexus-hits"),
                value(data, root + ".nexus-heals"),
                value(data, root + ".nexus-final-blows"),
                value(data, root + ".boss-damage"),
                value(data, root + ".boss-kills"),
                value(data, root + ".rank-xp-earned"),
                value(data, root + ".kit-xp-earned"),
                value(data, root + ".time-played-seconds"),
                value(data, root + ".games-hosted"));
    }

    private static void writePlayer(
            YamlConfiguration data,
            String root,
            PlayerStatistics statistics
    ) {
        data.set(root + ".games-played", statistics.gamesPlayed());
        data.set(root + ".wins", statistics.wins());
        data.set(root + ".losses", statistics.losses());
        data.set(root + ".kills", statistics.kills());
        data.set(root + ".bow-kills", statistics.bowKills());
        data.set(root + ".total-kills", statistics.totalKills());
        data.set(root + ".deaths", statistics.deaths());
        data.set(root + ".assists", statistics.assists());
        data.set(root + ".nexus-damage", statistics.nexusDamage());
        data.set(root + ".nexus-hits", statistics.nexusHits());
        data.set(root + ".nexus-heals", statistics.nexusHeals());
        data.set(root + ".nexus-final-blows",
                statistics.nexusFinalBlows());
        data.set(root + ".boss-damage", statistics.bossDamage());
        data.set(root + ".boss-kills", statistics.bossKills());
        data.set(root + ".rank-xp-earned", statistics.rankXpEarned());
        data.set(root + ".kit-xp-earned", statistics.kitXpEarned());
        data.set(root + ".time-played-seconds",
                statistics.timePlayedSeconds());
        data.set(root + ".games-hosted", statistics.gamesHosted());
    }

    private static GameSessionRecord readSession(
            YamlConfiguration data,
            String root
    ) {
        UUID gameId = UUID.fromString(required(data, root + ".game-id"));
        GameStatisticsCategory category = GameStatisticsCategory.valueOf(
                required(data, root + ".category"));
        Optional<UUID> host = optional(data, root + ".host-uuid")
                .map(UUID::fromString);
        Optional<TeamId> winner = optional(data, root + ".winning-team")
                .map(TeamId::valueOf);
        EnumMap<TeamId, UUID> captains = new EnumMap<>(TeamId.class);
        ConfigurationSection captainSection = data.getConfigurationSection(
                root + ".captains");
        if (captainSection != null) {
            captainSection.getKeys(false).forEach(team ->
                    captains.put(
                            TeamId.valueOf(team),
                            UUID.fromString(required(
                                    data, root + ".captains." + team))));
        }
        Map<UUID, PlayerGameStatistics> players = new LinkedHashMap<>();
        ConfigurationSection playerSection = data.getConfigurationSection(
                root + ".players");
        if (playerSection != null) {
            for (String playerKey : playerSection.getKeys(false)) {
                UUID playerId = UUID.fromString(playerKey);
                String playerRoot = root + ".players." + playerKey;
                players.put(playerId, new PlayerGameStatistics(
                        playerId,
                        TeamId.valueOf(required(
                                data, playerRoot + ".team")),
                        value(data, playerRoot + ".kills"),
                        value(data, playerRoot + ".deaths"),
                        value(data, playerRoot + ".assists"),
                        value(data, playerRoot + ".nexus-damage"),
                        data.getBoolean(playerRoot + ".won")));
            }
        }
        Set<ClassId> banned = new LinkedHashSet<>();
        data.getStringList(root + ".banned-kits")
                .forEach(value -> banned.add(ClassId.of(value)));
        return new GameSessionRecord(
                data.getInt(root + ".schema-version"),
                gameId,
                category,
                required(data, root + ".map-id"),
                host,
                GameVisibility.valueOf(required(
                        data, root + ".visibility")),
                Instant.parse(required(data, root + ".started-at")),
                Instant.parse(required(data, root + ".ended-at")),
                GameSessionRecord.EndReason.valueOf(required(
                        data, root + ".end-reason")),
                winner,
                data.getInt(root + ".starting-nexus-hp"),
                Set.copyOf(data.getStringList(root + ".modifiers")),
                banned,
                captains,
                players);
    }

    private static void writeSession(
            YamlConfiguration data,
            String root,
            GameSessionRecord session
    ) {
        data.set(root + ".schema-version", session.schemaVersion());
        data.set(root + ".game-id", session.gameId().toString());
        data.set(root + ".category", session.category().name());
        data.set(root + ".map-id", session.mapId());
        data.set(root + ".host-uuid",
                session.hostId().map(UUID::toString).orElse(null));
        data.set(root + ".visibility", session.visibility().name());
        data.set(root + ".started-at", session.startedAt().toString());
        data.set(root + ".ended-at", session.endedAt().toString());
        data.set(root + ".end-reason", session.endReason().name());
        data.set(root + ".winning-team",
                session.winningTeam().map(Enum::name).orElse(null));
        data.set(root + ".starting-nexus-hp",
                session.startingNexusHealth());
        data.set(root + ".modifiers",
                session.modifiers().stream().sorted().toList());
        data.set(root + ".banned-kits",
                session.bannedKits().stream()
                        .map(ClassId::value).sorted().toList());
        session.captains().forEach((team, playerId) ->
                data.set(root + ".captains." + team.name(),
                        playerId.toString()));
        session.players().forEach((playerId, row) -> {
            String playerRoot = root + ".players." + playerId;
            data.set(playerRoot + ".team", row.team().name());
            data.set(playerRoot + ".kills", row.kills());
            data.set(playerRoot + ".deaths", row.deaths());
            data.set(playerRoot + ".assists", row.assists());
            data.set(playerRoot + ".nexus-damage",
                    row.nexusDamage());
            data.set(playerRoot + ".won", row.won());
        });
    }

    private static long value(YamlConfiguration data, String path) {
        return Math.max(0L, data.getLong(path, 0L));
    }

    private static long sum(long first, long second) {
        return Long.MAX_VALUE - first < second
                ? Long.MAX_VALUE : first + second;
    }

    private static String required(
            YamlConfiguration data,
            String path
    ) {
        String value = data.getString(path);
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(
                    "Missing required field " + path);
        }
        return value;
    }

    private static Optional<String> optional(
            YamlConfiguration data,
            String path
    ) {
        String value = data.getString(path);
        return value == null || value.isBlank()
                ? Optional.empty()
                : Optional.of(value);
    }

    private static UUID parseUuid(String value) {
        try {
            return UUID.fromString(value);
        } catch (IllegalArgumentException exception) {
            return null;
        }
    }

    public record LoadResult(
            GameStatisticsLedger ledger,
            List<String> problems
    ) {
        public LoadResult {
            Objects.requireNonNull(ledger, "ledger");
            problems = List.copyOf(Objects.requireNonNull(
                    problems, "problems"));
        }
    }
}
