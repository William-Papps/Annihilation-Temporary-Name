package me.jadehypixel.annihilation.game.hosted;

import me.jadehypixel.annihilation.game.GamePhase;
import me.jadehypixel.annihilation.game.instance.GameCategory;
import me.jadehypixel.annihilation.game.instance.GameInstance;
import me.jadehypixel.annihilation.game.instance.GameInstanceManager;
import me.jadehypixel.annihilation.game.instance.GameLifecycleState;
import me.jadehypixel.annihilation.game.instance.GameStatisticsCategory;
import me.jadehypixel.annihilation.game.instance.GameTaskScope;
import me.jadehypixel.annihilation.game.modifier.GameModifierEngine;
import me.jadehypixel.annihilation.game.modifier.GameModifierRegistry;
import me.jadehypixel.annihilation.game.stats.GameSessionRecord;
import me.jadehypixel.annihilation.game.stats.GameStatisticsLedger;
import me.jadehypixel.annihilation.team.TeamId;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class HostedMatchRuntimeServiceTest {
    private static final UUID HOST =
            UUID.fromString("00000000-0000-0000-0000-000000000001");
    private static final UUID BLUE =
            UUID.fromString("00000000-0000-0000-0000-000000000002");
    private static final Instant NOW =
            Instant.parse("2026-07-29T00:00:00Z");

    @Test
    void twoHostedGamesAdvanceIndependentPhaseClocks() {
        Harness harness = new Harness();
        GameInstance first = game(HOST, "first");
        GameInstance second = game(UUID.randomUUID(), "second");
        harness.start(first);
        harness.start(second);

        harness.clockScheduler.run(0);
        harness.clockScheduler.run(0);

        assertEquals(GamePhase.PHASE_2,
                first.phases().current().orElseThrow());
        assertEquals(GamePhase.PHASE_1,
                second.phases().current().orElseThrow());
    }

    @Test
    void phaseFiveModifierDoublesPlayerDamageExactlyOnce() {
        Harness harness = new Harness();
        GameInstance game = game(HOST, "double");
        game.modifiers().enable(
                GameModifierRegistry.DOUBLE_NEXUS_DAMAGE_PHASE_5.value());
        harness.start(game);
        game.phases().set(GamePhase.PHASE_5);

        HostedMatchRuntimeService.NexusHit hit =
                harness.runtime.damageNexus(game, HOST, TeamId.BLUE);

        assertEquals(
                HostedMatchRuntimeService.NexusHitStatus.DAMAGED,
                hit.status());
        assertEquals(4, hit.damage());
        assertEquals(71, hit.currentHealth());
        assertEquals(4, harness.statistics.snapshot(
                HOST,
                GameStatisticsCategory.HOSTED_GAME_STATS).nexusDamage());
        assertEquals(0, harness.statistics.snapshot(
                HOST,
                GameStatisticsCategory.PUBLIC_GAME_STATS).nexusDamage());
    }

    @Test
    void nexusVictoryCompletesHostedStatsOnceAndStopsTasks() {
        Harness harness = new Harness();
        GameInstance game = game(HOST, "victory", 1);
        harness.start(game);
        game.phases().set(GamePhase.PHASE_2);

        harness.runtime.damageNexus(game, HOST, TeamId.BLUE);

        assertEquals(GameLifecycleState.ENDED, game.lifecycle());
        assertFalse(harness.runtime.active(game.id()));
        assertEquals(1, harness.statistics.snapshot(
                HOST,
                GameStatisticsCategory.HOSTED_GAME_STATS).wins());
        assertEquals(1, harness.statistics.snapshot(
                HOST,
                GameStatisticsCategory.HOSTED_GAME_STATS).gamesHosted());
        assertEquals(0, harness.statistics.snapshot(
                HOST,
                GameStatisticsCategory.PUBLIC_GAME_STATS).gamesPlayed());
        assertEquals(GameSessionRecord.EndReason.WIN,
                harness.events.endReasons.getFirst());
        assertTrue(harness.clockScheduler.tasks.getFirst().cancelled);
    }

    @Test
    void zeroPlayersAbandonsAfterGraceButOnePlayerContinues() {
        Harness harness = new Harness();
        GameInstance game = game(HOST, "empty");
        harness.online.add(HOST);
        harness.start(game);

        harness.clockScheduler.run(0);
        harness.clock.advance(Duration.ofSeconds(10));
        harness.clockScheduler.run(0);
        assertEquals(GameLifecycleState.RUNNING, game.lifecycle());

        harness.online.clear();
        harness.clockScheduler.run(0);
        harness.clock.advance(Duration.ofSeconds(29));
        harness.clockScheduler.run(0);
        assertEquals(GameLifecycleState.RUNNING, game.lifecycle());
        harness.clock.advance(Duration.ofSeconds(1));
        harness.clockScheduler.run(0);

        assertEquals(GameLifecycleState.ABANDONED, game.lifecycle());
        assertEquals(GameSessionRecord.EndReason.ABANDONED,
                harness.events.endReasons.getFirst());
        assertEquals(1, harness.statistics.snapshot(
                HOST,
                GameStatisticsCategory.HOSTED_GAME_STATS).gamesPlayed());
        assertEquals(0, harness.statistics.snapshot(
                HOST,
                GameStatisticsCategory.HOSTED_GAME_STATS).losses());
    }

    @Test
    void administrativeCancellationIsTerminalAndIdempotent() {
        Harness harness = new Harness();
        GameInstance game = game(HOST, "cancelled");
        harness.start(game);

        harness.runtime.cancel(game);
        harness.runtime.cancel(game);

        assertEquals(GameLifecycleState.ABANDONED, game.lifecycle());
        assertFalse(harness.runtime.active(game.id()));
        assertEquals(
                GameSessionRecord.EndReason.CANCELLED,
                harness.events.endReasons.getFirst());
        assertEquals(
                1,
                harness.statistics.snapshot(
                        HOST,
                        GameStatisticsCategory.HOSTED_GAME_STATS)
                        .gamesPlayed());
    }

    private static GameInstance game(UUID host, String suffix) {
        return game(host, suffix, 75);
    }

    private static GameInstance game(
            UUID host,
            String suffix,
            int nexusHealth
    ) {
        GameInstance game = GameInstance.builder(GameCategory.HOSTED)
                .displayId("hosted-" + suffix)
                .mapTemplateId("siege-1v1")
                .worldId("world-" + suffix)
                .hostId(host)
                .configuredTeams(Set.of(TeamId.RED, TeamId.BLUE))
                .startingNexusHealth(nexusHealth)
                .lifecycle(GameLifecycleState.LOBBY)
                .createdAt(NOW)
                .build();
        GameInstanceManager manager = new GameInstanceManager();
        manager.register(game);
        manager.assignParticipant(game.id(), host, TeamId.RED);
        manager.assignParticipant(game.id(), BLUE, TeamId.BLUE);
        return game;
    }

    private static final class Harness {
        private final MutableClock clock = new MutableClock(NOW);
        private final FakeScheduler clockScheduler =
                new FakeScheduler();
        private final FakeScheduler modifierScheduler =
                new FakeScheduler();
        private final GameStatisticsLedger statistics =
                new GameStatisticsLedger();
        private final RecordingEvents events = new RecordingEvents();
        private final Set<UUID> online = new HashSet<>();
        private final HostedMatchRuntimeService runtime;

        private Harness() {
            GameModifierEngine[] modifier = new GameModifierEngine[1];
            modifier[0] = new GameModifierEngine(
                    GameModifierRegistry.standard(),
                    modifierScheduler::schedule,
                    (game, team, damage) -> {
                        throw new AssertionError(
                                "Bleed was not expected in this test");
                    },
                    Duration.ofSeconds(120));
            runtime = new HostedMatchRuntimeService(
                    ignored -> Duration.ofSeconds(2),
                    Duration.ofSeconds(30),
                    clockScheduler::schedule,
                    online::contains,
                    modifier[0],
                    statistics,
                    events,
                    clock);
        }

        private void start(GameInstance game) {
            assertEquals(
                    HostedGameRuleService.RuntimeResult.STARTED,
                    runtime.start(game));
            game.transitionTo(GameLifecycleState.RUNNING, clock.instant());
        }
    }

    private static final class RecordingEvents
            implements HostedMatchRuntimeService.Events {
        private final List<GameSessionRecord.EndReason> endReasons =
                new ArrayList<>();

        @Override
        public void onStarted(GameInstance game) {
        }

        @Override
        public void onClock(
                GameInstance game,
                GamePhase phase,
                int remainingSeconds
        ) {
        }

        @Override
        public void onPhaseChanged(
                GameInstance game,
                GamePhase phase,
                int remainingSeconds
        ) {
        }

        @Override
        public void onNexusDamaged(
                GameInstance game,
                UUID attackerId,
                TeamId nexusTeam,
                int damage,
                int currentHealth,
                boolean destroyed
        ) {
        }

        @Override
        public void onUnattributedNexusDamage(
                GameInstance game,
                TeamId nexusTeam,
                int damage,
                int currentHealth
        ) {
        }

        @Override
        public void onEnded(
                GameInstance game,
                Optional<TeamId> winner,
                GameSessionRecord.EndReason reason
        ) {
            endReasons.add(reason);
        }
    }

    private static final class FakeScheduler {
        private final List<FakeTask> tasks = new ArrayList<>();

        private GameTaskScope.CancellableTask schedule(
                Duration interval,
                Runnable action
        ) {
            FakeTask task = new FakeTask(action);
            tasks.add(task);
            return task;
        }

        private void run(int index) {
            FakeTask task = tasks.get(index);
            if (!task.cancelled) {
                task.action.run();
            }
        }
    }

    private static final class FakeTask
            implements GameTaskScope.CancellableTask {
        private final Runnable action;
        private boolean cancelled;

        private FakeTask(Runnable action) {
            this.action = action;
        }

        @Override
        public void cancel() {
            cancelled = true;
        }

        @Override
        public boolean isCancelled() {
            return cancelled;
        }
    }

    private static final class MutableClock extends Clock {
        private Instant now;

        private MutableClock(Instant now) {
            this.now = now;
        }

        private void advance(Duration duration) {
            now = now.plus(duration);
        }

        @Override
        public ZoneId getZone() {
            return ZoneId.of("UTC");
        }

        @Override
        public Clock withZone(ZoneId zone) {
            return this;
        }

        @Override
        public Instant instant() {
            return now;
        }
    }
}
