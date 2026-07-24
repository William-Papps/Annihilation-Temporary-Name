package me.jadehypixel.annihilation.classes.impl.hunter;

import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;

import java.util.UUID;

record HunterTrapMenuHolder(UUID ownerId) implements InventoryHolder {
    @Override
    public Inventory getInventory() {
        return null;
    }
}
