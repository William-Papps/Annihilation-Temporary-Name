package me.jadehypixel.annihilation.rank;

import me.jadehypixel.annihilation.team.TeamId;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.function.Predicate;
import java.util.logging.Logger;

/**
 * Match-scoped anti-farm, contribution, cap, activity and result accounting.
 * Bukkit event interpretation stays outside this pure state owner.
 */
public final class RankMatchService {
    private static final long ACTIVE_MINUTE_MILLIS = Duration.ofMinutes(1).toMillis();

    private final RankXpService rankXp;
    private final Logger logger;
    private final Consumer<RankMatchSummary> summaries;
    private final Consumer<UUID> capNotifier;
    private String matchId;
    private RankProgressionSettings settings;
    private final Map<UUID, Session> sessions = new HashMap<>();
    private final Map<UUID, Map<UUID, DamageContribution>> damageByVictim = new HashMap<>();
    private final Set<UUID> processedNexusHits = new HashSet<>();
    private final Set<UUID> deadUntilRespawn = new HashSet<>();

    public RankMatchService(
            RankXpService rankXp, Logger logger, Consumer<RankMatchSummary> summaries) {
        this(rankXp, logger, summaries, ignored -> {
        });
    }

    public RankMatchService(
            RankXpService rankXp,
            Logger logger,
            Consumer<RankMatchSummary> summaries,
            Consumer<UUID> capNotifier
    ) {
        this.rankXp = Objects.requireNonNull(rankXp, "rankXp");
        this.logger = Objects.requireNonNull(logger, "logger");
        this.summaries = Objects.requireNonNull(summaries, "summaries");
        this.capNotifier = Objects.requireNonNull(capNotifier, "capNotifier");
    }

    public void startMatch(
            String matchId,
            Map<UUID, TeamId> participants,
            RankProgressionSettings settings,
            Instant now
    ) {
        String checkedId = Objects.requireNonNull(matchId, "matchId").trim();
        if (checkedId.isEmpty()) {
            throw new IllegalArgumentException("matchId cannot be blank");
        }
        clear();
        this.matchId = checkedId;
        this.settings = Objects.requireNonNull(settings, "settings");
        long timestamp = millis(now);
        Objects.requireNonNull(participants, "participants").forEach((playerId, team) ->
                sessions.put(
                        Objects.requireNonNull(playerId, "playerId"),
                        new Session(
                                Objects.requireNonNull(team, "team"),
                                timestamp,
                                rankXp.getRankForXp(rankXp.getRankXp(playerId)),
                                timestamp + settings.respawnProtection().toMillis())));
    }

    public boolean isRunning() {
        return matchId != null;
    }

    public boolean joinMatch(UUID playerId, TeamId team, Instant now) {
        UUID checkedPlayer = Objects.requireNonNull(playerId, "playerId");
        TeamId checkedTeam = Objects.requireNonNull(team, "team");
        if (!enabled()) {
            return false;
        }
        Session existing = sessions.get(checkedPlayer);
        if (existing != null) {
            return existing.team == checkedTeam;
        }
        long timestamp = millis(now);
        sessions.put(
                checkedPlayer,
                new Session(
                        checkedTeam,
                        timestamp,
                        rankXp.getRankForXp(rankXp.getRankXp(checkedPlayer)),
                        timestamp + settings.respawnProtection().toMillis()));
        return true;
    }

    public Optional<String> matchId() {
        return Optional.ofNullable(matchId);
    }

    public void recordActivity(UUID playerId, Instant now) {
        Session session = sessions.get(Objects.requireNonNull(playerId, "playerId"));
        if (session != null) {
            session.lastActivityAt = millis(now);
        }
    }

    public void tickActivePlay(Instant now, Predicate<UUID> onlineAndPlaying) {
        if (!enabled()) {
            return;
        }
        long timestamp = millis(now);
        Predicate<UUID> eligibility = Objects.requireNonNull(
                onlineAndPlaying, "onlineAndPlaying");
        sessions.forEach((playerId, session) -> {
            long elapsed = Math.max(0L, timestamp - session.lastActivityTickAt);
            session.lastActivityTickAt = timestamp;
            if (!eligibility.test(playerId)
                    || timestamp - session.lastActivityAt > settings.activeTimeout().toMillis()) {
                return;
            }
            session.activeMillis = Math.addExact(session.activeMillis, elapsed);
            while (session.activeMillis
                    >= (long) (session.activeMinutesRewarded + 1) * ACTIVE_MINUTE_MILLIS
                    && session.activeXpRewarded < settings.activeMinuteMatchCap()) {
                long permitted = Math.min(
                        settings.activeMinute(),
                        settings.activeMinuteMatchCap() - session.activeXpRewarded);
                RankXpAwardResult result = award(
                        playerId, session, permitted, RankXpAwardReason.ACTIVE_PLAY);
                if (result.amountActuallyAwarded() <= 0L) {
                    return;
                }
                session.activeXpRewarded += result.amountActuallyAwarded();
                session.activeMinutesRewarded++;
            }
        });
    }

