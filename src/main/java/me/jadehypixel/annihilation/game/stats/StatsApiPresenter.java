package me.jadehypixel.annihilation.game.stats;

import me.jadehypixel.annihilation.game.instance.GameStatisticsCategory;

import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.UUID;

/** Version-2 JSON contract for the Discord bot and other read-only clients. */
public final class StatsApiPresenter {
    public static final int SCHEMA_VERSION = 2;

    public String playerJson(
            UUID playerId,
            String playerName,
            GameStatisticsCategory category,
            PlayerStatistics statistics,
            List<GameSessionRecord> recentGames
    ) {
        Objects.requireNonNull(playerId, "playerId");
        String checkedName = Objects.requireNonNull(
                playerName, "playerName");
        GameStatisticsCategory checkedCategory =
                Objects.requireNonNull(category, "category");
        PlayerStatistics checkedStats = Objects.requireNonNull(
                statistics, "statistics");
        List<GameSessionRecord> checkedRecent = List.copyOf(
                Objects.requireNonNull(recentGames, "recentGames"));
        return "{"
                + "\"schemaVersion\":" + SCHEMA_VERSION + ","
                + "\"uuid\":\"" + playerId + "\","
                + "\"name\":\"" + escape(checkedName) + "\","
                + "\"category\":\"" + checkedCategory.name() + "\","
                + "\"stats\":" + statisticsJson(checkedStats) + ","
                + "\"recentGames\":["
                + String.join(",", checkedRecent.stream()
                .map(game -> recentGameJson(game, playerId))
                .toList())
                + "]"
                + "}";
    }

    public static GameStatisticsCategory parseCategory(String value) {
        if (value == null || value.isBlank()
                || value.equalsIgnoreCase("public")) {
            return GameStatisticsCategory.PUBLIC_GAME_STATS;
        }
        if (value.equalsIgnoreCase("hosted")) {
            return GameStatisticsCategory.HOSTED_GAME_STATS;
        }
        try {
            return GameStatisticsCategory.valueOf(
                    value.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException exception) {
            throw new IllegalArgumentException(
                    "category must be public or hosted", exception);
        }
    }

    private static String statisticsJson(PlayerStatistics stats) {
        return "{"
                + "\"gamesPlayed\":" + stats.gamesPlayed() + ","
                + "\"wins\":" + stats.wins() + ","
                + "\"losses\":" + stats.losses() + ","
                + "\"kills\":" + stats.kills() + ","
                + "\"bowKills\":" + stats.bowKills() + ","
                + "\"totalKills\":" + stats.totalKills() + ","
                + "\"deaths\":" + stats.deaths() + ","
                + "\"assists\":" + stats.assists() + ","
                + "\"kd\":\"" + stats.killDeathRatio() + "\","
                + "\"nexusDamage\":" + stats.nexusDamage() + ","
                + "\"nexusHits\":" + stats.nexusHits() + ","
                + "\"nexusHeals\":" + stats.nexusHeals() + ","
                + "\"nexusFinalBlows\":"
                + stats.nexusFinalBlows() + ","
                + "\"bossDamage\":" + stats.bossDamage() + ","
                + "\"bossKills\":" + stats.bossKills() + ","
                + "\"rankXpEarned\":" + stats.rankXpEarned() + ","
                + "\"kitXpEarned\":" + stats.kitXpEarned() + ","
                + "\"timePlayedSeconds\":"
                + stats.timePlayedSeconds() + ","
                + "\"gamesHosted\":" + stats.gamesHosted()
                + "}";
    }

    private static String recentGameJson(
            GameSessionRecord game,
            UUID playerId
    ) {
        PlayerGameStatistics row = game.players().get(playerId);
        if (row == null) {
            throw new IllegalArgumentException(
                    "Recent game does not contain requested player");
        }
        return "{"
                + "\"schemaVersion\":" + game.schemaVersion() + ","
                + "\"gameId\":\"" + game.gameId() + "\","
                + "\"category\":\"" + game.category().name() + "\","
                + "\"mapId\":\"" + escape(game.mapId()) + "\","
                + "\"hostUuid\":"
                + game.hostId().map(value ->
                "\"" + value + "\"").orElse("null") + ","
                + "\"visibility\":\"" + game.visibility().name() + "\","
                + "\"startedAt\":\"" + game.startedAt() + "\","
                + "\"endedAt\":\"" + game.endedAt() + "\","
                + "\"endReason\":\"" + game.endReason().name() + "\","
                + "\"winningTeam\":"
                + game.winningTeam().map(team ->
                "\"" + team.name() + "\"").orElse("null") + ","
                + "\"startingNexusHp\":"
                + game.startingNexusHealth() + ","
                + "\"modifiers\":" + stringArray(game.modifiers()) + ","
                + "\"bannedKits\":" + stringArray(
                game.bannedKits().stream()
                        .map(me.jadehypixel.annihilation.classes.ClassId::value)
                        .toList()) + ","
                + "\"player\":{"
                + "\"team\":\"" + row.team().name() + "\","
                + "\"kills\":" + row.kills() + ","
                + "\"deaths\":" + row.deaths() + ","
                + "\"assists\":" + row.assists() + ","
                + "\"nexusDamage\":" + row.nexusDamage() + ","
                + "\"won\":" + row.won()
                + "}"
                + "}";
    }

    private static String stringArray(
            java.util.Collection<String> values
    ) {
        return "[" + String.join(",", values.stream()
                .sorted()
                .map(value -> "\"" + escape(value) + "\"")
                .toList()) + "]";
    }

    private static String escape(String input) {
        return input.replace("\\", "\\\\")
                .replace("\"", "\\\"")
                .replace("\n", "\\n")
                .replace("\r", "\\r");
    }
}
