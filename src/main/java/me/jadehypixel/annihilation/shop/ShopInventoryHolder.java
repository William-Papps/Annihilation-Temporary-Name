package me.jadehypixel.annihilation.shop;

import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;

import java.util.Objects;

public final class ShopInventoryHolder implements InventoryHolder {
    private final ShopType shopType;

    public ShopInventoryHolder(ShopType shopType) {
        this.shopType = Objects.requireNonNull(shopType, "shopType");
    }

    public ShopType shopType() {
        return shopType;
    }

    @Override
    public Inventory getInventory() {
        return null;
    }
}
