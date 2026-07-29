package me.jadehypixel.annihilation.team;

import me.jadehypixel.annihilation.game.GamePhaseState;
import me.jadehypixel.annihilation.game.instance.GameCategory;
import me.jadehypixel.annihilation.game.instance.GameInstance;
import me.jadehypixel.annihilation.game.instance.GameInstanceManager;
import me.jadehypixel.annihilation.game.instance.GameLifecycleState;
import org.junit.jupiter.api.Test;

import java.util.Set;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicBoolean;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class InstanceTeamServiceTest {
    @Test
    void neverRelatesPlayersAcrossInstances() {
        GameInstanceManager games = new GameInstanceManager();
        GameInstance first = running("first");
        GameInstance second = running("second");
        games.register(first);
        games.register(second);
        UUID firstRed = UUID.randomUUID();
        UUID secondRed = UUID.randomUUID();
        games.assignParticipant(first.id(), firstRed, TeamId.RED);
        games.assignParticipant(second.id(), secondRed, TeamId.RED);
        InstanceTeamService service = new InstanceTeamService(
                games, ignored -> java.util.Optional.empty(),
                (game, player) -> true);

        assertFalse(service.areAllies(firstRed, secondRed));
        assertFalse(service.areEnemies(firstRed, secondRed));
    }

    @Test
    void requiresBothPlayersToBeActiveParticipants() {
        GameInstanceManager games = new GameInstanceManager();
        GameInstance game = running("active");
        games.register(game);
        UUID red = UUID.randomUUID();
        UUID blue = UUID.randomUUID();
        games.assignParticipant(game.id(), red, TeamId.RED);
        games.assignParticipant(game.id(), blue, TeamId.BLUE);
        AtomicBoolean blueActive = new AtomicBoolean(true);
        InstanceTeamService service = new InstanceTeamService(
                games, ignored -> java.util.Optional.empty(),
                (ignored, player) ->
                        !player.equals(blue) || blueActive.get());

        assertTrue(service.areEnemies(red, blue));
        blueActive.set(false);
        assertFalse(service.areEnemies(red, blue));
    }

    @Test
    void neverFallsBackToAStaleGlobalTeamInsideAnInstance() {
        GameInstanceManager games = new GameInstanceManager();
        GameInstance game = running("unassigned");
        games.register(game);
        UUID player = UUID.randomUUID();
        games.assignStagingParticipant(game.id(), player);
        InstanceTeamService service = new InstanceTeamService(
                games,
                ignored -> java.util.Optional.of(TeamId.RED),
                (ignored, ignoredPlayer) -> true);

        assertEquals(java.util.Optional.empty(), service.teamOf(player));
    }

    private static GameInstance running(String id) {
        return GameInstance.builder(GameCategory.PUBLIC)
                .displayId(id)
                .mapTemplateId("coastal")
                .worldId("world_" + id)
                .phases(new GamePhaseState())
                .configuredTeams(Set.of(TeamId.RED, TeamId.BLUE))
                .startingNexusHealth(75)
                .lifecycle(GameLifecycleState.RUNNING)
                .build();
    }
}
