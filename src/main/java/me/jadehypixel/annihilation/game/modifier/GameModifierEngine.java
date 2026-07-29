package me.jadehypixel.annihilation.game.modifier;

import me.jadehypixel.annihilation.game.GamePhase;
import me.jadehypixel.annihilation.game.instance.GameInstance;
import me.jadehypixel.annihilation.game.instance.GameLifecycleState;
import me.jadehypixel.annihilation.game.instance.GameTaskScope;
import me.jadehypixel.annihilation.team.TeamId;

import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

/**
 * Applies registered modifier hooks through an owning instance.
 *
 * <p>Bleed scheduling is intentionally instance-scoped, idempotent, and
 * unattributed. The supplied sink remains responsible for normal destruction
 * and victory handling.</p>
 */
public final class GameModifierEngine implements AutoCloseable {
    public static final Duration DEFAULT_BLEED_INTERVAL =
            Duration.ofSeconds(120);

    private final GameModifierRegistry registry;
    private final RepeatingScheduler scheduler;
    private final NexusDamageSink nexusDamage;
    private final Duration bleedInterval;
    private final int bleedDamage;
    private final Map<UUID, GameTaskScope.CancellableTask> bleedTasks =
            new LinkedHashMap<>();

    public GameModifierEngine(
            GameModifierRegistry registry,
            RepeatingScheduler scheduler,
            NexusDamageSink nexusDamage,
            Duration bleedInterval
    ) {
        this(
                registry, scheduler, nexusDamage,
                bleedInterval, 1);
    }

    public GameModifierEngine(
            GameModifierRegistry registry,
            RepeatingScheduler scheduler,
            NexusDamageSink nexusDamage,
            Duration bleedInterval,
            int bleedDamage
    ) {
        this.registry = Objects.requireNonNull(registry, "registry");
        this.scheduler = Objects.requireNonNull(scheduler, "scheduler");
        this.nexusDamage = Objects.requireNonNull(
                nexusDamage, "nexusDamage");
        this.bleedInterval = Objects.requireNonNull(
                bleedInterval, "bleedInterval");
        if (bleedInterval.isZero() || bleedInterval.isNegative()) {
            throw new IllegalArgumentException(
                    "bleedInterval must be positive");
        }
        if (bleedDamage < 1) {
            throw new IllegalArgumentException(
                    "bleedDamage must be positive");
        }
        this.bleedDamage = bleedDamage;
    }

    public int playerNexusDamage(
            GameInstance game,
            GamePhase phase,
            int baseDamage
    ) {
        GameInstance checked = Objects.requireNonNull(game, "game");
        int damage = baseDamage;
        for (String enabled : checked.modifiers().enabled()) {
            GameModifierDefinition definition = registry.require(
                    new GameModifierId(enabled));
            if (definition.categories().contains(checked.category())) {
                damage = definition.modifyPlayerNexusDamage(phase, damage);
            }
        }
        return damage;
    }

    public synchronized void onPhaseChanged(
            GameInstance game,
            GamePhase phase
    ) {
        GameInstance checked = Objects.requireNonNull(game, "game");
        if (!phase.isAtLeast(GamePhase.PHASE_5)
                || checked.lifecycle() != GameLifecycleState.RUNNING
                || !checked.modifiers().contains(
                GameModifierRegistry.PHASE_5_NEXUS_BLEED.value())
                || bleedTasks.containsKey(checked.id())) {
            return;
        }
        GameTaskScope.CancellableTask task = scheduler.scheduleRepeating(
                bleedInterval, () -> bleed(checked));
        bleedTasks.put(checked.id(), checked.tasks().track(task));
    }

    public synchronized void onGameEnd(GameInstance game) {
        GameInstance checked = Objects.requireNonNull(game, "game");
        GameTaskScope.CancellableTask task =
                bleedTasks.remove(checked.id());
        if (task != null) {
            task.cancel();
            checked.tasks().release(task);
        }
    }

    private void bleed(GameInstance game) {
        synchronized (this) {
            if (game.lifecycle() != GameLifecycleState.RUNNING
                    || !game.modifiers().contains(
                    GameModifierRegistry.PHASE_5_NEXUS_BLEED.value())) {
                onGameEnd(game);
                return;
            }
        }
        for (Map.Entry<TeamId,
                me.jadehypixel.annihilation.game.instance.GameNexusState.NexusHealth>
                entry : game.nexuses().snapshot().entrySet()) {
            if (!entry.getValue().destroyed()) {
                nexusDamage.damageWithoutPlayer(
                        game, entry.getKey(), bleedDamage);
            }
        }
    }

    @Override
    public synchronized void close() {
        bleedTasks.values().forEach(
                GameTaskScope.CancellableTask::cancel);
        bleedTasks.clear();
    }

    @FunctionalInterface
    public interface RepeatingScheduler {
        GameTaskScope.CancellableTask scheduleRepeating(
                Duration interval,
                Runnable action);
    }

    @FunctionalInterface
    public interface NexusDamageSink {
        void damageWithoutPlayer(
                GameInstance game,
                TeamId team,
                int damage);
    }
}
