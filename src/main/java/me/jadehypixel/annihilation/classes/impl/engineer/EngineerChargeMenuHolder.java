package me.jadehypixel.annihilation.classes.impl.engineer;

import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;

import java.util.UUID;

record EngineerChargeMenuHolder(UUID ownerId) implements InventoryHolder {
    @Override
    public Inventory getInventory() {
        return null;
    }
}
