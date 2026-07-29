package me.jadehypixel.annihilation.game.hosted;

import me.jadehypixel.annihilation.game.GamePhase;
import me.jadehypixel.annihilation.game.instance.GameCategory;
import me.jadehypixel.annihilation.game.instance.GameInstance;
import me.jadehypixel.annihilation.game.instance.GameLifecycleState;
import me.jadehypixel.annihilation.game.instance.GameTaskScope;
import me.jadehypixel.annihilation.game.modifier.GameModifierEngine;
import me.jadehypixel.annihilation.game.stats.GameSessionRecord;
import me.jadehypixel.annihilation.game.stats.GameStatisticsLedger;
import me.jadehypixel.annihilation.team.TeamId;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Function;
import java.util.function.Predicate;

/**
 * Instance-owned Hosted match state machine.
 *
 * <p>Paper concerns are ports. This service owns phase progression, Nexus
 * mutation, modifier hooks, zero-player abandonment, terminal statistics and
 * exactly-once cleanup for every Hosted game.</p>
 */
public final class HostedMatchRuntimeService implements AutoCloseable {
    private static final Duration CLOCK_INTERVAL = Duration.ofSeconds(1);

    private final Function<GamePhase, Duration> phaseDuration;
    private final Duration abandonmentGrace;
    private final Scheduler scheduler;
    private final Predicate<UUID> activePlayer;
    private final GameModifierEngine modifiers;
    private final GameStatisticsLedger statistics;
    private final Events events;
    private final Clock clock;
    private final Map<UUID, RuntimeState> active = new LinkedHashMap<>();

    public HostedMatchRuntimeService(
            Function<GamePhase, Duration> phaseDuration,
            Duration abandonmentGrace,
            Scheduler scheduler,
            Predicate<UUID> activePlayer,
            GameModifierEngine modifiers,
            GameStatisticsLedger statistics,
            Events events,
            Clock clock
    ) {
        this.phaseDuration = Objects.requireNonNull(
                phaseDuration, "phaseDuration");
        this.abandonmentGrace = requirePositive(
                abandonmentGrace, "abandonmentGrace");
        this.scheduler = Objects.requireNonNull(scheduler, "scheduler");
        this.activePlayer = Objects.requireNonNull(
                activePlayer, "activePlayer");
        this.modifiers = Objects.requireNonNull(modifiers, "modifiers");
        this.statistics = Objects.requireNonNull(statistics, "statistics");
        this.events = Objects.requireNonNull(events, "events");
        this.clock = Objects.requireNonNull(clock, "clock");
    }

    public synchronized HostedGameRuleService.RuntimeResult start(
            GameInstance game
    ) {
        GameInstance checked = requireHosted(game);
        if (checked.lifecycle() != GameLifecycleState.LOBBY
                || active.containsKey(checked.id())) {
            return HostedGameRuleService.RuntimeResult.FAILED;
        }
        if (checked.teams().assignments().isEmpty()) {
            return HostedGameRuleService.RuntimeResult.FAILED;
        }

        checked.nexuses().reset();
        GamePhase phase = checked.phases().startRound();
        RuntimeState state = new RuntimeState(
                checked, seconds(phaseDuration.apply(phase)));
        active.put(checked.id(), state);
        try {
            events.onStarted(checked);
            GameTaskScope.CancellableTask task =
                    scheduler.scheduleRepeating(
                            CLOCK_INTERVAL, () -> tick(checked.id()));
            state.clockTask = checked.tasks().track(task);
            return HostedGameRuleService.RuntimeResult.STARTED;
        } catch (RuntimeException failure) {
            active.remove(checked.id());
            checked.phases().endRound();
            if (state.clockTask != null) {
                state.clockTask.cancel();
                checked.tasks().release(state.clockTask);
            }
            events.onStartFailed(checked, failure);
            return HostedGameRuleService.RuntimeResult.FAILED;
        }
    }

