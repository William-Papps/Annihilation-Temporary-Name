package me.jadehypixel.annihilation.game.modifier;

import me.jadehypixel.annihilation.game.GamePhase;
import me.jadehypixel.annihilation.game.hosted.HostedModifierSettings;
import me.jadehypixel.annihilation.game.instance.GameCategory;
import me.jadehypixel.annihilation.game.instance.GameInstance;
import me.jadehypixel.annihilation.game.instance.GameLifecycleState;
import me.jadehypixel.annihilation.game.instance.GameTaskScope;
import me.jadehypixel.annihilation.team.TeamId;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class GameModifierEngineTest {
    @Test
    void doublesOnlyPlayerDamageAndSchedulesOneUnattributedBleed() {
        GameInstance game = hosted();
        game.modifiers().enable(
                GameModifierRegistry.DOUBLE_NEXUS_DAMAGE_PHASE_5.value());
        game.modifiers().enable(
                GameModifierRegistry.PHASE_5_NEXUS_BLEED.value());
        game.transitionTo(
                GameLifecycleState.RUNNING,
                Instant.parse("2026-07-29T00:00:00Z"));
        ManualScheduler scheduler = new ManualScheduler();
        List<TeamId> bled = new ArrayList<>();
        GameModifierEngine engine = new GameModifierEngine(
                GameModifierRegistry.standard(),
                scheduler,
                (owningGame, team, damage) -> {
                    bled.add(team);
                    owningGame.nexuses().damage(team, damage);
                },
                Duration.ofSeconds(120));

        assertEquals(3, engine.playerNexusDamage(
                game, GamePhase.PHASE_4, 3));
        assertEquals(6, engine.playerNexusDamage(
                game, GamePhase.PHASE_5, 3));

        engine.onPhaseChanged(game, GamePhase.PHASE_5);
        engine.onPhaseChanged(game, GamePhase.PHASE_5);
        assertEquals(1, scheduler.tasks.size());
        scheduler.tasks.getFirst().run();

        assertEquals(Set.of(TeamId.RED, TeamId.BLUE), Set.copyOf(bled));
        assertEquals(74, game.nexuses()
                .require(TeamId.RED).currentHealth());
        assertEquals(74, game.nexuses()
                .require(TeamId.BLUE).currentHealth());

        engine.onGameEnd(game);
        assertTrue(scheduler.tasks.getFirst().isCancelled());
    }

    @Test
    void appliesConfiguredMultiplierAndBleedDamage() {
        GameInstance game = hosted();
        game.modifiers().enable(
                GameModifierRegistry.DOUBLE_NEXUS_DAMAGE_PHASE_5.value());
        game.modifiers().enable(
                GameModifierRegistry.PHASE_5_NEXUS_BLEED.value());
        game.transitionTo(
                GameLifecycleState.RUNNING,
                Instant.parse("2026-07-29T00:00:00Z"));
        ManualScheduler scheduler = new ManualScheduler();
        HostedModifierSettings settings = new HostedModifierSettings(
                true, 3.0D, true, Duration.ofSeconds(45), 2);
        GameModifierEngine engine = new GameModifierEngine(
                GameModifierRegistry.standard(settings),
                scheduler,
                (owningGame, team, damage) ->
                        owningGame.nexuses().damage(team, damage),
                settings.bleedInterval(),
                settings.bleedDamage());

        assertEquals(9, engine.playerNexusDamage(
                game, GamePhase.PHASE_5, 3));
        engine.onPhaseChanged(game, GamePhase.PHASE_5);
        scheduler.tasks.getFirst().run();

        assertEquals(73, game.nexuses()
                .require(TeamId.RED).currentHealth());
        assertEquals(73, game.nexuses()
                .require(TeamId.BLUE).currentHealth());
    }

    private static GameInstance hosted() {
        return GameInstance.builder(GameCategory.HOSTED)
                .displayId("hosted-" + UUID.randomUUID())
                .mapTemplateId("siege-1v1")
                .worldId("world-" + UUID.randomUUID())
                .hostId(UUID.randomUUID())
                .configuredTeams(Set.of(TeamId.RED, TeamId.BLUE))
                .startingNexusHealth(75)
                .lifecycle(GameLifecycleState.LOBBY)
                .build();
    }

    private static final class ManualScheduler
            implements GameModifierEngine.RepeatingScheduler {
        private final List<ManualTask> tasks = new ArrayList<>();

        @Override
        public GameTaskScope.CancellableTask scheduleRepeating(
                Duration interval,
                Runnable action
        ) {
            ManualTask task = new ManualTask(action);
            tasks.add(task);
            return task;
        }
    }

    private static final class ManualTask
            implements GameTaskScope.CancellableTask {
        private final Runnable action;
        private boolean cancelled;

        private ManualTask(Runnable action) {
            this.action = action;
        }

        private void run() {
            if (!cancelled) {
                action.run();
            }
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
}
