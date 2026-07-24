package me.jadehypixel.annihilation.classes.impl.wizard;

import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;

import java.util.Objects;
import java.util.UUID;

final class WizardSpellMenuHolder implements InventoryHolder {
    private final UUID viewerId;

    WizardSpellMenuHolder(UUID viewerId) {
        this.viewerId = Objects.requireNonNull(viewerId, "viewerId");
    }

    UUID viewerId() {
        return viewerId;
    }

    @Override
    public Inventory getInventory() {
        return null;
    }
}
