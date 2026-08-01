package me.jadehypixel.annihilation.lobby;

import org.bukkit.Material;
import org.bukkit.event.block.BlockBreakEvent;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.entity.PlayerMock;
import org.mockbukkit.mockbukkit.world.WorldMock;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class LobbyWorldProtectionListenerTest {
    private ServerMock server;
    private PlayerMock player;
    private WorldMock lobby;
    private WorldMock workshop;
    private LobbyWorldProtectionListener protection;

    @BeforeEach
    void setUp() {
        server = MockBukkit.mock();
        player = server.addPlayer();
        lobby = server.addSimpleWorld("lobby");
        workshop = server.addSimpleWorld("annihilation_workshop_test");
        protection = new LobbyWorldProtectionListener(
                world -> "lobby".equals(world.getName())
                        || "voting".equals(world.getName()));
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    @Test
    void blocksBreakingInTheLobby() {
        lobby.getBlockAt(0, 64, 0).setType(Material.STONE);
        BlockBreakEvent event = new BlockBreakEvent(
                lobby.getBlockAt(0, 64, 0), player);

        protection.onBlockBreak(event);

        assertTrue(event.isCancelled());
    }

    @Test
    void leavesWorkshopBlocksEditable() {
        workshop.getBlockAt(0, 64, 0).setType(Material.STONE);
        BlockBreakEvent event = new BlockBreakEvent(
                workshop.getBlockAt(0, 64, 0), player);

        protection.onBlockBreak(event);

        assertFalse(event.isCancelled());
    }
}
