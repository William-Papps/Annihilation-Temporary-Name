package me.jadehypixel.annihilation.game.stats;

import me.jadehypixel.annihilation.game.instance.GameCategory;
import me.jadehypixel.annihilation.game.instance.GameInstance;
import me.jadehypixel.annihilation.game.instance.GameStatisticsCategory;
import me.jadehypixel.annihilation.team.TeamId;

import java.time.Duration;
import java.time.Instant;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/**
 * Mandatory-category player aggregates and idempotent game-session journal.
 */
public final class GameStatisticsLedger {
    private final EnumMap<GameStatisticsCategory,
            Map<UUID, MutableStatistics>> players =
            new EnumMap<>(GameStatisticsCategory.class);
    private final Map<UUID, ActiveGame> activeGames = new LinkedHashMap<>();
    private final Map<UUID, GameSessionRecord> completedGames =
            new LinkedHashMap<>();

    public GameStatisticsLedger() {
        for (GameStatisticsCategory category :
                GameStatisticsCategory.values()) {
            players.put(category, new LinkedHashMap<>());
        }
    }

    public synchronized PlayerStatistics snapshot(
            UUID playerId,
            GameStatisticsCategory category
    ) {
        MutableStatistics statistics = players
                .get(Objects.requireNonNull(category, "category"))
                .get(Objects.requireNonNull(playerId, "playerId"));
        return statistics == null
                ? PlayerStatistics.empty()
                : statistics.snapshot();
    }

    public synchronized void restore(
            UUID playerId,
            GameStatisticsCategory category,
            PlayerStatistics statistics
    ) {
        players.get(Objects.requireNonNull(category, "category")).put(
                Objects.requireNonNull(playerId, "playerId"),
                new MutableStatistics(Objects.requireNonNull(
                        statistics, "statistics")));
    }

    public synchronized Set<UUID> knownPlayerIds() {
        java.util.LinkedHashSet<UUID> result =
                new java.util.LinkedHashSet<>();
        players.values().forEach(map -> result.addAll(map.keySet()));
        return Set.copyOf(result);
    }

    public synchronized void recordKill(
            GameInstance game,
            UUID killerId,
            boolean bowKill
    ) {
        MutableStatistics total = player(game, killerId);
        MutableGamePlayer current = active(game, killerId);
        if (bowKill) {
            total.bowKills = add(total.bowKills, 1L);
        } else {
            total.kills = add(total.kills, 1L);
        }
        total.totalKills = add(total.totalKills, 1L);
        current.kills = add(current.kills, 1L);
    }

    public synchronized void recordDeath(
            GameInstance game,
            UUID playerId
    ) {
        MutableStatistics total = player(game, playerId);
        total.deaths = add(total.deaths, 1L);
        MutableGamePlayer current = active(game, playerId);
        current.deaths = add(current.deaths, 1L);
    }

    public synchronized void recordAssist(
            GameInstance game,
            UUID playerId
    ) {
        MutableStatistics total = player(game, playerId);
        total.assists = add(total.assists, 1L);
        MutableGamePlayer current = active(game, playerId);
        current.assists = add(current.assists, 1L);
    }

    public synchronized void recordNexusDamage(
            GameInstance game,
            UUID playerId,
            int actualHealthRemoved,
            boolean finalBlow
    ) {
        if (actualHealthRemoved < 0) {
            throw new IllegalArgumentException(
                    "Nexus damage cannot be negative");
        }
        MutableStatistics total = player(game, playerId);
        total.nexusDamage = add(
                total.nexusDamage, actualHealthRemoved);
        total.nexusHits = add(total.nexusHits, 1L);
        if (finalBlow) {
            total.nexusFinalBlows = add(
                    total.nexusFinalBlows, 1L);
        }
        MutableGamePlayer current = active(game, playerId);
        current.nexusDamage = add(
                current.nexusDamage, actualHealthRemoved);
    }

