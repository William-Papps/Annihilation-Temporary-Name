package me.jadehypixel.annihilation.lobby;

import me.jadehypixel.annihilation.game.instance.GameInstance;
import me.jadehypixel.annihilation.game.instance.GameInstanceManager;
import me.jadehypixel.annihilation.game.instance.GameLifecycleState;
import me.jadehypixel.annihilation.game.instance.GameVisibility;
import me.jadehypixel.annihilation.game.rejoin.GameRejoinSession;
import me.jadehypixel.annihilation.game.rejoin.PlayerStateSnapshot;
import me.jadehypixel.annihilation.classes.OfficialClassIds;
import me.jadehypixel.annihilation.team.TeamId;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;
import java.util.UUID;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicBoolean;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class GameBrowserDirectoryTest {
    @Test
    void exposesPublicVotingAndOnlyAuthorizedHostedGames() {
        GameInstanceManager games = new GameInstanceManager();
        games.register(LobbyTestFixtures.publicGame(GameLifecycleState.LOBBY));
        UUID hostId = UUID.randomUUID();
        UUID invitedId = UUID.randomUUID();
        UUID strangerId = UUID.randomUUID();
        GameInstance hosted = games.register(LobbyTestFixtures.hostedGame(
                hostId, GameVisibility.WHITELISTED));
        hosted.allow(invitedId);
        GameBrowserDirectory directory = new GameBrowserDirectory(
                games, LobbyTestFixtures.maps());

        List<GameBrowserEntry> stranger =
                directory.entriesFor(strangerId, false);
        assertEquals(1, stranger.size());
        assertEquals(GameBrowserEntry.Type.VOTING, stranger.getFirst().type());

        List<GameBrowserEntry> invited =
                directory.entriesFor(invitedId, false);
        assertEquals(2, invited.size());
        assertTrue(invited.stream().anyMatch(entry ->
                entry.type() == GameBrowserEntry.Type.HOSTED_GAME));
        assertEquals(2, directory.entriesFor(strangerId, true).size());
        assertEquals(0, directory.joinableHostedGameCount());
    }

    @Test
    void staleSnapshotStopsMatchingAfterLifecycleChanges() {
        GameInstanceManager games = new GameInstanceManager();
        GameInstance game = games.register(
                LobbyTestFixtures.publicGame(GameLifecycleState.LOBBY));
        GameBrowserDirectory directory = new GameBrowserDirectory(
                games, LobbyTestFixtures.maps());
        UUID viewerId = UUID.randomUUID();
        GameBrowserEntry voting =
                directory.entriesFor(viewerId, false).getFirst();

        assertTrue(directory.isCurrent(voting, viewerId, false));

        game.phases().startRound();
        game.transitionTo(GameLifecycleState.RUNNING, Instant.now());

        assertFalse(directory.isCurrent(voting, viewerId, false));
        GameBrowserEntry running =
                directory.entriesFor(viewerId, false).getFirst();
        assertEquals(GameBrowserEntry.Type.PUBLIC_GAME, running.type());
        assertEquals("Phase 1", running.status());
    }

    @Test
    void mainLobbyCountIncludesOnlyPubliclyJoinableHostedGames() {
        GameInstanceManager games = new GameInstanceManager();
        games.register(LobbyTestFixtures.hostedGame(
                UUID.randomUUID(), GameVisibility.PUBLIC));
        games.register(GameInstance.builder(
                        me.jadehypixel.annihilation.game.instance.GameCategory.HOSTED)
                .displayId("private-hosted")
                .mapTemplateId("siege-1v1")
                .worldId("private-world")
                .hostId(UUID.randomUUID())
                .visibility(GameVisibility.WHITELISTED)
                .lifecycle(GameLifecycleState.LOBBY)
                .build());

        assertEquals(1, new GameBrowserDirectory(
                games, LobbyTestFixtures.maps()).joinableHostedGameCount());
    }

    @Test
    void mainLobbyCountExcludesRunningHostedGamesWithLateJoinDisabled() {
        GameInstanceManager games = new GameInstanceManager();
        GameInstance locked = games.register(GameInstance.builder(
                        me.jadehypixel.annihilation.game.instance.GameCategory.HOSTED)
                .displayId("locked-hosted")
                .mapTemplateId("siege-1v1")
                .worldId("locked-world")
                .hostId(UUID.randomUUID())
                .visibility(GameVisibility.PUBLIC)
                .allowLateJoining(false)
                .lifecycle(GameLifecycleState.RUNNING)
                .build());
        games.register(GameInstance.builder(
                        me.jadehypixel.annihilation.game.instance.GameCategory.HOSTED)
                .displayId("open-hosted")
                .mapTemplateId("siege-1v1")
                .worldId("open-world")
                .hostId(UUID.randomUUID())
                .visibility(GameVisibility.PUBLIC)
                .allowLateJoining(true)
                .lifecycle(GameLifecycleState.RUNNING)
                .build());

        assertFalse(locked.allowLateJoining());
        assertEquals(1, new GameBrowserDirectory(
                games, LobbyTestFixtures.maps())
                .joinableHostedGameCount());
    }

    @Test
    void includesAndRevalidatesTheConcurrentNextVotingSession() {
        GameInstanceManager games = new GameInstanceManager();
        UUID votingId = UUID.randomUUID();
        GameBrowserEntry voting = new GameBrowserEntry(
                GameBrowserEntry.Type.VOTING,
                votingId,
                "next-public-voting",
                "Siege 1v1",
                me.jadehypixel.annihilation.game.instance.GameCategory.PUBLIC,
                GameLifecycleState.LOBBY,
                GameVisibility.PUBLIC,
                Optional.empty(),
                3,
                "Voting open",
                GameBrowserEntry.Action.JOIN_VOTING);
        AtomicBoolean current = new AtomicBoolean(true);
        GameBrowserDirectory directory = new GameBrowserDirectory(
                games,
                LobbyTestFixtures.maps(),
                () -> List.of(voting),
                ignored -> current.get());

        assertEquals(
                List.of(voting),
                directory.entriesFor(UUID.randomUUID(), false));
        assertTrue(directory.isCurrent(
                voting, UUID.randomUUID(), false));

        current.set(false);
        assertFalse(directory.isCurrent(
                voting, UUID.randomUUID(), false));
    }

    @Test
    void exposesAViewerSpecificOneUseRejoinEntry() {
        var server = MockBukkit.mock();
        try {
            var world = server.addSimpleWorld("public-world");
            var player = server.addPlayer("RejoinViewer");
            player.teleport(new org.bukkit.Location(
                    world, 0.5D, 65.0D, 0.5D));
            GameInstanceManager games = new GameInstanceManager();
            GameInstance game = games.register(
                    LobbyTestFixtures.publicGame(
                            GameLifecycleState.RUNNING));
            game.rejoins().save(new GameRejoinSession(
                    player.getUniqueId(),
                    game.id(),
                    TeamId.RED,
                    OfficialClassIds.CIVILIAN,
                    PlayerStateSnapshot.capture(player),
                    Instant.now()));
            GameBrowserDirectory directory = new GameBrowserDirectory(
                    games, LobbyTestFixtures.maps());

            List<GameBrowserEntry> ownerEntries = directory.entriesFor(
                    player.getUniqueId(), false);
            assertEquals(2, ownerEntries.size());
            GameBrowserEntry rejoin = ownerEntries.stream()
                    .filter(entry -> entry.type()
                            == GameBrowserEntry.Type.REJOIN)
                    .findFirst()
                    .orElseThrow();
            assertEquals(
                    GameBrowserEntry.Action.REJOIN, rejoin.action());
            assertTrue(directory.isCurrent(
                    rejoin, player.getUniqueId(), false));
            assertEquals(
                    1,
                    directory.entriesFor(
                            UUID.randomUUID(), false).size());

            game.rejoins().consume(player.getUniqueId());
            assertFalse(directory.isCurrent(
                    rejoin, player.getUniqueId(), false));
        } finally {
            MockBukkit.unmock();
        }
    }
}
