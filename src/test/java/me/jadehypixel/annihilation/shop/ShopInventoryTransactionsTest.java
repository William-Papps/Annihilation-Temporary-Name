package me.jadehypixel.annihilation.shop;

import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.entity.PlayerMock;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ShopInventoryTransactionsTest {
    private ServerMock server;
    private PlayerMock player;

    @BeforeEach
    void setUp() {
        server = MockBukkit.mock();
        player = server.addPlayer();
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    @Test
    void removesAnExactCostAcrossMultipleCurrencyStacks() {
        player.getInventory().setItem(0, new ItemStack(Material.GOLD_INGOT, 2));
        player.getInventory().setItem(5, new ItemStack(Material.GOLD_INGOT, 4));

        ShopInventoryTransactions.PurchaseResult result = ShopInventoryTransactions.transact(
                player.getInventory(),
                Material.GOLD_INGOT,
                5,
                new ItemStack(Material.IRON_CHESTPLATE));

        assertEquals(ShopInventoryTransactions.PurchaseResult.SUCCESS, result);
        assertEquals(1, ShopInventoryTransactions.countMaterial(
                player.getInventory(), Material.GOLD_INGOT));
        assertTrue(player.getInventory().contains(Material.IRON_CHESTPLATE));
    }

    @Test
    void insufficientCurrencyLeavesTheInventoryUntouched() {
        player.getInventory().setItem(0, new ItemStack(Material.GOLD_INGOT, 4));

        ShopInventoryTransactions.PurchaseResult result = ShopInventoryTransactions.transact(
                player.getInventory(),
                Material.GOLD_INGOT,
                5,
                new ItemStack(Material.IRON_CHESTPLATE));

        assertEquals(ShopInventoryTransactions.PurchaseResult.INSUFFICIENT_CURRENCY, result);
        assertEquals(4, ShopInventoryTransactions.countMaterial(
                player.getInventory(), Material.GOLD_INGOT));
        assertFalse(player.getInventory().contains(Material.IRON_CHESTPLATE));
    }

    @Test
    void fullStorageDoesNotChargeOrPlaceTheReward() {
        for (int slot = 0; slot < 36; slot++) {
            player.getInventory().setItem(slot, new ItemStack(Material.COBBLESTONE, 64));
        }
        player.getInventory().setItem(0, new ItemStack(Material.GOLD_INGOT, 6));

        ShopInventoryTransactions.PurchaseResult result = ShopInventoryTransactions.transact(
                player.getInventory(),
                Material.GOLD_INGOT,
                5,
                new ItemStack(Material.IRON_CHESTPLATE));

        assertEquals(ShopInventoryTransactions.PurchaseResult.INVENTORY_FULL, result);
        assertEquals(6, ShopInventoryTransactions.countMaterial(
                player.getInventory(), Material.GOLD_INGOT));
        assertFalse(player.getInventory().contains(Material.IRON_CHESTPLATE));
    }

    @Test
    void paymentMayFreeTheSlotNeededByTheReward() {
        for (int slot = 0; slot < 36; slot++) {
            player.getInventory().setItem(slot, new ItemStack(Material.COBBLESTONE, 64));
        }
        player.getInventory().setItem(0, new ItemStack(Material.GOLD_INGOT, 5));

        ShopInventoryTransactions.PurchaseResult result = ShopInventoryTransactions.transact(
                player.getInventory(),
                Material.GOLD_INGOT,
                5,
                new ItemStack(Material.IRON_CHESTPLATE));

        assertEquals(ShopInventoryTransactions.PurchaseResult.SUCCESS, result);
        assertEquals(0, ShopInventoryTransactions.countMaterial(
                player.getInventory(), Material.GOLD_INGOT));
        assertTrue(player.getInventory().contains(Material.IRON_CHESTPLATE));
    }

    @Test
    void countsOnlyStorageAndOnlyTheExactMaterial() {
        player.getInventory().setItem(0, new ItemStack(Material.GOLD_INGOT, 3));
        player.getInventory().setItem(1, new ItemStack(Material.GOLD_BLOCK, 8));
        player.getInventory().setItemInOffHand(new ItemStack(Material.GOLD_INGOT, 20));

        assertEquals(3, ShopInventoryTransactions.countMaterial(
                player.getInventory(), Material.GOLD_INGOT));
        assertTrue(ShopInventoryTransactions.hasMaterial(
                player.getInventory(), Material.GOLD_INGOT, 3));
        assertFalse(ShopInventoryTransactions.hasMaterial(
                player.getInventory(), Material.GOLD_INGOT, 4));
    }
}