    public synchronized void recordNexusHeal(
            GameInstance game,
            UUID playerId,
            int actualHealthRestored
    ) {
        if (actualHealthRestored < 0) {
            throw new IllegalArgumentException(
                    "Nexus healing cannot be negative");
        }
        MutableStatistics total = player(game, playerId);
        total.nexusHeals = add(
                total.nexusHeals, actualHealthRestored);
    }

    public synchronized void recordKitXp(
            GameInstance game,
            UUID playerId,
            long amount
    ) {
        if (amount < 0L) {
            throw new IllegalArgumentException(
                    "Earned kit XP cannot be negative");
        }
        MutableStatistics total = player(game, playerId);
        total.kitXpEarned = add(total.kitXpEarned, amount);
    }

    public synchronized void recordRankXp(
            GameInstance game,
            UUID playerId,
            long amount
    ) {
        if (amount < 0L) {
            throw new IllegalArgumentException(
                    "Earned Rank XP cannot be negative");
        }
        MutableStatistics total = player(game, playerId);
        total.rankXpEarned = add(total.rankXpEarned, amount);
    }

    public synchronized boolean complete(
            GameInstance game,
            TeamId winningTeam,
            Instant endedAt
    ) {
        GameInstance checkedGame = Objects.requireNonNull(game, "game");
        TeamId checkedWinner = Objects.requireNonNull(
                winningTeam, "winningTeam");
        if (!checkedGame.teams().configuredTeams()
                .contains(checkedWinner)) {
            throw new IllegalArgumentException(
                    "Winning team is not configured for this game");
        }
        if (completedGames.containsKey(checkedGame.id())) {
            return false;
        }
        Instant startedAt = checkedGame.startedAt().orElseThrow(() ->
                new IllegalStateException(
                        "A completed game needs a start timestamp"));
        Instant checkedEnd = Objects.requireNonNull(endedAt, "endedAt");
        long playedSeconds = Math.max(
                0L, Duration.between(startedAt, checkedEnd).toSeconds());
        GameStatisticsCategory category =
                category(checkedGame);
        ActiveGame active = activeGames.computeIfAbsent(
                checkedGame.id(), ignored -> new ActiveGame());
        Map<UUID, PlayerGameStatistics> rows = new LinkedHashMap<>();

        for (Map.Entry<UUID, TeamId> assignment :
                participationAssignments(checkedGame).entrySet()) {
            UUID playerId = assignment.getKey();
            TeamId team = assignment.getValue();
            MutableStatistics total = player(
                    category, playerId);
            total.gamesPlayed = add(total.gamesPlayed, 1L);
            total.timePlayedSeconds = add(
                    total.timePlayedSeconds, playedSeconds);
            boolean won = team == checkedWinner;
            if (won) {
                total.wins = add(total.wins, 1L);
            } else {
                total.losses = add(total.losses, 1L);
            }
            MutableGamePlayer row = active.players.getOrDefault(
                    playerId, new MutableGamePlayer());
            rows.put(playerId, new PlayerGameStatistics(
                    playerId,
                    team,
                    row.kills,
                    row.deaths,
                    row.assists,
                    row.nexusDamage,
                    won));
        }

        recordHostedGame(checkedGame, category);
        GameSessionRecord record = session(
                checkedGame,
                category,
                startedAt,
                checkedEnd,
                GameSessionRecord.EndReason.WIN,
                Optional.of(checkedWinner),
                rows);
        completedGames.put(checkedGame.id(), record);
        activeGames.remove(checkedGame.id());
        return true;
    }

