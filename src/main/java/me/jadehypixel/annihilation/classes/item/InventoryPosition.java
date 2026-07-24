package me.jadehypixel.annihilation.classes.item;

public record InventoryPosition(int slot) implements LoadoutPosition {
    public InventoryPosition {
        if (slot < 0 || slot > 35) {
            throw new IllegalArgumentException("Inventory slot must be between 0 and 35: " + slot);
        }
    }
}
