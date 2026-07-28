package me.jadehypixel.annihilation.shop;

import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;

import java.util.Objects;

public final class ShopInventoryTransactions {
    private ShopInventoryTransactions() {
    }

    public static int countMaterial(PlayerInventory inventory, Material material) {
        Objects.requireNonNull(inventory, "inventory");
        Material checkedMaterial = Objects.requireNonNull(material, "material");
        int total = 0;
        for (ItemStack item : inventory.getStorageContents()) {
            if (item != null && item.getType() == checkedMaterial) {
                total += item.getAmount();
            }
        }
        return total;
    }

    public static boolean hasMaterial(
            PlayerInventory inventory,
            Material material,
            int amount
    ) {
        if (amount < 0) {
            throw new IllegalArgumentException("amount must not be negative");
        }
        return countMaterial(inventory, material) >= amount;
    }

    public static boolean removeExactMaterial(
            PlayerInventory inventory,
            Material material,
            int amount
    ) {
        Objects.requireNonNull(inventory, "inventory");
        if (amount < 0) {
            throw new IllegalArgumentException("amount must not be negative");
        }
        ItemStack[] updated = cloneContents(inventory.getStorageContents());
        if (!removeExact(updated, Objects.requireNonNull(material, "material"), amount)) {
            return false;
        }
        inventory.setStorageContents(updated);
        return true;
    }

    public static boolean canFitReward(PlayerInventory inventory, ItemStack reward) {
        Objects.requireNonNull(inventory, "inventory");
        return addExact(cloneContents(inventory.getStorageContents()),
                Objects.requireNonNull(reward, "reward").clone());
    }

    static PurchaseResult transact(
            PlayerInventory inventory,
            Material currency,
            int cost,
            ItemStack reward
    ) {
        Objects.requireNonNull(inventory, "inventory");
        Material checkedCurrency = Objects.requireNonNull(currency, "currency");
        ItemStack checkedReward = Objects.requireNonNull(reward, "reward").clone();
        if (cost <= 0) {
            throw new IllegalArgumentException("cost must be positive");
        }
        if (!hasMaterial(inventory, checkedCurrency, cost)) {
            return PurchaseResult.INSUFFICIENT_CURRENCY;
        }

        ItemStack[] updated = cloneContents(inventory.getStorageContents());
        if (!removeExact(updated, checkedCurrency, cost)) {
            return PurchaseResult.INSUFFICIENT_CURRENCY;
        }
        if (!addExact(updated, checkedReward)) {
            return PurchaseResult.INVENTORY_FULL;
        }

        // Applying one fully simulated storage snapshot keeps payment and reward atomic.
        inventory.setStorageContents(updated);
        return PurchaseResult.SUCCESS;
    }

    private static boolean removeExact(ItemStack[] contents, Material material, int amount) {
        int remaining = amount;
        for (int slot = 0; slot < contents.length && remaining > 0; slot++) {
            ItemStack item = contents[slot];
            if (item == null || item.getType() != material) {
                continue;
            }
            int removed = Math.min(remaining, item.getAmount());
            remaining -= removed;
            int left = item.getAmount() - removed;
            if (left == 0) {
                contents[slot] = null;
            } else {
                item.setAmount(left);
            }
        }
        return remaining == 0;
    }

    private static boolean addExact(ItemStack[] contents, ItemStack reward) {
        int remaining = reward.getAmount();
        int maxStack = reward.getMaxStackSize();
        for (ItemStack item : contents) {
            if (item == null || !item.isSimilar(reward) || item.getAmount() >= maxStack) {
                continue;
            }
            int added = Math.min(remaining, maxStack - item.getAmount());
            item.setAmount(item.getAmount() + added);
            remaining -= added;
            if (remaining == 0) {
                return true;
            }
        }
        for (int slot = 0; slot < contents.length && remaining > 0; slot++) {
            if (contents[slot] != null && !contents[slot].getType().isAir()) {
                continue;
            }
            int added = Math.min(remaining, maxStack);
            ItemStack placed = reward.clone();
            placed.setAmount(added);
            contents[slot] = placed;
            remaining -= added;
        }
        return remaining == 0;
    }

    private static ItemStack[] cloneContents(ItemStack[] contents) {
        ItemStack[] cloned = new ItemStack[contents.length];
        for (int slot = 0; slot < contents.length; slot++) {
            cloned[slot] = contents[slot] == null ? null : contents[slot].clone();
        }
        return cloned;
    }

    enum PurchaseResult {
        SUCCESS,
        INSUFFICIENT_CURRENCY,
        INVENTORY_FULL
    }
}
