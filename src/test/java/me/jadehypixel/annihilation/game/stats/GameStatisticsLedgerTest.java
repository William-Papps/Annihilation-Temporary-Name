package me.jadehypixel.annihilation.game.stats;

import me.jadehypixel.annihilation.game.instance.GameCategory;
import me.jadehypixel.annihilation.game.instance.GameInstance;
import me.jadehypixel.annihilation.game.instance.GameInstanceManager;
import me.jadehypixel.annihilation.game.instance.GameLifecycleState;
import me.jadehypixel.annihilation.game.instance.GameStatisticsCategory;
import me.jadehypixel.annihilation.game.instance.GameVisibility;
import me.jadehypixel.annihilation.team.TeamId;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class GameStatisticsLedgerTest {
    private static final Instant START =
            Instant.parse("2026-07-29T00:00:00Z");
    private static final UUID PLAYER =
            UUID.fromString("00000000-0000-0000-0000-000000000001");
    private static final UUID OPPONENT =
            UUID.fromString("00000000-0000-0000-0000-000000000002");
    private static final UUID HOST =
            UUID.fromString("00000000-0000-0000-0000-000000000003");

    @Test
    void publicAndHostedWritesNeverMix() {
        GameStatisticsLedger ledger = new GameStatisticsLedger();
        GameInstance publicGame = game(GameCategory.PUBLIC, null);
        GameInstance hostedGame = game(GameCategory.HOSTED, HOST);

        ledger.recordKill(publicGame, PLAYER, false);
        ledger.recordNexusDamage(publicGame, PLAYER, 2, false);
        ledger.recordKill(hostedGame, PLAYER, true);
        ledger.recordAssist(hostedGame, PLAYER);

        PlayerStatistics publicStats = ledger.snapshot(
                PLAYER, GameStatisticsCategory.PUBLIC_GAME_STATS);
        PlayerStatistics hostedStats = ledger.snapshot(
                PLAYER, GameStatisticsCategory.HOSTED_GAME_STATS);

        assertEquals(1, publicStats.kills());
        assertEquals(0, publicStats.bowKills());
        assertEquals(2, publicStats.nexusDamage());
        assertEquals(0, publicStats.assists());
        assertEquals(0, hostedStats.kills());
        assertEquals(1, hostedStats.bowKills());
        assertEquals(0, hostedStats.nexusDamage());
        assertEquals(1, hostedStats.assists());
    }

    @Test
    void completionIsIdempotentAndRecordsSafeSessionMetadata() {
        GameStatisticsLedger ledger = new GameStatisticsLedger();
        GameInstance game = game(GameCategory.HOSTED, HOST);
        game.allow(UUID.randomUUID());
        ledger.recordKill(game, PLAYER, false);
        ledger.recordDeath(game, OPPONENT);
        ledger.recordKitXp(game, PLAYER, 7);

        Instant end = START.plusSeconds(95);
        assertTrue(ledger.complete(game, TeamId.RED, end));
        assertFalse(ledger.complete(game, TeamId.RED, end));

        PlayerStatistics winner = ledger.snapshot(
                PLAYER, GameStatisticsCategory.HOSTED_GAME_STATS);
        PlayerStatistics loser = ledger.snapshot(
                OPPONENT, GameStatisticsCategory.HOSTED_GAME_STATS);
        PlayerStatistics host = ledger.snapshot(
                HOST, GameStatisticsCategory.HOSTED_GAME_STATS);
        assertEquals(1, winner.gamesPlayed());
        assertEquals(1, winner.wins());
        assertEquals(95, winner.timePlayedSeconds());
        assertEquals(7, winner.kitXpEarned());
        assertEquals(1, loser.losses());
        assertEquals(1, host.gamesHosted());

        GameSessionRecord session = ledger.completedGames().getFirst();
        assertEquals(GameStatisticsCategory.HOSTED_GAME_STATS,
                session.category());
        assertEquals("siege-1v1", session.mapId());
        assertEquals(GameVisibility.PUBLIC, session.visibility());
        assertEquals(HOST, session.hostId().orElseThrow());
        assertEquals(1, session.players().get(PLAYER).kills());
        assertEquals(1, session.players().get(OPPONENT).deaths());
    }

    @Test
    void completionIncludesParticipantsWhoLeftBeforeTheGameEnded() {
        GameStatisticsLedger ledger = new GameStatisticsLedger();
        GameInstanceManager manager = new GameInstanceManager();
        GameInstance game = manager.register(GameInstance.builder(
                        GameCategory.HOSTED)
                .displayId("hosted-history")
                .mapTemplateId("siege-1v1")
                .worldId("history-world")
                .hostId(HOST)
                .visibility(GameVisibility.PUBLIC)
                .configuredTeams(Set.of(TeamId.RED, TeamId.BLUE))
                .startingNexusHealth(75)
                .createdAt(START)
                .lifecycle(GameLifecycleState.LOBBY)
                .build());
        manager.assignParticipant(game.id(), PLAYER, TeamId.RED);
        manager.assignParticipant(game.id(), OPPONENT, TeamId.BLUE);
        game.transitionTo(GameLifecycleState.RUNNING, START);
        manager.releasePlayer(PLAYER);

        assertTrue(ledger.complete(
                game, TeamId.RED, START.plusSeconds(30)));

        assertEquals(1, ledger.snapshot(
                PLAYER,
                GameStatisticsCategory.HOSTED_GAME_STATS).wins());
        assertEquals(TeamId.RED, ledger.completedGames().getFirst()
                .players().get(PLAYER).team());
    }

    private static GameInstance game(
            GameCategory category,
            UUID hostId
    ) {
        GameInstance.Builder builder = GameInstance.builder(category)
                .displayId(category.name().toLowerCase() + "-"
                        + UUID.randomUUID())
                .mapTemplateId("siege-1v1")
                .worldId("world-" + UUID.randomUUID())
                .configuredTeams(Set.of(TeamId.RED, TeamId.BLUE))
                .startingNexusHealth(75)
                .createdAt(START)
                .lifecycle(GameLifecycleState.LOBBY);
        if (category == GameCategory.HOSTED) {
            builder.hostId(hostId).visibility(GameVisibility.PUBLIC);
        }
        GameInstance game = builder.build();
        game.teams().assign(PLAYER, TeamId.RED);
        game.teams().assign(OPPONENT, TeamId.BLUE);
        game.transitionTo(GameLifecycleState.RUNNING, START);
        return game;
    }
}