    public synchronized boolean active(UUID gameId) {
        return active.containsKey(Objects.requireNonNull(
                gameId, "gameId"));
    }

    public synchronized Optional<Snapshot> snapshot(UUID gameId) {
        RuntimeState state = active.get(Objects.requireNonNull(
                gameId, "gameId"));
        if (state == null) {
            return Optional.empty();
        }
        return Optional.of(new Snapshot(
                state.remainingPhaseSeconds,
                state.emptySince));
    }

    public NexusHit damageNexus(
            GameInstance game,
            UUID attackerId,
            TeamId nexusTeam
    ) {
        GameInstance checked = requireActive(game);
        UUID checkedAttacker = Objects.requireNonNull(
                attackerId, "attackerId");
        TeamId checkedNexus = Objects.requireNonNull(
                nexusTeam, "nexusTeam");
        TeamId attackerTeam = checked.teams().teamOf(checkedAttacker)
                .orElseThrow(() -> new IllegalArgumentException(
                        "Nexus attacker is not assigned to a team"));
        if (attackerTeam == checkedNexus) {
            return NexusHit.ownNexus(currentHealth(
                    checked, checkedNexus));
        }
        GamePhase phase = checked.phases().current().orElseThrow();
        if (!phase.nexusVulnerable()) {
            return NexusHit.protectedNexus(currentHealth(
                    checked, checkedNexus));
        }
        if (checked.nexuses().require(checkedNexus).destroyed()) {
            return NexusHit.alreadyDestroyed();
        }

        int requested = modifiers.playerNexusDamage(
                checked, phase, phase.nexusDamage());
        int actual = checked.nexuses().damage(
                checkedNexus, requested);
        int current = currentHealth(checked, checkedNexus);
        boolean destroyed = current == 0;
        statistics.recordNexusDamage(
                checked, checkedAttacker, actual, destroyed);
        events.onNexusDamaged(
                checked, checkedAttacker, checkedNexus,
                actual, current, destroyed);
        if (destroyed) {
            winningTeam(checked).ifPresent(
                    winner -> finish(checked, winner));
        }
        return NexusHit.damaged(actual, current, destroyed);
    }

    public void damageNexusWithoutPlayer(
            GameInstance game,
            TeamId nexusTeam,
            int damage
    ) {
        GameInstance checked = requireActive(game);
        TeamId checkedTeam = Objects.requireNonNull(
                nexusTeam, "nexusTeam");
        if (damage < 0) {
            throw new IllegalArgumentException(
                    "Nexus damage cannot be negative");
        }
        if (checked.nexuses().require(checkedTeam).destroyed()) {
            return;
        }
        int actual = checked.nexuses().damage(checkedTeam, damage);
        int current = currentHealth(checked, checkedTeam);
        events.onUnattributedNexusDamage(
                checked, checkedTeam, actual, current);
        if (current == 0) {
            winningTeam(checked).ifPresent(
                    winner -> finish(checked, winner));
        }
    }

    public synchronized void finish(
            GameInstance game,
            TeamId winningTeam
    ) {
        GameInstance checked = requireActive(game);
        TeamId checkedWinner = Objects.requireNonNull(
                winningTeam, "winningTeam");
        Instant endedAt = clock.instant();
        RuntimeState removed = active.remove(checked.id());
        if (removed == null) {
            return;
        }
        cancelClock(checked, removed);
        modifiers.onGameEnd(checked);
        checked.transitionTo(GameLifecycleState.ENDING, endedAt);
        statistics.complete(checked, checkedWinner, endedAt);
        checked.transitionTo(GameLifecycleState.ENDED, endedAt);
        checked.phases().endRound();
        events.onEnded(checked, Optional.of(checkedWinner),
                GameSessionRecord.EndReason.WIN);
    }

    public synchronized void abandon(GameInstance game) {
        terminate(
                requireActive(game),
                GameLifecycleState.ABANDONED,
                GameSessionRecord.EndReason.ABANDONED);
    }