    public synchronized boolean terminate(
            GameInstance game,
            GameSessionRecord.EndReason endReason,
            Instant endedAt
    ) {
        GameInstance checkedGame = Objects.requireNonNull(game, "game");
        GameSessionRecord.EndReason checkedReason = Objects.requireNonNull(
                endReason, "endReason");
        if (checkedReason == GameSessionRecord.EndReason.WIN) {
            throw new IllegalArgumentException(
                    "A win must use complete with its winning team");
        }
        if (completedGames.containsKey(checkedGame.id())) {
            return false;
        }
        Instant startedAt = checkedGame.startedAt().orElseThrow(() ->
                new IllegalStateException(
                        "A terminated game needs a start timestamp"));
        Instant checkedEnd = Objects.requireNonNull(endedAt, "endedAt");
        long playedSeconds = Math.max(
                0L, Duration.between(startedAt, checkedEnd).toSeconds());
        GameStatisticsCategory category = category(checkedGame);
        ActiveGame active = activeGames.computeIfAbsent(
                checkedGame.id(), ignored -> new ActiveGame());
        Map<UUID, PlayerGameStatistics> rows = new LinkedHashMap<>();
        for (Map.Entry<UUID, TeamId> assignment :
                participationAssignments(checkedGame).entrySet()) {
            UUID playerId = assignment.getKey();
            MutableStatistics total = player(category, playerId);
            total.gamesPlayed = add(total.gamesPlayed, 1L);
            total.timePlayedSeconds = add(
                    total.timePlayedSeconds, playedSeconds);
            MutableGamePlayer row = active.players.getOrDefault(
                    playerId, new MutableGamePlayer());
            rows.put(playerId, new PlayerGameStatistics(
                    playerId,
                    assignment.getValue(),
                    row.kills,
                    row.deaths,
                    row.assists,
                    row.nexusDamage,
                    false));
        }
        recordHostedGame(checkedGame, category);
        completedGames.put(
                checkedGame.id(),
                session(
                        checkedGame,
                        category,
                        startedAt,
                        checkedEnd,
                        checkedReason,
                        Optional.empty(),
                        rows));
        activeGames.remove(checkedGame.id());
        return true;
    }

    public synchronized void restoreCompleted(GameSessionRecord record) {
        GameSessionRecord checked = Objects.requireNonNull(record, "record");
        GameSessionRecord existing = completedGames.putIfAbsent(
                checked.gameId(), checked);
        if (existing != null && !existing.equals(checked)) {
            throw new IllegalArgumentException(
                    "Conflicting completed game ID: " + checked.gameId());
        }
    }

    public synchronized List<GameSessionRecord> completedGames() {
        return completedGames.values().stream()
                .sorted(Comparator.comparing(
                        GameSessionRecord::endedAt).reversed())
                .toList();
    }

    public synchronized List<GameSessionRecord> recentGames(
            UUID playerId,
            GameStatisticsCategory category,
            int limit
    ) {
        UUID checkedPlayer = Objects.requireNonNull(playerId, "playerId");
        GameStatisticsCategory checkedCategory =
                Objects.requireNonNull(category, "category");
        if (limit < 0) {
            throw new IllegalArgumentException(
                    "Recent-game limit cannot be negative");
        }
        return completedGames().stream()
                .filter(game -> game.category() == checkedCategory)
                .filter(game -> game.players().containsKey(checkedPlayer))
                .limit(limit)
                .toList();
    }

    private void recordHostedGame(
            GameInstance game,
            GameStatisticsCategory category
    ) {
        if (game.category() != GameCategory.HOSTED) {
            return;
        }
        game.hostId().ifPresent(hostId -> {
            MutableStatistics host = player(category, hostId);
            host.gamesHosted = add(host.gamesHosted, 1L);
        });
    }

    private static GameSessionRecord session(
            GameInstance game,
            GameStatisticsCategory category,
            Instant startedAt,
            Instant endedAt,
            GameSessionRecord.EndReason reason,
            Optional<TeamId> winner,
            Map<UUID, PlayerGameStatistics> rows
    ) {
        return new GameSessionRecord(
                GameSessionRecord.CURRENT_SCHEMA_VERSION,
                game.id(),
                category,
                game.mapTemplateId(),
                game.hostId(),
                game.visibility(),
                startedAt,
                endedAt,
                reason,
                winner,
                startingNexusHealth(game),
                game.modifiers().enabled(),
                game.kitRules().bannedKits(),
                game.kitBans().captains(),
                rows);
    }

