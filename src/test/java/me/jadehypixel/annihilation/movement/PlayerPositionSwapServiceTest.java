package me.jadehypixel.annihilation.movement;

import org.bukkit.Location;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerTeleportEvent;
import org.bukkit.util.Vector;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.entity.PlayerMock;
import org.mockbukkit.mockbukkit.plugin.PluginMock;
import org.mockbukkit.mockbukkit.world.WorldMock;

import static org.junit.jupiter.api.Assertions.assertEquals;

class PlayerPositionSwapServiceTest {
    private ServerMock server;
    private PluginMock plugin;
    private WorldMock world;
    private PlayerMock first;
    private PlayerMock second;

    @BeforeEach
    void setUp() {
        server = MockBukkit.mock();
        plugin = MockBukkit.createMockPlugin("AnnihilationPlugin");
        world = server.addSimpleWorld("world");
        first = server.addPlayer("First");
        second = server.addPlayer("Second");
        first.teleport(new Location(world, 1.5D, 64.0D, 2.5D, 30.0F, 10.0F));
        second.teleport(new Location(world, 8.5D, 70.0D, -4.5D, -120.0F, -20.0F));
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    @Test
    void swapsOnlyCoordinatesAndPreservesPersonalMotionState() {
        first.setVelocity(new Vector(0.2D, 0.3D, 0.4D));
        second.setVelocity(new Vector(-0.5D, 0.1D, 0.7D));
        first.setFallDistance(2.0F);
        second.setFallDistance(9.0F);

        PlayerPositionSwapService.SwapResult result =
                new PlayerPositionSwapService().swap(first, second);

        assertEquals(PlayerPositionSwapService.SwapResult.SUCCESS, result);
        assertLocation(first.getLocation(), 8.5D, 70.0D, -4.5D, 30.0F, 10.0F);
        assertLocation(second.getLocation(), 1.5D, 64.0D, 2.5D, -120.0F, -20.0F);
        assertEquals(new Vector(0.2D, 0.3D, 0.4D), first.getVelocity());
        assertEquals(new Vector(-0.5D, 0.1D, 0.7D), second.getVelocity());
        assertEquals(2.0F, first.getFallDistance());
        assertEquals(9.0F, second.getFallDistance());
    }

    @Test
    void cancellationOfFirstTeleportLeavesBothPlayersUntouched() {
        server.getPluginManager().registerEvents(new Listener() {
            @EventHandler
            public void onTeleport(PlayerTeleportEvent event) {
                if (event.getPlayer().equals(second)) {
                    event.setCancelled(true);
                }
            }
        }, plugin);

        PlayerPositionSwapService.SwapResult result =
                new PlayerPositionSwapService().swap(first, second);

        assertEquals(PlayerPositionSwapService.SwapResult.CANCELLED, result);
        assertLocation(first.getLocation(), 1.5D, 64.0D, 2.5D, 30.0F, 10.0F);
        assertLocation(second.getLocation(), 8.5D, 70.0D, -4.5D, -120.0F, -20.0F);
    }

    @Test
    void cancellationOfSecondTeleportRollsTheFirstTeleportBack() {
        server.getPluginManager().registerEvents(new Listener() {
            @EventHandler
            public void onTeleport(PlayerTeleportEvent event) {
                if (event.getPlayer().equals(first)) {
                    event.setCancelled(true);
                }
            }
        }, plugin);

        PlayerPositionSwapService.SwapResult result =
                new PlayerPositionSwapService().swap(first, second);

        assertEquals(PlayerPositionSwapService.SwapResult.CANCELLED, result);
        assertLocation(first.getLocation(), 1.5D, 64.0D, 2.5D, 30.0F, 10.0F);
        assertLocation(second.getLocation(), 8.5D, 70.0D, -4.5D, -120.0F, -20.0F);
    }

    private static void assertLocation(
            Location actual,
            double x,
            double y,
            double z,
            float yaw,
            float pitch
    ) {
        assertEquals(x, actual.getX(), 1.0E-9D);
        assertEquals(y, actual.getY(), 1.0E-9D);
        assertEquals(z, actual.getZ(), 1.0E-9D);
        assertEquals(yaw, actual.getYaw(), 1.0E-6F);
        assertEquals(pitch, actual.getPitch(), 1.0E-6F);
    }
}