    public synchronized void fail(GameInstance game) {
        terminate(
                requireActive(game),
                GameLifecycleState.FAILED,
                GameSessionRecord.EndReason.FAILED);
    }

    public synchronized void cancel(GameInstance game) {
        GameInstance checked = requireHosted(game);
        if (!active.containsKey(checked.id())) {
            return;
        }
        terminate(
                requireActive(checked),
                GameLifecycleState.ABANDONED,
                GameSessionRecord.EndReason.CANCELLED);
    }

    private void tick(UUID gameId) {
        GameInstance game;
        RuntimeState state;
        synchronized (this) {
            state = active.get(gameId);
            if (state == null) {
                return;
            }
            game = state.game;
            if (game == null) {
                return;
            }
            if (game.lifecycle() != GameLifecycleState.RUNNING) {
                return;
            }
            updateAbandonment(game, state);
            if (!active.containsKey(gameId)) {
                return;
            }
            GamePhase current = game.phases().current().orElseThrow();
            if (current == GamePhase.PHASE_5) {
                events.onClock(game, current, 0);
                return;
            }
            state.remainingPhaseSeconds--;
            if (state.remainingPhaseSeconds > 0) {
                events.onClock(
                        game, current, state.remainingPhaseSeconds);
                return;
            }
            GamePhase next = game.phases().advance().orElseThrow();
            state.remainingPhaseSeconds =
                    next == GamePhase.PHASE_5
                            ? 0
                            : seconds(phaseDuration.apply(next));
            modifiers.onPhaseChanged(game, next);
            events.onPhaseChanged(
                    game, next, state.remainingPhaseSeconds);
        }
    }

    private void updateAbandonment(
            GameInstance game,
            RuntimeState state
    ) {
        boolean anyActive = game.participants().stream()
                .anyMatch(activePlayer);
        Instant now = clock.instant();
        if (anyActive) {
            state.emptySince = null;
            return;
        }
        if (state.emptySince == null) {
            state.emptySince = now;
            events.onAbandonmentStarted(game, abandonmentGrace);
            return;
        }
        if (!now.isBefore(state.emptySince.plus(
                abandonmentGrace))) {
            abandon(game);
        }
    }

    private synchronized void terminate(
            GameInstance game,
            GameLifecycleState terminalState,
            GameSessionRecord.EndReason reason
    ) {
        RuntimeState removed = active.remove(game.id());
        if (removed == null) {
            return;
        }
        Instant endedAt = clock.instant();
        cancelClock(game, removed);
        modifiers.onGameEnd(game);
        statistics.terminate(game, reason, endedAt);
        game.transitionTo(terminalState, endedAt);
        game.phases().endRound();
        events.onEnded(game, Optional.empty(), reason);
    }

    private void cancelClock(
            GameInstance game,
            RuntimeState state
    ) {
        if (state.clockTask != null) {
            state.clockTask.cancel();
            game.tasks().release(state.clockTask);
            state.clockTask = null;
        }
    }

    private synchronized GameInstance requireActive(GameInstance game) {
        GameInstance checked = requireHosted(game);
        RuntimeState state = active.get(checked.id());
        if (state == null) {
            throw new IllegalStateException(
                    "Hosted game has no active runtime: " + checked.id());
        }
        if (state.game == null) {
            state.game = checked;
        }
        if (checked.lifecycle() != GameLifecycleState.RUNNING) {
            throw new IllegalStateException(
                    "Hosted game is not running: " + checked.lifecycle());
        }
        return checked;
    }

    private static GameInstance requireHosted(GameInstance game) {
        GameInstance checked = Objects.requireNonNull(game, "game");
        if (checked.category() != GameCategory.HOSTED) {
            throw new IllegalArgumentException(
                    "Hosted runtime cannot own a Public game");
        }
        return checked;
    }

