package me.jadehypixel.annihilation.boss.item;

import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;

import java.util.UUID;

public record BossShopGuiHolder(
        UUID playerId,
        UUID tokenId,
        String matchId
) implements InventoryHolder {
    @Override
    public Inventory getInventory() {
        return null;
    }
}
