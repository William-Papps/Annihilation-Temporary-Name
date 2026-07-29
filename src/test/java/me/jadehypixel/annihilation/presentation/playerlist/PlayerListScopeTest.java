package me.jadehypixel.annihilation.presentation.playerlist;

import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PlayerListScopeTest {
    @Test
    void combinesPublicVotingAndArenaButIsolatesHostedGamesAndMainLobby() {
        assertEquals(
                PlayerListScope.publicGame(),
                PlayerListScope.publicGame());
        assertNotEquals(
                PlayerListScope.mainLobby(),
                PlayerListScope.publicGame());
        assertNotEquals(
                PlayerListScope.hostedGame(new UUID(1L, 1L)),
                PlayerListScope.hostedGame(new UUID(2L, 2L)));
        assertTrue(PlayerListVisibilityService.sameScope(
                PlayerListScope.publicGame(),
                PlayerListScope.publicGame()));
        assertFalse(PlayerListVisibilityService.sameScope(
                PlayerListScope.publicGame(),
                PlayerListScope.mainLobby()));
    }
}
