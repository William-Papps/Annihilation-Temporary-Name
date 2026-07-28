package me.jadehypixel.annihilation.lobby;

import org.bukkit.NamespacedKey;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.CraftItemEvent;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.inventory.InventoryMoveItemEvent;
import org.bukkit.event.player.PlayerDropItemEvent;
import org.bukkit.event.player.PlayerItemConsumeEvent;
import org.bukkit.event.player.PlayerSwapHandItemsEvent;
import org.bukkit.inventory.CraftingInventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;

import java.util.Objects;

/** Prevents every PDC-tagged lobby item from leaving its navigation context. */
public final class LobbyItemProtectionListener implements Listener {
    private final NamespacedKey protectedItemKey;

    public LobbyItemProtectionListener(NamespacedKey protectedItemKey) {
        this.protectedItemKey = Objects.requireNonNull(
                protectedItemKey, "protectedItemKey");
    }

    @EventHandler
    public void onDrop(PlayerDropItemEvent event) {
        if (protectedItem(event.getItemDrop().getItemStack())) {
            event.setCancelled(true);
        }
    }

    @EventHandler
    public void onClick(InventoryClickEvent event) {
        if (event.getClick() == ClickType.DOUBLE_CLICK
                && containsProtectedItem(
                event.getWhoClicked().getInventory().getContents())) {
            event.setCancelled(true);
            return;
        }
        if (protectedItem(event.getCurrentItem())
                || protectedItem(event.getCursor())) {
            event.setCancelled(true);
            return;
        }
        int hotbarButton = event.getHotbarButton();
        if (hotbarButton >= 0
                && protectedItem(event.getWhoClicked()
                .getInventory().getItem(hotbarButton))) {
            event.setCancelled(true);
            return;
        }
        if (event.getClick() == ClickType.SWAP_OFFHAND
                && protectedItem(event.getWhoClicked()
                .getInventory().getItemInOffHand())) {
            event.setCancelled(true);
        }
    }

    @EventHandler
    public void onDrag(InventoryDragEvent event) {
        if (protectedItem(event.getOldCursor())) {
            event.setCancelled(true);
        }
    }

    @EventHandler
    public void onSwap(PlayerSwapHandItemsEvent event) {
        if (protectedItem(event.getMainHandItem())
                || protectedItem(event.getOffHandItem())) {
            event.setCancelled(true);
        }
    }

    @EventHandler
    public void onCraft(CraftItemEvent event) {
        if (!(event.getInventory() instanceof CraftingInventory crafting)) {
            return;
        }
        for (ItemStack item : crafting.getMatrix()) {
            if (protectedItem(item)) {
                event.setCancelled(true);
                return;
            }
        }
    }

    @EventHandler
    public void onPlace(BlockPlaceEvent event) {
        if (protectedItem(event.getItemInHand())) {
            event.setCancelled(true);
        }
    }

    @EventHandler
    public void onConsume(PlayerItemConsumeEvent event) {
        if (protectedItem(event.getItem())) {
            event.setCancelled(true);
        }
    }

    @EventHandler
    public void onAutomatedMove(InventoryMoveItemEvent event) {
        if (protectedItem(event.getItem())) {
            event.setCancelled(true);
        }
    }

    public boolean protectedItem(ItemStack item) {
        if (item == null || !item.hasItemMeta()) {
            return false;
        }
        Byte value = item.getItemMeta().getPersistentDataContainer().get(
                protectedItemKey, PersistentDataType.BYTE);
        return value != null && value == (byte) 1;
    }

    boolean containsProtectedItem(ItemStack[] contents) {
        for (ItemStack item : contents) {
            if (protectedItem(item)) {
                return true;
            }
        }
        return false;
    }
}
