package me.jadehypixel.annihilation.shop;

import org.bukkit.inventory.ItemStack;

@FunctionalInterface
public interface ShopRewardProvider {
    ItemStack create(ShopEntry entry);
}