    public void recordDamage(
            UUID attackerId, UUID victimId, double finalDamage, Instant now) {
        if (!enabled() || !Double.isFinite(finalDamage) || finalDamage <= 0.0D
                || Objects.equals(attackerId, victimId)) {
            return;
        }
        Session attacker = sessions.get(attackerId);
        Session victim = sessions.get(victimId);
        if (attacker == null || victim == null || attacker.team == victim.team) {
            return;
        }
        long timestamp = millis(now);
        damageByVictim.computeIfAbsent(victimId, ignored -> new HashMap<>())
                .computeIfAbsent(attackerId, ignored -> new DamageContribution())
                .record(finalDamage, timestamp);
        attacker.lastActivityAt = timestamp;
    }

    public DeathReward processDeath(
            UUID killerId,
            UUID victimId,
            boolean victimProtected,
            boolean defensiveKill,
            Instant now
    ) {
        UUID checkedVictim = Objects.requireNonNull(victimId, "victimId");
        if (!enabled() || !deadUntilRespawn.add(checkedVictim)) {
            cleanupVictimDamage(checkedVictim);
            return DeathReward.none();
        }
        long timestamp = millis(now);
        Session killer = killerId == null ? null : sessions.get(killerId);
        Session victim = sessions.get(checkedVictim);
        if (killer == null || victim == null || Objects.equals(killerId, checkedVictim)
                || killer.team == victim.team || victimProtected
                || timestamp < victim.respawnProtectedUntil) {
            cleanupVictimDamage(checkedVictim);
            return DeathReward.none();
        }

        int repeatNumber = repeatedKillNumber(killer, checkedVictim, timestamp);
        double scale = repeatScale(repeatNumber);
        long killRequested = scaled(settings.playerKill(), scale);
        long defensiveRequested = defensiveKill
                ? scaled(settings.defensiveKillBonus(), scale) : 0L;
        long killAwarded = award(
                killerId, killer, killRequested, RankXpAwardReason.PLAYER_KILL)
                .amountActuallyAwarded();
        long defensiveAwarded = award(
                killerId, killer, defensiveRequested, RankXpAwardReason.DEFENSIVE_KILL)
                .amountActuallyAwarded();
        if (killAwarded > 0L) {
            killer.killsRewarded++;
        }
        if (defensiveAwarded > 0L) {
            killer.defensiveKills++;
        }
        killer.lastActivityAt = timestamp;

        List<UUID> assisted = new ArrayList<>();
        Map<UUID, DamageContribution> contributions = damageByVictim.getOrDefault(
                checkedVictim, Map.of());
        long window = settings.assistWindow().toMillis();
        Map<UUID, Double> recentDamage = new HashMap<>();
        double totalRecentDamage = 0.0D;
        for (Map.Entry<UUID, DamageContribution> entry : contributions.entrySet()) {
            double damage = entry.getValue().recentDamage(timestamp, window);
            if (damage > 0.0D) {
                recentDamage.put(entry.getKey(), damage);
                totalRecentDamage += damage;
            }
        }
        if (totalRecentDamage > 0.0D) {
            for (Map.Entry<UUID, Double> entry : recentDamage.entrySet()) {
                UUID assisterId = entry.getKey();
                Session assister = sessions.get(assisterId);
                if (assister == null || assisterId.equals(killerId)
                        || assister.team != killer.team
                        || entry.getValue() / totalRecentDamage
                        < settings.minimumAssistDamageFraction()) {
                    continue;
                }
                long received = award(
                        assisterId, assister, settings.assist(), RankXpAwardReason.ASSIST)
                        .amountActuallyAwarded();
                if (received > 0L) {
                    assister.assistsRewarded++;
                    assister.lastActivityAt = timestamp;
                    assisted.add(assisterId);
                }
            }
        }
        cleanupVictimDamage(checkedVictim);
        return new DeathReward(killAwarded, defensiveAwarded, List.copyOf(assisted));
    }

    public void onRespawn(UUID playerId, Instant now) {
        UUID checked = Objects.requireNonNull(playerId, "playerId");
        deadUntilRespawn.remove(checked);
        Session session = sessions.get(checked);
        if (session != null) {
            session.respawnProtectedUntil =
                    millis(now) + settings.respawnProtection().toMillis();
        }
    }

