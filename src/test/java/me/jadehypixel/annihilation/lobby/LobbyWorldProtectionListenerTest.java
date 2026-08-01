package me.jadehypixel.annihilation.lobby;

import org.bukkit.Material;
import org.bukkit.event.Event;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.player.PlayerInteractEvent;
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

    @Test
    @SuppressWarnings("removal")
    void blocksPlacementAndDamageInTheLobby() {
        player.teleport(lobby.getSpawnLocation());
        BlockPlaceEvent place = new BlockPlaceEvent(
                lobby.getBlockAt(1, 64, 0), lobby.getBlockAt(1, 64, 0).getState(),
                lobby.getBlockAt(1, 63, 0), new org.bukkit.inventory.ItemStack(Material.STONE), player, true,
                org.bukkit.inventory.EquipmentSlot.HAND);
        EntityDamageEvent damage = new EntityDamageEvent(player,
                EntityDamageEvent.DamageCause.FALL, 10.0D);

        protection.onBlockPlace(place);
        protection.onDamage(damage);

        assertTrue(place.isCancelled());
        assertTrue(damage.isCancelled());
    }

    @Test
    void permitsDoorInteractionButBlocksOtherLobbyInteractions() {
        lobby.getBlockAt(2, 64, 0).setType(Material.OAK_DOOR);
        PlayerInteractEvent door = new PlayerInteractEvent(player,
                org.bukkit.event.block.Action.RIGHT_CLICK_BLOCK, null,
                lobby.getBlockAt(2, 64, 0), org.bukkit.block.BlockFace.UP);
        lobby.getBlockAt(3, 64, 0).setType(Material.CHEST);
        PlayerInteractEvent chest = new PlayerInteractEvent(player,
                org.bukkit.event.block.Action.RIGHT_CLICK_BLOCK, null,
                lobby.getBlockAt(3, 64, 0), org.bukkit.block.BlockFace.UP);

        protection.onInteract(door);
        protection.onInteract(chest);

        assertFalse(door.useInteractedBlock() == Event.Result.DENY);
        assertTrue(chest.useInteractedBlock() == Event.Result.DENY);
    }
}
