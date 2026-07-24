package me.jadehypixel.annihilation.classes.menu;

import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.InventoryView;
import org.bukkit.inventory.MenuType;

import java.util.Objects;

public final class PaperClassMenuService implements ClassMenuService {
    @Override
    public void openPortableCrafting(Player player) {
        Player checked = Objects.requireNonNull(player, "player");
        InventoryView view = MenuType.CRAFTING.builder()
                .checkReachable(false)
                .build(checked);
        checked.openInventory(view);
    }

    @Override
    public Inventory openChest(
            Player player,
            InventoryHolder holder,
            int size,
            Component title
    ) {
        Player checkedPlayer = Objects.requireNonNull(player, "player");
        if (size <= 0 || size > 54 || size % 9 != 0) {
            throw new IllegalArgumentException("Chest menu size must be a multiple of 9 up to 54");
        }
        Inventory inventory = Bukkit.createInventory(
                holder, size, Objects.requireNonNull(title, "title"));
        checkedPlayer.openInventory(inventory);
        return inventory;
    }
}