    public RankXpAwardResult recordNexusDamage(
            UUID hitId, UUID attackerId, int actualHealthRemoved) {
        Objects.requireNonNull(hitId, "hitId");
        if (!enabled() || actualHealthRemoved <= 0 || !processedNexusHits.add(hitId)) {
            return noChange(attackerId);
        }
        Session session = sessions.get(attackerId);
        if (session == null) {
            return noChange(attackerId);
        }
        long requested = Math.multiplyExact(
                actualHealthRemoved, settings.nexusDamagePerHealth());
        long remainingNexusCap = Math.max(
                0L, settings.nexusDamageMatchCap() - session.nexusXpRewarded);
        long permitted = Math.min(requested, remainingNexusCap);
        RankXpAwardResult result = award(
                attackerId, session, permitted, RankXpAwardReason.NEXUS_DAMAGE)
                .withMatchCap(requested);
        if (result.amountActuallyAwarded() > 0L) {
            session.nexusXpRewarded += result.amountActuallyAwarded();
            if (settings.nexusDamagePerHealth() > 0L) {
                session.nexusDamageHealthRewarded +=
                        result.amountActuallyAwarded() / settings.nexusDamagePerHealth();
            }
        }
        return result;
    }

    public void recordNexusDestroyed(
            TeamId attackingTeam,
            UUID finalHitPlayer,
            Instant now,
            Predicate<UUID> onlineAndPlaying
    ) {
        if (!enabled()) {
            return;
        }
        long timestamp = millis(now);
        Predicate<UUID> playing = Objects.requireNonNull(
                onlineAndPlaying, "onlineAndPlaying");
        sessions.forEach((playerId, session) -> {
            if (session.team != attackingTeam
                    || !playing.test(playerId)
                    || session.lastActivityAt == Long.MIN_VALUE / 2L
                    || timestamp - session.lastActivityAt > settings.activeTimeout().toMillis()) {
                return;
            }
            award(playerId, session, settings.enemyNexusDestroyedTeam(),
                    RankXpAwardReason.NEXUS_DESTROYED_TEAM);
        });
        Session finalHitter = sessions.get(finalHitPlayer);
        if (finalHitter != null && finalHitter.team == attackingTeam) {
            award(finalHitPlayer, finalHitter, settings.enemyNexusFinalHit(),
                    RankXpAwardReason.NEXUS_FINAL_HIT);
        }
    }

    public void completeMatch(
            TeamId winningTeam, Instant now, Predicate<UUID> onlineAndPlaying) {
        if (!enabled()) {
            return;
        }
        long timestamp = millis(now);
        Predicate<UUID> playing = Objects.requireNonNull(
                onlineAndPlaying, "onlineAndPlaying");
        sessions.forEach((playerId, session) -> {
            if (session.matchCompletionProcessed) {
                logger.warning("Duplicate Rank XP match result rejected match=" + matchId
                        + " player=" + playerId);
                return;
            }
            session.matchCompletionProcessed = true;
            long playtime = Math.max(0L, timestamp - session.joinedAt);
            double activeFraction = playtime == 0L ? 0.0D
                    : Math.min(1.0D, session.activeMillis / (double) playtime);
            if (!playing.test(playerId)
                    || playtime < settings.minimumMatchPlaytime().toMillis()
                    || activeFraction < settings.minimumMatchActiveFraction()) {
                return;
            }
            award(playerId, session, settings.matchCompletion(),
                    RankXpAwardReason.MATCH_COMPLETION);
            award(playerId, session,
                    session.team == winningTeam ? settings.matchWin() : settings.matchLoss(),
                    session.team == winningTeam
                            ? RankXpAwardReason.MATCH_WIN : RankXpAwardReason.MATCH_LOSS);
            if (session.rankXpEarned > 0L) {
                summaries.accept(new RankMatchSummary(
                        playerId,
                        session.rankXpEarned,
                        session.startingRank,
                        rankXp.getRankForXp(rankXp.getRankXp(playerId)),
                        session.breakdown));
            }
        });
    }

    public void removeTransientPlayerData(UUID playerId) {
        UUID checked = Objects.requireNonNull(playerId, "playerId");
        damageByVictim.remove(checked);
        damageByVictim.values().forEach(contributions -> contributions.remove(checked));
    }

    public Optional<RankMatchSessionSnapshot> snapshot(UUID playerId) {
        Session session = sessions.get(Objects.requireNonNull(playerId, "playerId"));
        return session == null ? Optional.empty() : Optional.of(new RankMatchSessionSnapshot(
                session.rankXpEarned,
                session.killsRewarded,
                session.assistsRewarded,
                session.defensiveKills,
                session.nexusDamageHealthRewarded,
                session.nexusXpRewarded,
                session.activeMinutesRewarded,
                session.matchCompletionProcessed,
                session.capMessageSent));
    }

    public void abortMatch() {
        clear();
    }

    public void clearCompletedMatch() {
        clear();
    }