    private static int currentHealth(
            GameInstance game,
            TeamId team
    ) {
        return game.nexuses().require(team).currentHealth();
    }

    private static Optional<TeamId> winningTeam(GameInstance game) {
        java.util.List<TeamId> alive = game.nexuses().snapshot()
                .entrySet().stream()
                .filter(entry -> !entry.getValue().destroyed())
                .map(Map.Entry::getKey)
                .toList();
        return alive.size() == 1
                ? Optional.of(alive.getFirst())
                : Optional.empty();
    }

    private static int seconds(Duration duration) {
        Duration checked = requirePositive(duration, "phaseDuration");
        long seconds = checked.toSeconds();
        if (seconds < 1L || seconds > Integer.MAX_VALUE) {
            throw new IllegalArgumentException(
                    "Phase duration seconds are outside supported bounds");
        }
        return (int) seconds;
    }

    private static Duration requirePositive(
            Duration duration,
            String name
    ) {
        Duration checked = Objects.requireNonNull(duration, name);
        if (checked.isZero() || checked.isNegative()) {
            throw new IllegalArgumentException(
                    name + " must be positive");
        }
        return checked;
    }

    @Override
    public synchronized void close() {
        for (RuntimeState state : active.values()) {
            if (state.clockTask != null) {
                state.clockTask.cancel();
            }
        }
        active.clear();
        modifiers.close();
    }

    private static final class RuntimeState {
        private GameInstance game;
        private int remainingPhaseSeconds;
        private Instant emptySince;
        private GameTaskScope.CancellableTask clockTask;

        private RuntimeState(
                GameInstance game,
                int remainingPhaseSeconds
        ) {
            this.game = Objects.requireNonNull(game, "game");
            this.remainingPhaseSeconds = remainingPhaseSeconds;
        }
    }

    public record Snapshot(
            int remainingPhaseSeconds,
            Instant emptySince
    ) {
    }

    public record NexusHit(
            NexusHitStatus status,
            int damage,
            int currentHealth,
            boolean destroyed
    ) {
        private static NexusHit ownNexus(int health) {
            return new NexusHit(
                    NexusHitStatus.OWN_NEXUS, 0, health, false);
        }

        private static NexusHit protectedNexus(int health) {
            return new NexusHit(
                    NexusHitStatus.PHASE_PROTECTED, 0, health, false);
        }

        private static NexusHit alreadyDestroyed() {
            return new NexusHit(
                    NexusHitStatus.ALREADY_DESTROYED, 0, 0, true);
        }

        private static NexusHit damaged(
                int damage,
                int health,
                boolean destroyed
        ) {
            return new NexusHit(
                    NexusHitStatus.DAMAGED,
                    damage, health, destroyed);
        }
    }

    public enum NexusHitStatus {
        DAMAGED,
        OWN_NEXUS,
        PHASE_PROTECTED,
        ALREADY_DESTROYED
    }

    @FunctionalInterface
    public interface Scheduler {
        GameTaskScope.CancellableTask scheduleRepeating(
                Duration interval,
                Runnable action);
    }

    public interface Events {
        void onStarted(GameInstance game);

        default void onStartFailed(
                GameInstance game,
                RuntimeException failure
        ) {
        }

        void onClock(
                GameInstance game,
                GamePhase phase,
                int remainingSeconds);

        void onPhaseChanged(
                GameInstance game,
                GamePhase phase,
                int remainingSeconds);

        void onNexusDamaged(
                GameInstance game,
                UUID attackerId,
                TeamId nexusTeam,
                int damage,
                int currentHealth,
                boolean destroyed);

        void onUnattributedNexusDamage(
                GameInstance game,
                TeamId nexusTeam,
                int damage,
                int currentHealth);

        default void onAbandonmentStarted(
                GameInstance game,
                Duration grace
        ) {
        }

        void onEnded(
                GameInstance game,
                Optional<TeamId> winner,
                GameSessionRecord.EndReason reason);
    }
}
