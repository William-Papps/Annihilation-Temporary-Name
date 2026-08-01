package me.jadehypixel.annihilation.shop;

import me.jadehypixel.annihilation.game.GamePhase;
import org.bukkit.Material;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryAction;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryType;
import org.bukkit.inventory.ItemStack;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.entity.PlayerMock;

import java.util.Optional;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ShopInventoryListenerTest {
    private ServerMock server;
    private PlayerMock player;
    private AtomicReference<GamePhase> phase;
    private PhysicalShopService shops;

    @BeforeEach
    void setUp() {
        server = MockBukkit.mock();
        player = server.addPlayer();
        phase = new AtomicReference<>(GamePhase.PHASE_5);
        shops = new PhysicalShopService(
                ShopCatalog.official(),
                new ShopRewardFactory(),
                ignored -> Optional.ofNullable(phase.get()),
                ignored -> true);
        server.getPluginManager().registerEvents(new ShopInventoryListener(shops),
                MockBukkit.createMockPlugin("AnnihilationPlugin"));
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    @Test
    void clickPurchasesAFreshRewardAndConsumesDiamonds() {
        player.getInventory().setItem(0, new ItemStack(Material.DIAMOND, 10));
        player.openInventory(shops.createInventory(ShopType.WEAPONS, GamePhase.PHASE_5));

        InventoryClickEvent click = click(21, ClickType.LEFT, InventoryAction.PICKUP_ALL);
        server.getPluginManager().callEvent(click);

        assertTrue(click.isCancelled());
        assertEquals(0, ShopInventoryTransactions.countMaterial(
                player.getInventory(), Material.DIAMOND));
        assertTrue(player.getInventory().contains(Material.NETHERITE_SWORD));
        assertEquals(Material.NETHERITE_SWORD,
                player.getOpenInventory().getTopInventory().getItem(21).getType());
    }

    @Test
    void phaseIsRevalidatedWhenTheDisplayedEntryIsClicked() {
        player.getInventory().setItem(0, new ItemStack(Material.DIAMOND, 10));
        player.openInventory(shops.createInventory(ShopType.WEAPONS, GamePhase.PHASE_5));
        phase.set(GamePhase.PHASE_4);

        InventoryClickEvent click = click(21, ClickType.LEFT, InventoryAction.PICKUP_ALL);
        server.getPluginManager().callEvent(click);

        assertTrue(click.isCancelled());
        assertEquals(10, ShopInventoryTransactions.countMaterial(
                player.getInventory(), Material.DIAMOND));
        assertFalse(player.getInventory().contains(Material.NETHERITE_SWORD));
    }

    @Test
    void shiftClickingThePlayerInventoryIsCancelledWithoutBuying() {
        player.getInventory().setItem(0, new ItemStack(Material.GOLD_INGOT, 64));
        player.openInventory(shops.createInventory(ShopType.WEAPONS, GamePhase.PHASE_5));
        int rawPlayerSlot = player.getOpenInventory().getTopInventory().getSize();

        InventoryClickEvent click = click(
                rawPlayerSlot, ClickType.SHIFT_LEFT, InventoryAction.MOVE_TO_OTHER_INVENTORY);
        server.getPluginManager().callEvent(click);

        assertTrue(click.isCancelled());
        assertEquals(64, ShopInventoryTransactions.countMaterial(
                player.getInventory(), Material.GOLD_INGOT));
    }

    private InventoryClickEvent click(
            int rawSlot,
            ClickType clickType,
            InventoryAction action
    ) {
        return new InventoryClickEvent(
                player.getOpenInventory(),
                InventoryType.SlotType.CONTAINER,
                rawSlot,
                clickType,
                action);
    }
}
