package me.jadehypixel.annihilation.game.routing;

import me.jadehypixel.annihilation.classes.OfficialClassIds;
import me.jadehypixel.annihilation.game.GamePhase;
import me.jadehypixel.annihilation.game.instance.GameInstance;
import me.jadehypixel.annihilation.game.instance.GameInstanceManager;
import me.jadehypixel.annihilation.team.TeamId;
import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PublicGameJoinServiceTest {
    @Test
    void stagesTeamAndKitBeforeClaimingAnActiveParticipant() {
        GameInstanceManager games = new GameInstanceManager();
        GameInstance game = games.register(
                RoutingTestFixtures.runningPublicGame());
        PublicGameJoinService joins = new PublicGameJoinService(
                games, RoutingTestFixtures.settings());
        UUID playerId = UUID.randomUUID();

        assertEquals(
                PublicGameJoinService.BeginResult.STARTED,
                joins.begin(playerId, game, GamePhase.PHASE_2, false));
        assertTrue(game.participants().contains(playerId));
        assertTrue(game.teams().teamOf(playerId).isEmpty());
        assertTrue(joins.complete(playerId).isEmpty());

        joins.selectTeam(playerId, TeamId.RED);
        joins.selectClass(playerId, OfficialClassIds.CIVILIAN);
        PublicGameJoinService.CompletedJoin completed =
                joins.complete(playerId).orElseThrow();

        assertEquals(TeamId.RED, completed.team());
        assertEquals(
                OfficialClassIds.CIVILIAN, completed.classId());
        assertEquals(
                TeamId.RED,
                game.teams().teamOf(playerId).orElseThrow());
        assertFalse(joins.staging(playerId));
        assertEquals(
                PublicGameJoinService.BeginResult.ALREADY_PARTICIPATED,
                joins.begin(playerId, game, GamePhase.PHASE_2, false));
    }

    @Test
    void ordinaryJoiningStopsAfterPhaseTwoButPrivilegedPhaseThreeWorks() {
        GameInstanceManager games = new GameInstanceManager();
        GameInstance game = games.register(
                RoutingTestFixtures.runningPublicGame());
        PublicGameJoinService joins = new PublicGameJoinService(
                games, RoutingTestFixtures.settings());

        assertEquals(
                PublicGameJoinService.BeginResult.PHASE_LOCKED,
                joins.begin(
                        UUID.randomUUID(),
                        game,
                        GamePhase.PHASE_3,
                        false));
        assertEquals(
                PublicGameJoinService.BeginResult.STARTED,
                joins.begin(
                        UUID.randomUUID(),
                        game,
                        GamePhase.PHASE_3,
                        true));
        assertEquals(
                PublicGameJoinService.BeginResult.PHASE_LOCKED,
                joins.begin(
                        UUID.randomUUID(),
                        game,
                        GamePhase.PHASE_4,
                        true));
    }

    @Test
    void aPriorQueueCommitmentMayStageAfterTheNormalPhaseCutoff() {
        GameInstanceManager games = new GameInstanceManager();
        GameInstance game = games.register(
                RoutingTestFixtures.runningPublicGame());
        PublicGameJoinService joins = new PublicGameJoinService(
                games, RoutingTestFixtures.settings());
        UUID playerId = UUID.randomUUID();

        assertEquals(
                PublicGameJoinService.BeginResult.STARTED,
                joins.beginQueued(playerId, game));
        assertTrue(joins.staging(playerId));
        assertEquals(
                game.id(),
                games.findByPlayer(playerId).orElseThrow().id());
    }

    @Test
    void cancellingStagingReleasesExclusiveInstanceOwnership() {
        GameInstanceManager games = new GameInstanceManager();
        GameInstance game = games.register(
                RoutingTestFixtures.runningPublicGame());
        PublicGameJoinService joins = new PublicGameJoinService(
                games, RoutingTestFixtures.settings());
        UUID playerId = UUID.randomUUID();
        joins.begin(playerId, game, GamePhase.PHASE_1, false);

        assertTrue(joins.cancel(playerId));
        assertTrue(games.findByPlayer(playerId).isEmpty());
        assertFalse(game.participants().contains(playerId));
    }
}