    private RankXpAwardResult award(
            UUID playerId, Session session, long requested, RankXpAwardReason reason) {
        if (requested <= 0L) {
            return noChange(playerId);
        }
        long remaining = Math.max(0L, settings.maximumPerMatch() - session.rankXpEarned);
        long permitted = Math.min(requested, remaining);
        if (permitted == 0L) {
            if (!session.capMessageSent) {
                session.capMessageSent = true;
                capNotifier.accept(playerId);
                logger.info("Rank XP match cap reached match=" + matchId + " player=" + playerId
                        + " cap=" + settings.maximumPerMatch());
            }
            return noChange(playerId).withMatchCap(requested);
        }
        RankXpAwardResult result = rankXp.addRankXp(playerId, permitted, reason)
                .withMatchCap(requested);
        long awarded = result.amountActuallyAwarded();
        if (awarded > 0L) {
            session.rankXpEarned += awarded;
            session.breakdown.merge(reason, awarded, Long::sum);
        }
        if (permitted < requested && !session.capMessageSent) {
            session.capMessageSent = true;
            capNotifier.accept(playerId);
            logger.info("Rank XP award reduced by match cap match=" + matchId
                    + " player=" + playerId + " requested=" + requested
                    + " awarded=" + awarded);
        }
        return result;
    }

    private int repeatedKillNumber(Session killer, UUID victimId, long timestamp) {
        Deque<Long> kills = killer.repeatedVictimKills.computeIfAbsent(
                victimId, ignored -> new ArrayDeque<>());
        long cutoff = timestamp - settings.repeatedKillWindow().toMillis();
        while (!kills.isEmpty() && kills.peekFirst() < cutoff) {
            kills.removeFirst();
        }
        kills.addLast(timestamp);
        return kills.size();
    }

    private double repeatScale(int killNumber) {
        int index = Math.min(killNumber - 1, settings.repeatedKillScales().size() - 1);
        return settings.repeatedKillScales().get(index);
    }

    private static long scaled(long amount, double scale) {
        return (long) Math.floor(amount * scale);
    }

    private RankXpAwardResult noChange(UUID playerId) {
        long current = playerId == null ? 0L : rankXp.getRankXp(playerId);
        RankDefinition rank = rankXp.getRankForXp(current);
        return new RankXpAwardResult(
                current, current, 0L, 0L, rank, rank, false, false, false);
    }

    private void cleanupVictimDamage(UUID victimId) {
        damageByVictim.remove(victimId);
    }

    private boolean enabled() {
        return matchId != null && settings != null && settings.enabled();
    }

    private void clear() {
        matchId = null;
        settings = null;
        sessions.clear();
        damageByVictim.clear();
        processedNexusHits.clear();
        deadUntilRespawn.clear();
    }

    private static long millis(Instant instant) {
        return Objects.requireNonNull(instant, "instant").toEpochMilli();
    }

    public record DeathReward(
            long killRankXp,
            long defensiveRankXp,
            List<UUID> assistedPlayers
    ) {
        public DeathReward {
            assistedPlayers = List.copyOf(Objects.requireNonNull(
                    assistedPlayers, "assistedPlayers"));
        }

        public static DeathReward none() {
            return new DeathReward(0L, 0L, List.of());
        }
    }

    private static final class DamageContribution {
        private final Deque<DamageHit> hits = new ArrayDeque<>();

        private void record(double damage, long timestamp) {
            hits.addLast(new DamageHit(damage, timestamp));
        }

        private double recentDamage(long timestamp, long window) {
            long cutoff = timestamp - window;
            while (!hits.isEmpty() && hits.peekFirst().timestamp < cutoff) {
                hits.removeFirst();
            }
            return hits.stream().mapToDouble(DamageHit::damage).sum();
        }
    }

    private record DamageHit(double damage, long timestamp) {
    }

    private static final class Session {
        private final TeamId team;
        private final long joinedAt;
        private final RankDefinition startingRank;
        private final EnumMap<RankXpAwardReason, Long> breakdown =
                new EnumMap<>(RankXpAwardReason.class);
        private final Map<UUID, Deque<Long>> repeatedVictimKills = new HashMap<>();
        private long lastActivityAt = Long.MIN_VALUE / 2L;
        private long lastActivityTickAt;
        private long activeMillis;
        private long respawnProtectedUntil;
        private long rankXpEarned;
        private long nexusDamageHealthRewarded;
        private long nexusXpRewarded;
        private long activeXpRewarded;
        private int killsRewarded;
        private int assistsRewarded;
        private int defensiveKills;
        private int activeMinutesRewarded;
        private boolean matchCompletionProcessed;
        private boolean capMessageSent;

        private Session(
                TeamId team,
                long joinedAt,
                RankDefinition startingRank,
                long respawnProtectedUntil
        ) {
            this.team = team;
            this.joinedAt = joinedAt;
            this.startingRank = startingRank;
            this.lastActivityTickAt = joinedAt;
            this.respawnProtectedUntil = respawnProtectedUntil;
        }
    }
}
