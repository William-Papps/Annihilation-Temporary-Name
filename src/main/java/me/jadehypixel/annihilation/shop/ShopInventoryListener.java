package me.jadehypixel.annihilation.shop;

import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;

import java.util.Objects;

public final class ShopInventoryListener implements Listener {
    private final PhysicalShopService shops;

    public ShopInventoryListener(PhysicalShopService shops) {
        this.shops = Objects.requireNonNull(shops, "shops");
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onShopClick(InventoryClickEvent event) {
        if (!(event.getView().getTopInventory().getHolder()
                instanceof ShopInventoryHolder holder)) {
            return;
        }
        event.setCancelled(true);
        int topSize = event.getView().getTopInventory().getSize();
        if (!(event.getWhoClicked() instanceof Player player)
                || event.getRawSlot() < 0
                || event.getRawSlot() >= topSize
                || (event.getClick() != ClickType.LEFT
                && event.getClick() != ClickType.RIGHT)) {
            return;
        }
        shops.purchase(player, holder, event.getRawSlot());
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onShopDrag(InventoryDragEvent event) {
        if (!(event.getView().getTopInventory().getHolder()
                instanceof ShopInventoryHolder)) {
            return;
        }
        int topSize = event.getView().getTopInventory().getSize();
        if (event.getRawSlots().stream().anyMatch(slot -> slot < topSize)) {
            event.setCancelled(true);
        }
    }
}
