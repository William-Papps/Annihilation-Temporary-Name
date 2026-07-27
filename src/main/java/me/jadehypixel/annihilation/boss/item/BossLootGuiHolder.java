package me.jadehypixel.annihilation.boss.item;

import me.jadehypixel.annihilation.boss.BossType;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;

import java.util.Optional;

public record BossLootGuiHolder(Optional<BossType> filter) implements InventoryHolder {
    public BossLootGuiHolder {
        filter = Optional.ofNullable(filter).orElseGet(Optional::empty);
    }

    @Override
    public Inventory getInventory() {
        return null;
    }
}
