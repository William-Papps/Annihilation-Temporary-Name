package me.jadehypixel.annihilation.portal;

import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.Objects;
import java.util.function.Predicate;

/** Inventory-shape adapter used by non-destructive portal class changes. */
final class TaggedClassItemRemoval {
    private TaggedClassItemRemoval() {
    }

    static void remove(Player player, Predicate<ItemStack> oldClassItem) {
        Player checked = Objects.requireNonNull(player, "player");
        Predicate<ItemStack> predicate = Objects.requireNonNull(
                oldClassItem, "oldClassItem");
        for (int slot = 0; slot < checked.getInventory().getSize(); slot++) {
            ItemStack item = checked.getInventory().getItem(slot);
            if (predicate.test(item)) {
                checked.getInventory().setItem(slot, null);
            }
        }
        ItemStack[] armor = checked.getInventory().getArmorContents();
        for (int index = 0; index < armor.length; index++) {
            if (predicate.test(armor[index])) {
                armor[index] = null;
            }
        }
        checked.getInventory().setArmorContents(armor);
        if (predicate.test(checked.getInventory().getItemInOffHand())) {
            checked.getInventory().setItemInOffHand(null);
        }
    }
}
