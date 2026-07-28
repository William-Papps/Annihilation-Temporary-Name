package me.jadehypixel.annihilation.game.routing;

import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PlayerRoutingServiceTest {
    @Test
    void tracksExplicitContextTransitionsWithoutLeakingMutableState() {
        PlayerRoutingService routes = new PlayerRoutingService();
        UUID playerId = UUID.randomUUID();
        UUID votingId = UUID.randomUUID();

        routes.transition(playerId, PlayerRoute.mainLobby());
        assertEquals(
                PlayerContext.MAIN_LOBBY,
                routes.route(playerId).orElseThrow().context());

        routes.transition(playerId, PlayerRoute.targeted(
                PlayerContext.PUBLIC_VOTING, votingId));
        assertEquals(
                votingId,
                routes.route(playerId).orElseThrow()
                        .targetId().orElseThrow());

        routes.clear(playerId);
        assertTrue(routes.route(playerId).isEmpty());
    }

    @Test
    void rejectsContextsWithTheWrongTargetShape() {
        assertThrows(IllegalArgumentException.class, () ->
                PlayerRoute.targeted(
                        PlayerContext.MAIN_LOBBY, UUID.randomUUID()));
        assertThrows(IllegalArgumentException.class, () ->
                new PlayerRoute(
                        PlayerContext.GAME_STAGING,
                        java.util.Optional.empty()));
    }
}
