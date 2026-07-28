package me.jadehypixel.annihilation.game.instance;

import me.jadehypixel.annihilation.classes.ClassId;
import me.jadehypixel.annihilation.game.GamePhase;
import me.jadehypixel.annihilation.team.TeamId;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicBoolean;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class GameInstanceIsolationTest {
    private static final Instant NOW = Instant.parse("2026-07-29T00:00:00Z");

    @Test
    void twoGamesDoNotShareMutableMatchState() {
        GameInstance first = publicGame("public-one", "world-one");
        GameInstance second = publicGame("public-two", "world-two");
        UUID firstPlayer = UUID.randomUUID();

        assertNotSame(first.phases(), second.phases());
        assertNotSame(first.nexuses(), second.nexuses());
        assertNotSame(first.teams(), second.teams());
        assertNotSame(first.kitRules(), second.kitRules());
        assertNotSame(first.modifiers(), second.modifiers());

        first.phases().startRound();
        first.phases().advance();
        first.nexuses().damage(TeamId.RED, 20);
        first.teams().assign(firstPlayer, TeamId.RED);
        first.kitRules().ban(ClassId.of("scout"));
        first.modifiers().enable("phase_5_nexus_bleed");

        assertEquals(GamePhase.PHASE_2, first.phases().current().orElseThrow());
        assertTrue(second.phases().current().isEmpty());
        assertEquals(55, first.nexuses().require(TeamId.RED).currentHealth());
        assertEquals(75, second.nexuses().require(TeamId.RED).currentHealth());
        assertTrue(second.teams().assignments().isEmpty());
        assertFalse(second.kitRules().isBanned(ClassId.of("scout")));
        assertFalse(second.modifiers().contains("phase_5_nexus_bleed"));
    }

    @Test
    void playerCannotBelongToTwoGames() {
        GameInstanceManager games = new GameInstanceManager();
        GameInstance first = games.register(publicGame("public-one", "world-one"));
        GameInstance second = games.register(publicGame("public-two", "world-two"));
        UUID playerId = UUID.randomUUID();

        games.assignParticipant(first.id(), playerId, TeamId.RED);

        assertThrows(
                IllegalStateException.class,
                () -> games.assignParticipant(second.id(), playerId, TeamId.BLUE));
        assertEquals(first.id(), games.findByPlayer(playerId).orElseThrow().id());
        assertEquals(TeamId.RED, first.teams().teamOf(playerId).orElseThrow());
        assertTrue(second.teams().teamOf(playerId).isEmpty());
    }

    @Test
    void endingOneGameCancelsOnlyItsTaskScope() {
        GameInstance first = publicGame("public-one", "world-one");
        GameInstance second = publicGame("public-two", "world-two");
        TestTask firstTask = first.tasks().track(new TestTask());
        TestTask secondTask = second.tasks().track(new TestTask());

        first.transitionTo(GameLifecycleState.ENDING, NOW);
        first.transitionTo(GameLifecycleState.ENDED, NOW.plusSeconds(1));

        assertTrue(firstTask.isCancelled());
        assertFalse(secondTask.isCancelled());
        assertEquals(0, first.tasks().activeTaskCount());
        assertEquals(1, second.tasks().activeTaskCount());
    }

    @Test
    void mutableWorldAndDisplayIdsAreExclusive() {
        GameInstanceManager games = new GameInstanceManager();
        games.register(publicGame("public-one", "world-one"));

        assertThrows(
                IllegalArgumentException.class,
                () -> games.register(publicGame("public-one", "world-two")));
        assertThrows(
                IllegalArgumentException.class,
                () -> games.register(publicGame("public-two", "world-one")));
    }

    private static GameInstance publicGame(String displayId, String worldId) {
        return GameInstance.builder(GameCategory.PUBLIC)
                .displayId(displayId)
                .mapTemplateId("siege-1v1")
                .worldId(worldId)
                .configuredTeams(Set.of(TeamId.RED, TeamId.BLUE))
                .startingNexusHealth(75)
                .createdAt(NOW)
                .lifecycle(GameLifecycleState.LOBBY)
                .build();
    }

    private static final class TestTask implements GameTaskScope.CancellableTask {
        private final AtomicBoolean cancelled = new AtomicBoolean();

        @Override
        public void cancel() {
            cancelled.set(true);
        }

        @Override
        public boolean isCancelled() {
            return cancelled.get();
        }
    }
}
