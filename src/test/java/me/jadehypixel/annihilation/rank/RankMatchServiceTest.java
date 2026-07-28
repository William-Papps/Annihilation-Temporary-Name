package me.jadehypixel.annihilation.rank;

import me.jadehypixel.annihilation.team.TeamId;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.logging.Logger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RankMatchServiceTest {
    private static final Instant START = Instant.parse("2026-07-25T00:00:00Z");

    private UUID killer;
    private UUID victim;
    private UUID assistant;
    private DefaultRankXpService rankXp;
    private List<RankMatchSummary> summaries;
    private AtomicInteger capNotices;
    private RankMatchService matches;

    @BeforeEach
    void setUp() {
        killer = UUID.randomUUID();
        victim = UUID.randomUUID();
        assistant = UUID.randomUUID();
        rankXp = new DefaultRankXpService(
                new RankService(), ignored -> {
                }, ignored -> {
                }, Logger.getAnonymousLogger(), 250L);
        summaries = new ArrayList<>();
        capNotices = new AtomicInteger();
        matches = new RankMatchService(
                rankXp, Logger.getAnonymousLogger(), summaries::add,
                ignored -> capNotices.incrementAndGet());
    }

    @Test
    void repeatedVictimKillsUseOneOneHalfHalfZeroScaling() {
        start(defaultSettings());
        Instant now = START.plusSeconds(16);

        for (int kill = 0; kill < 5; kill++) {
            Instant death = now.plusSeconds(kill * 16L);
            matches.processDeath(killer, victim, false, false, death);
            matches.onRespawn(victim, death);
        }

        assertEquals(54L, rankXp.getRankXp(killer));
        assertEquals(4, matches.snapshot(killer).orElseThrow().killsRewarded());
    }

    @Test
    void assistRequiresTwentyPercentAndCannotDuplicateForOneDeath() {
        start(defaultSettings());
        Instant death = START.plusSeconds(16);
        matches.recordDamage(killer, victim, 8.0D, death.minusSeconds(1));
        matches.recordDamage(assistant, victim, 2.0D, death.minusSeconds(1));

        RankMatchService.DeathReward first =
                matches.processDeath(killer, victim, false, false, death);
        RankMatchService.DeathReward duplicate =
                matches.processDeath(killer, victim, false, false, death);

        assertEquals(List.of(assistant), first.assistedPlayers());
        assertTrue(duplicate.assistedPlayers().isEmpty());
        assertEquals(8L, rankXp.getRankXp(assistant));
        assertEquals(1, matches.snapshot(assistant).orElseThrow().assistsRewarded());
    }

    @Test
    void assistPercentageCountsOnlyDamageInsideTheConfiguredWindow() {
        start(defaultSettings());
        Instant death = START.plusSeconds(30);
        matches.recordDamage(assistant, victim, 100.0D, death.minusSeconds(11));
        matches.recordDamage(assistant, victim, 1.0D, death.minusSeconds(1));
        matches.recordDamage(killer, victim, 9.0D, death.minusSeconds(1));

        RankMatchService.DeathReward reward =
                matches.processDeath(killer, victim, false, false, death);

        assertTrue(reward.assistedPlayers().isEmpty());
        assertEquals(0L, rankXp.getRankXp(assistant));
    }

    @Test
    void nexusHitIdentityAndPerPlayerCapPreventDuplicateHealthRewards() {
        start(defaultSettings());
        UUID firstHit = UUID.randomUUID();

        matches.recordNexusDamage(firstHit, killer, 20);
        matches.recordNexusDamage(firstHit, killer, 20);
        RankXpAwardResult capped =
                matches.recordNexusDamage(UUID.randomUUID(), killer, 20);

        assertEquals(90L, rankXp.getRankXp(killer));
        assertEquals(90L, matches.snapshot(killer).orElseThrow().nexusXpRewarded());
        assertTrue(capped.cappedByMatch());
    }

    @Test
    void overallMatchCapReducesAwardsAndNotifiesOnlyOnce() {
        start(settings(20L, 90L, 300L, 0.5D));
        Instant death = START.plusSeconds(16);

        matches.processDeath(killer, victim, false, true, death);
        matches.onRespawn(victim, death);
        matches.processDeath(killer, victim, false, true, death.plusSeconds(1));

        RankMatchSessionSnapshot snapshot = matches.snapshot(killer).orElseThrow();
        assertEquals(20L, snapshot.rankXpEarned());
        assertTrue(snapshot.capMessageSent());
        assertEquals(1, capNotices.get());
    }

    @Test
    void activePlayAndMatchResultAwardOnceAfterEligibleParticipation() {
        start(defaultSettings());
        for (int minute = 1; minute <= 5; minute++) {
            Instant tick = START.plusSeconds(minute * 60L);
            matches.recordActivity(killer, tick);
            matches.tickActivePlay(tick, ignored -> true);
        }

        matches.completeMatch(TeamId.RED, START.plusSeconds(300), ignored -> true);
        matches.completeMatch(TeamId.RED, START.plusSeconds(300), ignored -> true);

        assertEquals(135L, rankXp.getRankXp(killer));
        assertEquals(1, summaries.size());
        RankMatchSessionSnapshot snapshot = matches.snapshot(killer).orElseThrow();
        assertEquals(5, snapshot.activeMinutesRewarded());
        assertTrue(snapshot.matchCompletionProcessed());
    }

    @Test
    void inactiveOrShortParticipationDoesNotReceiveMatchResult() {
        start(defaultSettings());
        matches.completeMatch(TeamId.RED, START.plusSeconds(299), ignored -> true);

        assertEquals(0L, rankXp.getRankXp(killer));
        assertTrue(matches.snapshot(killer).orElseThrow().matchCompletionProcessed());
    }

    @Test
    void lateParticipantReceivesOneMatchSessionWithTheirChosenTeam() {
        start(defaultSettings());
        UUID latePlayer = UUID.randomUUID();

        assertTrue(matches.joinMatch(
                latePlayer, TeamId.BLUE, START.plusSeconds(60)));
        assertTrue(matches.joinMatch(
                latePlayer, TeamId.BLUE, START.plusSeconds(61)));
        assertFalse(matches.joinMatch(
                latePlayer, TeamId.RED, START.plusSeconds(62)));
        assertTrue(matches.snapshot(latePlayer).isPresent());

        matches.processDeath(
                killer,
                latePlayer,
                false,
                false,
                START.plusSeconds(76));
        assertEquals(18L, rankXp.getRankXp(killer));
    }

    private void start(RankProgressionSettings settings) {
        matches.startMatch(
                "test-match",
                Map.of(killer, TeamId.RED, assistant, TeamId.RED, victim, TeamId.BLUE),
                settings,
                START);
    }

    private static RankProgressionSettings defaultSettings() {
        return settings(750L, 90L, 300L, 0.5D);
    }

    private static RankProgressionSettings settings(
            long maximumPerMatch,
            long nexusCap,
            long minimumPlaytimeSeconds,
            double minimumActiveFraction
    ) {
        return new RankProgressionSettings(
                true,
                18L,
                8L,
                7L,
                3L,
                nexusCap,
                25L,
                25L,
                25L,
                100L,
                40L,
                2L,
                50L,
                maximumPerMatch,
                Duration.ofSeconds(minimumPlaytimeSeconds),
                Duration.ofSeconds(10),
                0.20D,
                Duration.ofSeconds(15),
                Duration.ofSeconds(600),
                List.of(1.0D, 1.0D, 0.5D, 0.5D, 0.0D),
                Duration.ofSeconds(60),
                minimumActiveFraction,
                50.0D,
                250L,
                "minecraft:ui_toast_challenge_complete",
                1.0F,
                1.0F,
                true,
                true,
                true,
                true,
                true);
    }
}
