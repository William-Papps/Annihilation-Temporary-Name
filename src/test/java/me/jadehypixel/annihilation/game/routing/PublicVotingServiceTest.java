package me.jadehypixel.annihilation.game.routing;

import me.jadehypixel.annihilation.game.GamePhase;
import me.jadehypixel.annihilation.classes.OfficialClassIds;
import me.jadehypixel.annihilation.game.instance.GameInstance;
import me.jadehypixel.annihilation.team.TeamId;
import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PublicVotingServiceTest {
    @Test
    void opensExactlyOnceAtPhaseThreeAndPromotesOneSnapshot() {
        UUID votingId = UUID.randomUUID();
        PublicVotingService voting =
                new PublicVotingService(() -> votingId);
        GameInstance game = RoutingTestFixtures.runningPublicGame();

        assertFalse(voting.openAtPhaseThree(game, GamePhase.PHASE_2));
        assertTrue(voting.openAtPhaseThree(game, GamePhase.PHASE_3));
        assertFalse(voting.openAtPhaseThree(game, GamePhase.PHASE_3));
        assertTrue(game.nextVotingUnlockConsumed());

        UUID playerId = UUID.randomUUID();
        assertTrue(voting.join(votingId, playerId));
        assertTrue(voting.selectTeam(playerId, TeamId.BLUE));
        assertTrue(voting.vote(playerId, "siege-1v1"));
        PublicVotingService.Snapshot snapshot =
                voting.takeForPromotion(game.id()).orElseThrow();

        assertEquals(votingId, snapshot.id());
        assertEquals(TeamId.BLUE, snapshot.teams().get(playerId));
        assertEquals(OfficialClassIds.CIVILIAN,
                snapshot.classes().get(playerId));
        assertEquals("siege-1v1", snapshot.votes().get(playerId));
        assertTrue(voting.current().isEmpty());
        assertTrue(voting.takeForPromotion(game.id()).isEmpty());
    }

    @Test
    void leavingRemovesVoteAndTeamPreference() {
        PublicVotingService voting = new PublicVotingService();
        GameInstance game = RoutingTestFixtures.runningPublicGame();
        voting.openAtPhaseThree(game, GamePhase.PHASE_3);
        UUID id = voting.current().orElseThrow().id();
        UUID playerId = UUID.randomUUID();
        voting.join(id, playerId);
        voting.selectTeam(playerId, TeamId.RED);
        voting.vote(playerId, "siege-1v1");

        assertTrue(voting.leave(playerId));
        PublicVotingService.Snapshot snapshot =
                voting.current().orElseThrow();
        assertTrue(snapshot.participants().isEmpty());
        assertTrue(snapshot.teams().isEmpty());
        assertTrue(snapshot.classes().isEmpty());
        assertTrue(snapshot.votes().isEmpty());
    }
}
