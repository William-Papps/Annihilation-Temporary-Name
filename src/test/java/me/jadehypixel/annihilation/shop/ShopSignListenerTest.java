package me.jadehypixel.annihilation.shop;

import me.jadehypixel.annihilation.game.GamePhase;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.block.Sign;
import org.bukkit.event.Event;
import org.bukkit.event.block.Action;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.entity.PlayerMock;
import org.mockbukkit.mockbukkit.plugin.PluginMock;
import org.mockbukkit.mockbukkit.world.WorldMock;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ShopSignListenerTest {
    private ServerMock server;
    private PlayerMock player;
    private WorldMock world;
    private ShopPersistence persistence;

    @BeforeEach
    void setUp() {
        server = MockBukkit.mock();
        PluginMock plugin = MockBukkit.createMockPlugin("AnnihilationPlugin");
        player = server.addPlayer();
        player.setOp(true);
        world = server.addSimpleWorld("world");
        persistence = new ShopPersistence(plugin, ignored -> {
            // MockBukkit does not implement Sign#setWaxed; production does.
        });
        PhysicalShopService shops = new PhysicalShopService(
                ShopCatalog.official(),
                new ShopRewardFactory(),
                ignored -> Optional.of(GamePhase.PHASE_3),
                ignored -> true);
        server.getPluginManager().registerEvents(
                new ShopSignListener(persistence, shops), plugin);
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    @Test
    void mainHandWandConfiguresThenNormalInteractionOpensTheTypedShop() {
        Block block = world.getBlockAt(0, 64, 0);
        block.setType(Material.OAK_SIGN);
        player.getInventory().setItemInMainHand(persistence.createWand(ShopType.WEAPONS));

        PlayerInteractEvent configure = interact(block, EquipmentSlot.HAND);
        server.getPluginManager().callEvent(configure);

        assertEquals(Event.Result.DENY, configure.useInteractedBlock());
        assertEquals(ShopType.WEAPONS,
                persistence.signType((Sign) block.getState()).orElseThrow());

        player.getInventory().setItemInMainHand(null);
        PlayerInteractEvent open = interact(block, EquipmentSlot.HAND);
        server.getPluginManager().callEvent(open);

        assertEquals(Event.Result.DENY, open.useInteractedBlock());
        ShopInventoryHolder holder = assertInstanceOf(
                ShopInventoryHolder.class,
                player.getOpenInventory().getTopInventory().getHolder());
        assertEquals(ShopType.WEAPONS, holder.shopType());
    }

    @Test
    void offhandEventDoesNotConfigureOrOpenTheSign() {
        Block block = world.getBlockAt(0, 64, 0);
        block.setType(Material.OAK_SIGN);
        player.getInventory().setItemInMainHand(persistence.createWand(ShopType.BREWING));

        PlayerInteractEvent event = interact(block, EquipmentSlot.OFF_HAND);
        server.getPluginManager().callEvent(event);

        assertTrue(persistence.signType((Sign) block.getState()).isEmpty());
    }

    private PlayerInteractEvent interact(Block block, EquipmentSlot hand) {
        return new PlayerInteractEvent(
                player,
                Action.RIGHT_CLICK_BLOCK,
                player.getInventory().getItemInMainHand(),
                block,
                BlockFace.NORTH,
                hand);
    }
}
