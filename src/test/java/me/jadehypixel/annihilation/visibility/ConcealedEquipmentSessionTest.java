package me.jadehypixel.annihilation.visibility;

import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.entity.PlayerMock;
import org.mockbukkit.mockbukkit.plugin.PluginMock;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ConcealedEquipmentSessionTest {
    private PlayerMock player;
    private ServerMock server;

    @BeforeEach
    void setUp() {
        server = MockBukkit.mock();
        server.addSimpleWorld("world");
        player = server.addPlayer("ConcealmentTester");
        player.getInventory().setHelmet(new ItemStack(Material.LEATHER_HELMET));
        player.getInventory().setChestplate(new ItemStack(Material.LEATHER_CHESTPLATE));
        player.getInventory().setItemInOffHand(new ItemStack(Material.SHIELD));
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    @Test
    void beginAndRestoreNeverMovesTheOwnersEquipment() {
        ConcealedEquipmentSession session = ConcealedEquipmentSession.begin(player);

        assertEquals(Material.LEATHER_HELMET, player.getInventory().getHelmet().getType());
        assertEquals(Material.LEATHER_CHESTPLATE, player.getInventory().getChestplate().getType());
        assertEquals(Material.SHIELD, player.getInventory().getItemInOffHand().getType());

        session.restore();

        assertEquals(Material.LEATHER_HELMET, player.getInventory().getHelmet().getType());
        assertEquals(Material.LEATHER_CHESTPLATE, player.getInventory().getChestplate().getType());
        assertEquals(Material.SHIELD, player.getInventory().getItemInOffHand().getType());
        assertTrue(session.isClosed());
    }

    @Test
    void equipmentChangesRemainEntirelyOwnedByTheInventory() {
        ConcealedEquipmentSession session = ConcealedEquipmentSession.begin(player);
        player.getInventory().setChestplate(new ItemStack(Material.IRON_CHESTPLATE));
        session.audit();
        player.getInventory().setChestplate(new ItemStack(Material.DIAMOND_CHESTPLATE));

        session.restore();

        assertEquals(Material.DIAMOND_CHESTPLATE,
                player.getInventory().getChestplate().getType());
        assertEquals(0, player.getInventory().all(Material.IRON_CHESTPLATE).size());
        assertEquals(0, player.getInventory().all(Material.LEATHER_CHESTPLATE).size());
    }

    @Test
    void deathReleaseDoesNotSynthesizeDropsOrRemoveCurrentEquipment() {
        ConcealedEquipmentSession session = ConcealedEquipmentSession.begin(player);
        player.getInventory().setChestplate(new ItemStack(Material.IRON_CHESTPLATE));
        session.audit();
        player.getInventory().setChestplate(new ItemStack(Material.DIAMOND_CHESTPLATE));

        List<ItemStack> released = session.releaseForDeath();

        assertEquals(Material.DIAMOND_CHESTPLATE, player.getInventory().getChestplate().getType());
        assertTrue(released.isEmpty());
    }

    @Test
    void fullVanishHidesAndRestoresTheEntityForMatchingViewers() {
        PluginMock plugin = MockBukkit.createMockPlugin("AnnihilationPlugin");
        PlayerMock enemy = server.addPlayer("EnemyViewer");
        PlayerMock ally = server.addPlayer("AllyViewer");

        ConcealedEquipmentSession session =
                ConcealedEquipmentSession.beginHiddenIncludingMainHand(
                        plugin,
                        player,
                        viewer -> viewer.equals(enemy));

        assertTrue(!enemy.canSee(player));
        assertTrue(ally.canSee(player));

        session.restore();

        assertTrue(enemy.canSee(player));
        assertTrue(ally.canSee(player));
    }
}
