package me.jadehypixel.annihilation.portal;

import me.jadehypixel.annihilation.team.TeamId;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.player.PlayerMoveEvent;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.plugin.PluginMock;
import org.mockbukkit.mockbukkit.world.WorldMock;

import java.util.Map;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ClassPortalServiceTest {
    private ServerMock server;
    private WorldMock world;
    private AtomicBoolean matchActive;
    private AtomicInteger selectorOpenCount;
    private ClassPortalService service;
    private UUID gameId;

    @BeforeEach
    void setUp() {
        server = MockBukkit.mock();
        PluginMock plugin = MockBukkit.createMockPlugin("AnnihilationPlugin");
        world = server.addSimpleWorld("arena");
        matchActive = new AtomicBoolean();
        selectorOpenCount = new AtomicInteger();
        gameId = UUID.randomUUID();
        service = new ClassPortalService(
                plugin,
                ignored -> Optional.of(gameId),
                ignored -> matchActive.get(),
                (ignoredGame, ignoredPlayer) ->
                        Optional.of(TeamId.RED),
                (ignoredGame, ignoredTeam) ->
                        world.getSpawnLocation(),
                ignored -> selectorOpenCount.incrementAndGet());
        world.getBlockAt(10, 65, 10)
                .setType(Material.NETHER_PORTAL);
        service.register(
                gameId,
                world.getName(),
                Map.of(TeamId.RED, new BlockBox(
                        "coastal-template",
                        10, 11,
                        64, 66,
                        10, 10)));
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    @Test
    void onlyExemptsConfiguredPortalWhileMatchIsActive() {
        Location configured = new Location(world, 10.0D, 65.0D, 10.0D);
        Location ordinary = new Location(world, 20.0D, 65.0D, 20.0D);

        assertFalse(service.willHandlePortal(configured));
        matchActive.set(true);
        assertTrue(service.willHandlePortal(configured));
        assertFalse(service.willHandlePortal(ordinary));
    }

    @Test
    void retargetsTemplatePortalToClonedWorld() {
        ClassPortalService.Validation validation = service.register(
                gameId,
                world.getName(),
                Map.of(TeamId.RED, new BlockBox(
                        "immutable-template",
                        10, 10,
                        65, 65,
                        10, 10)));

        matchActive.set(true);
        assertTrue(validation.valid());
        assertTrue(service.willHandlePortal(
                new Location(world, 10, 65, 10)));
    }

    @Test
    void requiresOneSecondInPortalBeforeOpeningSelector() {
        Player player = server.addPlayer();
        Location from = new Location(world, 9.5D, 65.0D, 10.5D);
        Location to = new Location(world, 10.5D, 65.0D, 10.5D);
        player.teleport(to);
        matchActive.set(true);

        service.onMove(new PlayerMoveEvent(player, from, to));
        server.getScheduler().performTicks(
                ClassPortalService.REQUIRED_DWELL_TICKS - 1L);

        assertEquals(0, selectorOpenCount.get());
        assertFalse(service.awaitingSelection(player.getUniqueId()));

        server.getScheduler().performTicks(1L);
        assertTrue(service.awaitingSelection(player.getUniqueId()));
        assertEquals(0, selectorOpenCount.get());

        server.getScheduler().performTicks(2L);
        assertEquals(1, selectorOpenCount.get());
    }

    @Test
    void leavingPortalBeforeOneSecondCancelsActivation() {
        Player player = server.addPlayer();
        Location from = new Location(world, 9.5D, 65.0D, 10.5D);
        Location portal = new Location(world, 10.5D, 65.0D, 10.5D);
        Location outside = new Location(world, 9.5D, 65.0D, 10.5D);
        player.teleport(portal);
        matchActive.set(true);

        service.onMove(new PlayerMoveEvent(player, from, portal));
        server.getScheduler().performTicks(10L);
        player.teleport(outside);
        service.onMove(new PlayerMoveEvent(player, portal, outside));
        server.getScheduler().performTicks(20L);

        assertEquals(0, selectorOpenCount.get());
        assertFalse(service.awaitingSelection(player.getUniqueId()));
    }

    @Test
    void pendingSelectorCannotRetriggerPortalTeleport() {
        Player player = server.addPlayer();
        Location from = new Location(world, 9.5D, 65.0D, 10.5D);
        Location portal = new Location(world, 10.5D, 65.0D, 10.5D);
        player.teleport(portal);
        matchActive.set(true);

        service.onMove(new PlayerMoveEvent(player, from, portal));
        server.getScheduler().performTicks(
                ClassPortalService.REQUIRED_DWELL_TICKS + 2L);
        assertEquals(1, selectorOpenCount.get());
        assertTrue(service.awaitingSelection(player.getUniqueId()));

        player.teleport(portal);
        service.onMove(new PlayerMoveEvent(player, from, portal));
        server.getScheduler().performTicks(
                ClassPortalService.REQUIRED_DWELL_TICKS + 2L);

        assertEquals(1, selectorOpenCount.get());
    }

    @Test
    void closingSelectorCancelsPendingSelectionForRetry() {
        Player player = server.addPlayer();
        Location from = new Location(world, 9.5D, 65.0D, 10.5D);
        Location portal = new Location(world, 10.5D, 65.0D, 10.5D);
        player.teleport(portal);
        matchActive.set(true);
        service.onMove(new PlayerMoveEvent(player, from, portal));
        server.getScheduler().performTicks(
                ClassPortalService.REQUIRED_DWELL_TICKS + 2L);

        assertTrue(service.cancelSelection(player.getUniqueId()));
        assertFalse(service.awaitingSelection(player.getUniqueId()));

        player.teleport(portal);
        service.onMove(new PlayerMoveEvent(player, from, portal));
        server.getScheduler().performTicks(
                ClassPortalService.REQUIRED_DWELL_TICKS + 2L);

        assertEquals(2, selectorOpenCount.get());
    }
}
