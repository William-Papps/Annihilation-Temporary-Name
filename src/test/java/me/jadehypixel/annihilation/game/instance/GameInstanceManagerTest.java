package me.jadehypixel.annihilation.game.instance;

import me.jadehypixel.annihilation.team.TeamId;
import org.junit.jupiter.api.Test;

import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class GameInstanceManagerTest {
    @Test
    void removingGameClearsEveryIndexAndItsPlayerOwnership() {
        GameInstanceManager games = new GameInstanceManager();
        GameInstance game = games.register(GameInstance.builder(GameCategory.PUBLIC)
                .displayId("public-one")
                .mapTemplateId("siege-1v1")
                .worldId("world-one")
                .configuredTeams(Set.of(TeamId.RED, TeamId.BLUE))
                .lifecycle(GameLifecycleState.LOBBY)
                .build());
        UUID playerId = UUID.randomUUID();
        games.assignParticipant(game.id(), playerId, TeamId.BLUE);

        games.remove(game.id());

        assertEquals(0, games.size());
        assertTrue(games.find(game.id()).isEmpty());
        assertTrue(games.findByDisplayId(game.displayId()).isEmpty());
        assertTrue(games.findByWorld(game.worldId()).isEmpty());
        assertTrue(games.findByPlayer(playerId).isEmpty());
        assertTrue(game.tasks().isClosed());
        assertTrue(game.participants().isEmpty());
        assertTrue(game.whitelist().isEmpty());
    }

    @Test
    void visibilityIsInstanceScopedAndNeverUsesServerWhitelist() {
        UUID hostId = UUID.randomUUID();
        UUID invitedId = UUID.randomUUID();
        UUID strangerId = UUID.randomUUID();
        GameInstance game = GameInstance.builder(GameCategory.HOSTED)
                .displayId("clan-war")
                .mapTemplateId("siege-1v1")
                .worldId("hosted-clan-war")
                .hostId(hostId)
                .visibility(GameVisibility.WHITELISTED)
                .lifecycle(GameLifecycleState.LOBBY)
                .build();
        game.allow(invitedId);

        assertTrue(game.canView(hostId, false));
        assertTrue(game.canView(invitedId, false));
        assertFalse(game.canView(strangerId, false));
        assertTrue(game.canView(strangerId, true));
        assertEquals(Set.of(invitedId), game.whitelist());

        game.close();

        assertTrue(game.whitelist().isEmpty());
    }
}