    private MutableStatistics player(
            GameInstance game,
            UUID playerId
    ) {
        return player(category(game), playerId);
    }

    private MutableStatistics player(
            GameStatisticsCategory category,
            UUID playerId
    ) {
        return players.get(Objects.requireNonNull(category, "category"))
                .computeIfAbsent(
                        Objects.requireNonNull(playerId, "playerId"),
                        ignored -> new MutableStatistics());
    }

    private MutableGamePlayer active(
            GameInstance game,
            UUID playerId
    ) {
        Objects.requireNonNull(playerId, "playerId");
        category(game);
        return activeGames.computeIfAbsent(
                        game.id(), ignored -> new ActiveGame())
                .players.computeIfAbsent(
                        playerId, ignored -> new MutableGamePlayer());
    }

    private static GameStatisticsCategory category(GameInstance game) {
        return Objects.requireNonNull(game, "game")
                .rewardPolicy().statisticsCategory();
    }

    private static int startingNexusHealth(GameInstance game) {
        List<Integer> values = game.nexuses().snapshot().values().stream()
                .map(nexus -> nexus.startingHealth())
                .distinct()
                .toList();
        if (values.size() != 1) {
            throw new IllegalStateException(
                    "Session schema requires one shared starting Nexus HP");
        }
        return values.getFirst();
    }

    private static Map<UUID, TeamId> participationAssignments(
            GameInstance game
    ) {
        Map<UUID, TeamId> assignments = new LinkedHashMap<>(
                game.participantTeamHistory());
        assignments.putAll(game.teams().assignments());
        return Map.copyOf(assignments);
    }

    private static long add(long current, long increment) {
        if (increment < 0L) {
            throw new IllegalArgumentException(
                    "Statistics increment cannot be negative");
        }
        if (Long.MAX_VALUE - current < increment) {
            return Long.MAX_VALUE;
        }
        return current + increment;
    }

    private static final class ActiveGame {
        private final Map<UUID, MutableGamePlayer> players =
                new LinkedHashMap<>();
    }

    private static final class MutableGamePlayer {
        private long kills;
        private long deaths;
        private long assists;
        private long nexusDamage;
    }

    private static final class MutableStatistics {
        private long gamesPlayed;
        private long wins;
        private long losses;
        private long kills;
        private long bowKills;
        private long totalKills;
        private long deaths;
        private long assists;
        private long nexusDamage;
        private long nexusHits;
        private long nexusHeals;
        private long nexusFinalBlows;
        private long bossDamage;
        private long bossKills;
        private long rankXpEarned;
        private long kitXpEarned;
        private long timePlayedSeconds;
        private long gamesHosted;

        private MutableStatistics() {
        }

        private MutableStatistics(PlayerStatistics source) {
            gamesPlayed = source.gamesPlayed();
            wins = source.wins();
            losses = source.losses();
            kills = source.kills();
            bowKills = source.bowKills();
            totalKills = source.totalKills();
            deaths = source.deaths();
            assists = source.assists();
            nexusDamage = source.nexusDamage();
            nexusHits = source.nexusHits();
            nexusHeals = source.nexusHeals();
            nexusFinalBlows = source.nexusFinalBlows();
            bossDamage = source.bossDamage();
            bossKills = source.bossKills();
            rankXpEarned = source.rankXpEarned();
            kitXpEarned = source.kitXpEarned();
            timePlayedSeconds = source.timePlayedSeconds();
            gamesHosted = source.gamesHosted();
        }

        private PlayerStatistics snapshot() {
            return new PlayerStatistics(
                    gamesPlayed,
                    wins,
                    losses,
                    kills,
                    bowKills,
                    totalKills,
                    deaths,
                    assists,
                    nexusDamage,
                    nexusHits,
                    nexusHeals,
                    nexusFinalBlows,
                    bossDamage,
                    bossKills,
                    rankXpEarned,
                    kitXpEarned,
                    timePlayedSeconds,
                    gamesHosted);
        }
    }
}
