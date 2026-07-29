package me.jadehypixel.annihilation.game.rejoin;

import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import me.jadehypixel.annihilation.classes.OfficialClassIds;
import me.jadehypixel.annihilation.game.instance.GameCategory;
import me.jadehypixel.annihilation.game.instance.GameInstance;
import me.jadehypixel.annihilation.game.instance.GameLifecycleState;
import me.jadehypixel.annihilation.team.TeamId;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class GameRejoinStateTest {
    private ServerMock server;
    private Player player;

    @BeforeEach
    void setUp() {
        server = MockBukkit.mock();
        World world = server.addSimpleWorld("arena");
        player = server.addPlayer("Reserved");
        player.teleport(new Location(world, 0.5D, 65.0D, 0.5D));
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    @Test
    void consumesInventoryReservationExactlyOnce() {
        GameInstance game = runningGame();
        GameRejoinSession session = session(game);
        game.rejoins().save(session);

        assertEquals(
                session,
                game.rejoins().consume(
                        player.getUniqueId()).orElseThrow());
        assertTrue(game.rejoins().consume(
                player.getUniqueId()).isEmpty());
    }

    @Test
    void terminalGameClearsEveryRejoinSession() {
        GameInstance game = runningGame();
        game.rejoins().save(session(game));

        game.transitionTo(
                GameLifecycleState.ABANDONED, Instant.now());

        assertEquals(0, game.rejoins().size());
        assertTrue(game.rejoins()
                .find(player.getUniqueId()).isEmpty());
    }

    @Test
    void rejectsASessionFromAnotherInstance() {
        GameInstance first = runningGame();
        GameInstance second = runningGame();

        org.junit.jupiter.api.Assertions.assertThrows(
                IllegalArgumentException.class,
                () -> second.rejoins().save(session(first)));
    }

    @Test
    void replacesOnlyTheExpectedReservation() {
        GameInstance game = runningGame();
        GameRejoinSession original = session(game);
        GameRejoinSession replacement = original.withOutcome(
                RejoinOutcome.RESPAWN_WITH_KIT,
                original.playerState().withoutEquipment());
        game.rejoins().save(original);

        assertTrue(game.rejoins().replace(
                original, replacement));
        assertEquals(
                replacement,
                game.rejoins().find(
                        player.getUniqueId()).orElseThrow());
        assertTrue(!game.rejoins().replace(
                original, original));
    }

    private GameRejoinSession session(GameInstance game) {
        return new GameRejoinSession(
                player.getUniqueId(),
                game.id(),
                TeamId.RED,
                OfficialClassIds.CIVILIAN,
                PlayerStateSnapshot.capture(player),
                Instant.now());
    }

    private static GameInstance runningGame() {
        return GameInstance.builder(GameCategory.PUBLIC)
                .displayId("game-" + UUID.randomUUID())
                .mapTemplateId("siege-1v1")
                .worldId("world-" + UUID.randomUUID())
                .configuredTeams(Set.of(TeamId.RED, TeamId.BLUE))
                .lifecycle(GameLifecycleState.RUNNING)
                .build();
    }
}
